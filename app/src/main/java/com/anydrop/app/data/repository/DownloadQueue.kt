package com.anydrop.app.data.repository

import android.content.ActivityNotFoundException
import com.anydrop.app.engine.ClipRange
import kotlinx.coroutines.delay
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.anydrop.app.R
import com.anydrop.app.appDownloadScope
import com.anydrop.app.data.model.DownloadState
import com.anydrop.app.engine.MediaSniffer
import com.anydrop.app.engine.TorrentFileKind
import com.anydrop.app.engine.YtDlpEngine
import com.anydrop.app.engine.YtDlpEngine.FormatInfo
import com.anydrop.app.engine.YtDlpFormatParser
import com.anydrop.app.service.DownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

enum class TaskStatus { RUNNING, DONE, FAILED, CANCELLED }
enum class TaskKind { VIDEO, AUDIO, IMAGE }

/** Everything needed to (re)start a download — kept on the task so RETRY works from anywhere. */
data class DownloadRequest(
    val url: String,
    val format: FormatInfo,
    val title: String,
    val creator: String = "",
    val webpageUrl: String = "",
    /** Browser session cookies for media found on a page (never written to disk). */
    val cookieHeader: String? = null,
    /** The voice to save when the video has several audio languages (blank = the usual audio). */
    val audioLanguage: String = "",
    /** Subtitles to save next to the video (a yt-dlp language code; blank = none). */
    val subtitleLanguage: String = "",
    /** Save only this stretch of the video, in seconds (both 0 = all of it). */
    val clipStart: Int = 0,
    val clipEnd: Int = 0,
    /** The library collection the finished file goes into (blank = none). */
    val collectionId: String = ""
) {
    val isClip: Boolean get() = clipEnd > clipStart
    val clip: IntRange? get() = if (isClip) clipStart..clipEnd else null
}

/** One row of the download tracker. [tag] is the output path — also the notification tag. */
data class DownloadTask(
    val tag: String,
    val title: String,
    val quality: String,
    val kind: TaskKind,
    val request: DownloadRequest,
    val status: TaskStatus = TaskStatus.RUNNING,
    val percent: Int = 0,
    val phase: String = "",
    val speed: String = "",
    val eta: String = "",
    val sizeText: String = "",
    val error: String = "",
    /** The tool's own error output behind [error], for "Copy error details". */
    val errorDetail: String = "",
    val filePath: String = "",
    val startedAt: Long = System.currentTimeMillis(),
    /** In the queue, not downloading yet (its turn, or Wi-Fi, hasn't come). */
    val queued: Boolean = false,
    /** Queued, held back by "Wi-Fi only" while the phone is on mobile data. */
    val waitingForWifi: Boolean = false
) {
    /** Queued or downloading (a PAUSE stops it). */
    val isActive: Boolean get() = status == TaskStatus.RUNNING
}

/**
 * The download tracker: every download started from the deck, the share sheet or the
 * browser shows up here with live progress, and can be paused, resumed, retried or opened.
 * Downloads run in [appDownloadScope], not in a ViewModel, each starting when [DownloadGate]
 * gives it its turn ("Downloads at once", "Wi-Fi only"). The list itself is kept on disk
 * ([DownloadListStore]), so it's still there after Android closes the app.
 */
