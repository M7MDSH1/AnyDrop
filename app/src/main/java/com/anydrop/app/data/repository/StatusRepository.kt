package com.anydrop.app.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** A status WhatsApp keeps once it was watched: a photo or a video in its statuses folder. */
data class WhatsAppStatus(
    val uri: Uri,
    /** WhatsApp's own file name: unique, so it also tells which statuses were saved. */
    val name: String,
    val isVideo: Boolean,
    val modified: Long,
    val saved: Boolean = false
)

/** The rules behind [StatusRepository], kept apart for tests. */
object WhatsAppStatuses {
    /** Where WhatsApp keeps statuses on the phone's storage: Android 11 and later first, then older phones. */
    val PATHS = listOf(
        "Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
        "WhatsApp/Media/.Statuses",
        "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
        "WhatsApp Business/Media/.Statuses"
    )

    /**
     * The statuses folder in a picked folder (document ids like "primary:Android/media/…"): the pick
     * itself, or WhatsApp's statuses folder inside it ([isFolder] says which exist); null if neither.
     */
    fun statusesFolder(picked: String, isFolder: (String) -> Boolean): String? {
        val path = picked.substringAfter(':').trimEnd('/')
        if (path.substringAfterLast('/') == ".Statuses") return picked
        val volume = picked.substringBefore(':') + ":"
        return PATHS.filter { path.isEmpty() || it.startsWith("$path/") }.map { volume + it }.firstOrNull(isFolder)
    }

    fun isStatusMedia(mime: String?): Boolean = mime != null && (mime.startsWith("image/") || mime.startsWith("video/"))

    /** A saved status's file name: when WhatsApp got it, to the second. */
    fun savedName(modified: Long): String =
        "WhatsApp status " + SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(Date(modified))
}

/**
 * WhatsApp statuses the user has watched. WhatsApp keeps them in a hidden folder that only the
 * user can open to AnyDrop (Android's folder picker, once); AnyDrop only reads it, and a save is
 * a copy in AnyDrop's photos or videos and the gallery, like a download.
 */
@Singleton
class StatusRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryRepository: LibraryRepository,
    private val downloadRepository: DownloadRepository
) {
    private val prefs = context.getSharedPreferences("anydrop_statuses", Context.MODE_PRIVATE)
    private val resolver get() = context.contentResolver

    /** Where the folder picker opens: WhatsApp's statuses folder on this Android. */
    val pickerStart: Uri
        get() = DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:" + WhatsAppStatuses.PATHS[if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) 0 else 1]
        )

    /** The picked folder while AnyDrop may still read it (Android takes access back when the user does). */
    private fun tree(): Uri? = prefs.getString(KEY_TREE, null)?.let(Uri::parse)?.takeIf { tree ->
        resolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission }
    }

    /** Keeps the user's pick when WhatsApp's statuses are in it; false, and nothing kept, otherwise. */
    fun usePicked(tree: Uri): Boolean {
        runCatching { resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val folder = runCatching {
            WhatsAppStatuses.statusesFolder(DocumentsContract.getTreeDocumentId(tree)) { isFolder(tree, it) }
        }.getOrNull()
        val before = prefs.getString(KEY_TREE, null)?.let(Uri::parse)
        // Read access is only kept for the one folder in use.
        if (folder == null) {
            if (tree != before) release(tree)
            return false
        }
        if (before != null && before != tree) release(before)
        prefs.edit().putString(KEY_TREE, tree.toString()).putString(KEY_FOLDER, folder).apply()
        return true
    }

    /** The statuses in the folder, newest first; null when there's no folder to read (the user picks one). */
    fun statuses(): List<WhatsAppStatus>? {
        val tree = tree() ?: return null
        val folder = prefs.getString(KEY_FOLDER, null) ?: return null
        // A folder that's gone (WhatsApp removed or moved) reads as none: the user picks again.
        val found = runCatching {
            resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder), COLUMNS, null, null, null)?.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val mime = c.getString(2) ?: continue
                        if (!WhatsAppStatuses.isStatusMedia(mime)) continue
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
                        add(WhatsAppStatus(uri, c.getString(1), mime.startsWith("video/"), c.getLong(3)))
                    }
                }
            }
        }.getOrNull() ?: return null
        val saved = prefs.getStringSet(KEY_SAVED, null).orEmpty()
        val names = found.mapTo(HashSet()) { it.name }
        // WhatsApp clears statuses after a day; the saved list forgets them too.
        if (!names.containsAll(saved)) prefs.edit().putStringSet(KEY_SAVED, saved.intersect(names)).apply()
        return found.map { it.copy(saved = it.name in saved) }.sortedByDescending { it.modified }
    }

    /** Copies [status] into AnyDrop's photos or videos and the gallery, as "WhatsApp status <time>". */
    suspend fun save(status: WhatsAppStatus): Boolean = withContext(Dispatchers.IO) {
        val dir = if (status.isVideo) libraryRepository.getVideoDir() else libraryRepository.getImageDir()
        val ext = status.name.substringAfterLast('.', "").ifBlank { if (status.isVideo) "mp4" else "jpg" }
        val taken = dir.list().orEmpty().map { File(it).nameWithoutExtension } +
            libraryRepository.mediaItems.value.map { File(it.title).nameWithoutExtension }
        val out = File(dir, "${FileNameHelper.nextFreeBase(WhatsAppStatuses.savedName(status.modified), taken)}.$ext")
        val copied = runCatching {
            resolver.openInputStream(status.uri)!!.use { input -> out.outputStream().use { input.copyTo(it) } }
        }.isSuccess && out.length() > 0
        if (!copied) {
            out.delete()
            return@withContext false
        }
        downloadRepository.reexportToMediaStore(out.absolutePath)
        prefs.edit().putStringSet(KEY_SAVED, prefs.getStringSet(KEY_SAVED, null).orEmpty() + status.name).apply()
        libraryRepository.refreshLibrary()
        true
    }

    private fun isFolder(tree: Uri, id: String): Boolean = runCatching {
        resolver.query(DocumentsContract.buildDocumentUriUsingTree(tree, id), arrayOf(Document.COLUMN_MIME_TYPE), null, null, null)
            ?.use { it.moveToFirst() && it.getString(0) == Document.MIME_TYPE_DIR }
    }.getOrNull() == true

    private fun release(tree: Uri) {
        runCatching { resolver.releasePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    private companion object {
        const val KEY_TREE = "tree"
        const val KEY_FOLDER = "folder"
        const val KEY_SAVED = "saved"
        val COLUMNS = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_LAST_MODIFIED
        )
    }
}
