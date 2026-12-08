package com.anydrop.app.ui.edit

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anydrop.app.R
import com.anydrop.app.data.model.MediaItem
import com.anydrop.app.data.repository.DownloadRepository
import com.anydrop.app.data.repository.FileNameHelper
import com.anydrop.app.data.repository.LibraryRepository
import com.anydrop.app.engine.VideoEdit
import com.anydrop.app.engine.VideoEditor
import com.anydrop.app.engine.VideoEdits
import com.anydrop.app.engine.VideoInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import javax.inject.Inject

/**
 * "Edit video" and "Compress" (Library ⋮): the video, then a new copy saved next to AnyDrop's
 * downloads and in the gallery. The original is never changed.
 */
@HiltViewModel
class EditVideoViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val libraryRepository: LibraryRepository,
    private val downloadRepository: DownloadRepository,
    private val editor: VideoEditor
) : ViewModel() {

    val compressMode: Boolean = savedStateHandle.get<Boolean>("compress") == true
    private val mediaId: String = savedStateHandle.get<String>("mediaId").orEmpty()

    private val _item = MutableStateFlow<MediaItem?>(null)
    val item: StateFlow<MediaItem?> = _item.asStateFlow()
    private val _info = MutableStateFlow<VideoInfo?>(null)
    val info: StateFlow<VideoInfo?> = _info.asStateFlow()
    /** The file's size in bytes, for "Compress". */
    private val _fileBytes = MutableStateFlow(0L)
    val fileBytes: StateFlow<Long> = _fileBytes.asStateFlow()
    private val _notFound = MutableStateFlow(false)
    val notFound: StateFlow<Boolean> = _notFound.asStateFlow()

    /** Saving: 0..1, null while not saving. */
    private val _progress = MutableStateFlow<Float?>(null)
    val progress: StateFlow<Float?> = _progress.asStateFlow()
    /** Compress's second, smaller try is running. */
    private val _again = MutableStateFlow(false)
    val again: StateFlow<Boolean> = _again.asStateFlow()

    sealed interface Outcome {
        data object Saved : Outcome
        data class Failed(val message: Int, val arg: String? = null) : Outcome
    }
    private val _outcomes = Channel<Outcome>(Channel.BUFFERED)
    val outcomes = _outcomes.receiveAsFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            // The Library has its list already; after Android rebuilt the app it may take a moment.
            val found = withTimeoutOrNull(5_000) {
                libraryRepository.mediaItems.map { list -> list.firstOrNull { it.id == mediaId } }.filterNotNull().first()
            }
            val uri = found?.localUri ?: found?.localFilePath?.takeIf { it.isNotBlank() }?.let { Uri.fromFile(File(it)) }
            val info = uri?.let { withContext(Dispatchers.IO) { editor.info(it) } }
            if (found == null || info == null) {
                _notFound.value = true
                return@launch
            }
            _item.value = found
            _info.value = info
            _fileBytes.value = found.fileSize.takeIf { it > 0 }
                ?: withContext(Dispatchers.IO) { libraryRepository.readablePath(found)?.let { File(it).length() } } ?: 0L
        }
    }

    fun save(edit: VideoEdit) = launchSave { item, info ->
        val out = outputFile(item, "edit")
        if (export(item, info, out, edit)) finish(out) else Outcome.Failed(R.string.edit_failed)
    }

    /** A copy under [sizeMb] MB: measured afterwards, and tried once more, smaller, if it came out bigger. */
    fun compress(sizeMb: Int) = launchSave { item, info ->
        val target = sizeMb * 1_000_000L
        var plan = VideoEdits.compressPlan(target, info) ?: return@launchSave Outcome.Failed(R.string.compress_too_big, "$sizeMb MB")
        val out = outputFile(item, "$sizeMb MB")
        repeat(2) { attempt ->
            _again.value = attempt > 0
            val edit = VideoEdit(shortSide = plan.shortSide, videoBitrate = plan.videoBitrate, audioBitrate = plan.audioBitrate)
            if (!export(item, info, out, edit)) return@launchSave Outcome.Failed(R.string.edit_failed)
            val got = out.length()
            if (got <= target) return@launchSave finish(out)
            out.delete()
            plan = VideoEdits.lowered(plan, target, got)
        }
        Outcome.Failed(R.string.compress_too_big, "$sizeMb MB")
    }

    fun cancel() {
        job?.cancel()
    }

    private fun launchSave(block: suspend (MediaItem, VideoInfo) -> Outcome) {
        val item = _item.value ?: return
        val info = _info.value ?: return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _progress.value = 0f
            try {
                _outcomes.send(block(item, info))
            } finally {
                _progress.value = null
                _again.value = false
            }
        }
    }

    private suspend fun export(item: MediaItem, info: VideoInfo, out: File, edit: VideoEdit): Boolean {
        val uri = item.localUri ?: Uri.fromFile(File(item.localFilePath))
        _progress.value = 0f
        return editor.export(uri, info, out, edit) { _progress.value = it }
    }

    private suspend fun finish(out: File): Outcome {
        withContext(Dispatchers.IO) { downloadRepository.reexportToMediaStore(out.absolutePath) }
        libraryRepository.refreshLibrary()
        return Outcome.Saved
    }

    /** "Title (edit).mp4" / "Title (16 MB).mp4" in AnyDrop's videos, numbered when taken. */
    private suspend fun outputFile(item: MediaItem, label: String): File = withContext(Dispatchers.IO) {
        val dir = libraryRepository.getVideoDir()
        // Not "Title [quality]": that's how the downloads list a video's copies.
        val base = "${FileNameHelper.songTitle(item.title).ifBlank { "Video" }} ($label)"
        val taken = dir.list().orEmpty().map { File(it).nameWithoutExtension } +
            libraryRepository.mediaItems.value.map { File(it.title).nameWithoutExtension }
        File(dir, "${FileNameHelper.nextFreeBase(base, taken)}.mp4")
    }
}