@Singleton
class DownloadQueue @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadRepository: DownloadRepository,
    private val libraryRepository: LibraryRepository,
    private val cookieRepository: CookieRepository,
    private val settingsRepository: SettingsRepository,
    private val store: DownloadListStore,
    private val gate: DownloadGate,
    private val collections: CollectionsRepository
) {
    private val _tasks = MutableStateFlow(restore(store.load()))
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val jobs = ConcurrentHashMap<String, Job>()

    init {
        // Saved whenever a download is added, removed or changes state; progress ticks aren't.
        appDownloadScope.launch {
            _tasks
                .map { list -> list.map { it.copy(phase = "", speed = "", eta = "", percent = if (it.isActive) 0 else it.percent) } }
                .distinctUntilChanged()
                .collect(store::save)
        }
    }

    /**
     * The saved list as the app reopens. A download that was running is no longer: it finished
     * if its file is complete, otherwise it was interrupted and RETRY carries on from its
     * partial file.
     */
    private fun restore(saved: List<DownloadTask>): List<DownloadTask> = saved.map { task ->
        if (!task.isActive) return@map task
        val out = File(task.tag)
        val complete = out.isFile && out.length() > 0L && !File(task.tag + ".part").exists()
        if (complete) {
            addToCollection(task.request, out.nameWithoutExtension)
            task.copy(status = TaskStatus.DONE, percent = 100, filePath = out.absolutePath, sizeText = sizeLabel(out.length()))
        } else {
            task.copy(status = TaskStatus.FAILED, error = context.getString(R.string.download_interrupted_retry))
        }
    }

    /** Queues one download; it starts when it gets its turn. Returns its tag (= [outputPath]). */
    fun launch(request: DownloadRequest, outputPath: String): String {
        launchAll(listOf(request to outputPath))
        return outputPath
    }

    /** Several downloads (a playlist, a carousel, a page's videos), started in this order. */
    fun launchBatch(items: List<Pair<DownloadRequest, String>>) = launchAll(items)

    private fun launchAll(items: List<Pair<DownloadRequest, String>>) {
        if (items.isEmpty()) return
        items.forEach { (request, path) ->
            jobs.remove(path)?.cancel()
            addTask(request, path, R.string.progress_queued)
        }
        // The notification stays up while downloads wait their turn or for Wi-Fi.
        DownloadService.register(context, items.map { it.second }, items.first().first.title)
        items.forEach { (request, path) -> jobs[path] = appDownloadScope.launch { runWhenAllowed(request, path) } }
    }

    /** Waits for [tag]'s turn (see [DownloadGate]), then downloads it. */
    private suspend fun runWhenAllowed(request: DownloadRequest, tag: String) {
        try {
            gate.awaitTurn(tag) { wait ->
                val wifi = wait == DownloadGate.Wait.WIFI
                update(tag) {
                    it.copy(
                        phase = context.getString(if (wifi) R.string.progress_waiting_wifi else R.string.progress_queued),
                        waitingForWifi = wifi
                    )
                }
                DownloadService.setWaitingForWifi(context, tag, wifi)
            }
            // Paused while it waited.
            if (_tasks.value.firstOrNull { it.tag == tag }?.status != TaskStatus.RUNNING) return
            update(tag) { it.copy(phase = context.getString(R.string.progress_starting), queued = false, waitingForWifi = false) }
            DownloadService.startDownload(context, tag, request.title)
            val missing = missingSpace(request, tag)
            if (missing != null) fail(tag, request, DownloadState.Error(missing)) else run(request, tag)
        } finally {
            gate.release(tag)
        }
    }

    /** Pauses a download (queued or running). Its partial file is kept: RESUME carries on from it. */
    fun cancel(tag: String) {
        val task = _tasks.value.firstOrNull { it.tag == tag } ?: return
        if (!task.isActive) return
        update(tag) { it.copy(status = TaskStatus.CANCELLED, speed = "", eta = "", waitingForWifi = false) }
        stop(tag)
    }

    private fun stop(tag: String) {
        downloadRepository.cancelDownload(tag)
        DownloadService.cancelDownload(context, tag)
        jobs.remove(tag)?.cancel()
    }

    /** Pauses every queued and running download. */
    fun pauseAll() {
        // All marked paused first, so a waiting one can't take a slot freed by another's pause.
        val active = _tasks.value.filter { it.isActive }.map { it.tag }.toSet()
        _tasks.update { list ->
            list.map { if (it.tag in active) it.copy(status = TaskStatus.CANCELLED, speed = "", eta = "", waitingForWifi = false) else it }
        }
        active.forEach(::stop)
    }

    /** Resumes every paused download, in the order they were first added. */
    fun resumeAll() {
        _tasks.value.filter { it.status == TaskStatus.CANCELLED }.sortedBy { it.startedAt }.forEach { retry(it.tag) }
    }

    /** Lets a download waiting for Wi-Fi go ahead on mobile data. */
    fun useMobileData(tag: String) = gate.allowMobileData(tag)

    fun retry(tag: String) {
        val task = _tasks.value.firstOrNull { it.tag == tag } ?: return
        if (task.isActive) return
        // Session cookies aren't saved with the list: a restored page video gets them again.
        val request = task.request.let { r ->
            if (r.cookieHeader == null && r.format.isFromPage) r.copy(cookieHeader = MediaSniffer.cookieHeaderFor(r.format.directUrl)) else r
        }
        // A row saved by an older version can hold a name too long for Android to create (it
        // failed for that): it starts again under one that fits.
        val old = File(tag)
        val name = FileNameHelper.creatable(old.name)
        val path = if (name == old.name) tag else File(old.parentFile, name).path
        if (path != tag) dismiss(tag)
        launch(request, path)
    }

    fun dismiss(tag: String) {
        val removed = _tasks.value.filter { it.tag == tag && !it.isActive }
        _tasks.update { list -> list.filterNot { it.tag == tag && !it.isActive } }
        removed.forEach(::deletePartials)
    }

    fun clearFinished() {
        val removed = _tasks.value.filter { !it.isActive }
        _tasks.update { list -> list.filter { it.isActive } }
        removed.forEach(::deletePartials)
    }

    /** A download leaving the list won't be resumed: its partial files go too. */
    private fun deletePartials(task: DownloadTask) {
        if (task.status == TaskStatus.DONE) return
        val out = File(task.tag)
        val prefixes = YtDlpEngine.partialFilePrefixes(task.tag)
        appDownloadScope.launch {
            out.parentFile?.listFiles()?.forEach { f ->
                val unfinished = f.name.startsWith(".temp_") || f.name.endsWith(".part") || f.name.endsWith(".ytdl")
                if (f.isFile && unfinished && prefixes.any { f.name.startsWith(it) }) f.delete()
            }
        }
    }

    /** Opens a finished download in whatever app handles it. */
    fun open(tag: String) {
        val task = _tasks.value.firstOrNull { it.tag == tag } ?: return
        val mime = when (task.kind) {
            TaskKind.IMAGE -> "image/*"
            TaskKind.AUDIO -> "audio/*"
            TaskKind.VIDEO -> "video/*"
        }
        // Torrent files end up in the gallery only (a content:// address).
        val uri = if (task.filePath.startsWith("content://")) {
            Uri.parse(task.filePath)
        } else {
            val file = File(task.filePath)
            if (!file.exists()) return
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.error_no_app_to_open, Toast.LENGTH_SHORT).show()
        }
    }

    private fun addTask(request: DownloadRequest, tag: String, phase: Int = R.string.progress_starting) {
        val format = request.format
        val kind = when {
            format.isImage -> TaskKind.IMAGE
            format.isAudioOnly -> TaskKind.AUDIO
            else -> TaskKind.VIDEO
        }
        val task = DownloadTask(
            tag = tag,
            title = request.title.ifBlank { File(tag).nameWithoutExtension },
            quality = format.resolution + request.clip?.let { " · ${ClipRange.format(it.first)}–${ClipRange.format(it.last)}" }.orEmpty(),
            kind = kind,
            request = request,
            phase = context.getString(phase),
            queued = true
        )
        _tasks.update { list -> listOf(task) + list.filterNot { it.tag == tag } }
    }

    private fun update(tag: String, transform: (DownloadTask) -> DownloadTask) {
        _tasks.update { list -> list.map { if (it.tag == tag) transform(it) else it } }
    }

    private fun flowFor(request: DownloadRequest, outputPath: String): Flow<DownloadState> {
        val format = request.format
        val cookieFile = cookieRepository.getCookieFile().takeIf { it.exists() }
        return when {
            format.isTorrent -> downloadRepository.downloadTorrent(request.url, format.torrentFiles, ::torrentFolder)
            format.isLink -> linkFlow(request, outputPath, cookieFile)
            format.isImage -> downloadRepository.downloadImage(request.url, outputPath, format.id, cookieFile, format.imageUrl)
            format.isFromPage -> downloadRepository.downloadDirect(
                request.webpageUrl.ifBlank { request.url }, format, outputPath, request.cookieHeader
            )
            format.isAudioOnly -> downloadRepository.downloadAudio(
                request.url, outputPath, cookieFile, request.audioLanguage, formatId = format.id, abr = format.abr,
                song = YtDlpEngine.SongTags(request.title, request.creator, format.previewUrl), clip = request.clip
            )
            // A part of the video: yt-dlp fetches just that stretch, picture and sound together.
            request.isClip -> {
                val voice = request.audioLanguage.takeIf { it.isNotBlank() }?.let { "[language=$it]" } ?: "[ext=m4a]"
                val ownSound = format.acodec.isNotEmpty() && format.acodec != "none" && request.audioLanguage.isBlank()
                val selector = if (ownSound) format.id else "${format.id}+bestaudio$voice/${format.id}+bestaudio/best"
                downloadRepository.download(request.url, outputPath, selector, cookieFile, request.clip)
            }
            // A chosen voice goes with any video, even one that has its own audio (only its picture is kept).
            format.acodec.isNotEmpty() && format.acodec != "none" && request.audioLanguage.isBlank() ->
                downloadRepository.download(request.url, outputPath, format.id, cookieFile)
            else -> {
                val height = YtDlpFormatParser.extractHeight(format.resolution).takeIf { it > 0 } ?: 1080
                downloadRepository.downloadWithMerge(request.url, outputPath, format.id, height, cookieFile, request.audioLanguage)
            }
        }
    }

    /**
     * A video linked from a page (picked in "whole page" mode without choosing a quality): its
     * page is read now and the best quality the Maximum quality setting allows is downloaded.
     */
    private fun linkFlow(request: DownloadRequest, outputPath: String, cookieFile: File?): Flow<DownloadState> = flow {
        emit(DownloadState.Progress(0, phase = context.getString(R.string.progress_finding_video)))
        val formats = try {
            downloadRepository.getFormats(request.url, cookieFile).formats
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(DownloadState.Error(e.message ?: context.getString(R.string.error_no_media_found)))
            return@flow
        }
        val best = bestVideo(formats)
        if (best == null) {
            emit(DownloadState.Error(context.getString(R.string.error_no_media_found)))
            return@flow
        }
        val resolved = request.copy(
            format = best,
            cookieHeader = if (best.isFromPage) MediaSniffer.cookieHeaderFor(best.directUrl) else null
        )
        // The tracker shows the quality found, and RETRY starts from it instead of looking again.
        update(outputPath) { it.copy(quality = best.resolution, request = resolved) }
        emitAll(flowFor(resolved, outputPath))
    }

    /** Where a torrent's finished files go, by kind (null = not kept). */
    private fun torrentFolder(kind: TorrentFileKind): File? = when (kind) {
        TorrentFileKind.VIDEO -> libraryRepository.getVideoDir()
        TorrentFileKind.AUDIO -> libraryRepository.getAudioDir()
        TorrentFileKind.IMAGE -> libraryRepository.getImageDir()
        TorrentFileKind.OTHER -> null
    }

    private fun bestVideo(formats: List<FormatInfo>): FormatInfo? {
        val videos = formats.filter { !it.isImage && !it.isAudioOnly && !it.isLink }
        val max = settingsRepository.maxQualityHeight
        return videos.firstOrNull { YtDlpFormatParser.extractHeight(it.resolution) in 1..max } ?: videos.firstOrNull()
    }

    /**
     * "Not enough space" when the download's known size won't fit, else null. Sizes are often
     * estimates, so only a clear shortfall stops it (a resumed download's part file counts as there).
     */
    private fun missingSpace(request: DownloadRequest, tag: String): String? {
        val size = request.format.filesize
        if (size <= 0) return null
        val folder = File(tag).parentFile ?: return null
        val free = runCatching { android.os.StatFs(folder.path).availableBytes }.getOrNull() ?: return null
        val done = File("$tag.part").length()
        if (free >= size - done + SPACE_MARGIN) return null
        return context.getString(R.string.error_not_enough_space, sizeLabel(size), sizeLabel(free))
    }

    private fun fail(tag: String, request: DownloadRequest, error: DownloadState.Error) {
        update(tag) {
            it.copy(status = TaskStatus.FAILED, error = error.message, errorDetail = error.detail, speed = "", eta = "")
        }
        DownloadService.notifyFailed(context, tag, request.title.ifBlank { context.getString(R.string.error_download_failed) })
    }

    /**
     * Downloads [tag], trying again by itself when the connection was the problem: after a
     * short wait, or as soon as the phone is back online. Each try carries on from the part file.
     */
    private suspend fun run(request: DownloadRequest, tag: String) {
        var attempt = 0
        while (true) {
            // A link whose video was found on an earlier try keeps what it found.
            val current = _tasks.value.firstOrNull { it.tag == tag }?.request ?: request
            val failure = runOnce(current, tag) ?: return
            if (_tasks.value.firstOrNull { it.tag == tag }?.status != TaskStatus.RUNNING) return
            val offline = !gate.online.value
            val again = attempt < DownloadRetry.MAX_ATTEMPTS &&
                (offline || DownloadRetry.isTransient(failure.message + "\n" + failure.detail))
            if (!again) {
                fail(tag, current, failure)
                return
            }
            attempt++
            update(tag) {
                it.copy(
                    phase = context.getString(if (offline) R.string.progress_waiting_connection else R.string.progress_retrying),
                    speed = "", eta = ""
                )
            }
            gate.awaitOnline()
            delay(DownloadRetry.delayMs(attempt))
        }
    }

    /** One try. Returns its failure, or null when it ended any other way (finished, paused). */
    private suspend fun runOnce(request: DownloadRequest, tag: String): DownloadState.Error? {
        var failure: DownloadState.Error? = null
        flowFor(request, tag).collect { state ->
            // A STOP from the user wins over late events from the dying process.
            if (_tasks.value.firstOrNull { it.tag == tag }?.status == TaskStatus.CANCELLED) return@collect
            when (state) {
                is DownloadState.Progress -> {
                    update(tag) {
                        it.copy(
                            percent = maxOf(it.percent, state.percentage).coerceIn(0, 100),
                            phase = state.phase,
                            speed = state.speed,
                            eta = state.eta,
                            sizeText = state.sizeText.ifBlank { it.sizeText }
                        )
                    }
                    DownloadService.updateProgress(context, tag, state.percentage)
                }
                is DownloadState.Completed -> {
                    val path = state.mediaItem.localFilePath
                    if (request.subtitleLanguage.isNotBlank() && !request.format.isAudioOnly && !request.format.isImage) {
                        update(tag) { it.copy(phase = context.getString(R.string.progress_subtitles)) }
                        downloadRepository.downloadSubtitles(request.url, request.subtitleLanguage, path, cookieRepository.getCookieFile().takeIf { it.exists() })
                    }
                    libraryRepository.writeMetadata(
                        mediaFilePath = path,
                        url = request.webpageUrl.ifBlank { request.url },
                        creator = request.creator,
                        creatorUrl = "",
                        title = request.title
                    )
                    update(tag) {
                        it.copy(
                            status = TaskStatus.DONE, percent = 100, phase = "", speed = "", eta = "",
                            filePath = path,
                            sizeText = (File(path).length().takeIf { l -> l > 0 } ?: state.mediaItem.fileSize.takeIf { l -> l > 0 })
                                ?.let(::sizeLabel) ?: it.sizeText
                        )
                    }
                    // A finished download's title is its file's name without the extension.
                    addToCollection(request, state.mediaItem.title)
                    DownloadService.finishDownload(context, tag, request.title.ifBlank { context.getString(R.string.download_complete) })
                    libraryRepository.refreshLibrary()
                }
                is DownloadState.Error -> failure = state
                is DownloadState.Cancelled -> update(tag) { it.copy(status = TaskStatus.CANCELLED, speed = "", eta = "") }
                DownloadState.Idle -> Unit
            }
        }
        return failure
    }

    /** A finished download goes into the collection picked for it (if that still exists). */
    private fun addToCollection(request: DownloadRequest, fileName: String) {
        if (request.collectionId.isNotBlank()) collections.addFile(request.collectionId, fileName)
    }

    private companion object {
        /** Room left over after a download, so the phone isn't filled to the last byte. */
        const val SPACE_MARGIN = 50_000_000L
    }

    private fun sizeLabel(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> String.format(java.util.Locale.US, "%.1f GB", bytes / 1e9)
        bytes >= 1_000_000 -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1e6)
        else -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1e3)
    }
}
