package com.anydrop.app.engine

import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Codec
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** A video's picture size as shown (its rotation tag applied), length, and whether it has sound. */
data class VideoInfo(val width: Int, val height: Int, val durationMs: Long, val hasSound: Boolean) {
    val shortSide: Int get() = minOf(width, height)
}

/** What to change in a video; each part left at its default stays as it is. */
data class VideoEdit(
    val startMs: Long = 0L,
    /** Where the kept part ends; null = the video's end. */
    val endMs: Long? = null,
    /** A clockwise turn: 0, 90, 180 or 270. */
    val rotation: Int = 0,
    /** The picture cut to this width/height from its middle; null = the whole picture. */
    val aspect: Float? = null,
    val mute: Boolean = false,
    /** The picture's shorter side after the turn and the cut; null = as it is. */
    val shortSide: Int? = null,
    /** Bits per second for the picture; null = the encoder's choice for its size. */
    val videoBitrate: Int? = null,
    val audioBitrate: Int = VideoEdits.AUDIO_BITRATE
)

/** The sums behind [VideoEditor]: picture sizes, and what a target file size allows. */
object VideoEdits {
    const val AUDIO_BITRATE = 128_000
    /** "Compress" sizes offered, in MB (millions of bytes, so a file is under them in any count). */
    val SIZES_MB = listOf(10, 16, 25, 50, 100)
    // The smallest picture bitrate each size still looks fine at (H.264), biggest first.
    private val LADDER = listOf(1080 to 2_500_000, 720 to 1_200_000, 480 to 600_000, 360 to 300_000, 240 to 0)
    private const val MIN_VIDEO_BITRATE = 150_000
    // Room for the file's own bookkeeping and the encoder overshooting what it was asked for.
    private const val MARGIN = 0.92

    /** The part of a [w]x[h] picture kept when it's cut to [aspect] (width/height) from its middle. */
    fun cropSize(w: Float, h: Float, aspect: Float?): Pair<Float, Float> = when {
        aspect == null || w <= 0f || h <= 0f -> w to h
        w / h > aspect -> h * aspect to h
        else -> w to w / aspect
    }

    /** The finished picture's width and height (even numbers) for a [w]x[h] video with [edit]'s turn, cut and size. */
    fun outputSize(w: Int, h: Int, edit: VideoEdit): Pair<Int, Int> {
        val turned = edit.rotation % 180 != 0
        var (cw, ch) = cropSize((if (turned) h else w).toFloat(), (if (turned) w else h).toFloat(), edit.aspect)
        val short = minOf(cw, ch)
        edit.shortSide?.let { target -> if (target < short) { cw *= target / short; ch *= target / short } }
        return even(cw) to even(ch)
    }

    private fun even(x: Float) = maxOf(2, (x / 2f).roundToInt() * 2)

    data class Plan(val videoBitrate: Int, val audioBitrate: Int, val shortSide: Int)

    /** Bitrates and picture size that keep a video of [info] under [targetBytes]; null when it's too long for that. */
    fun compressPlan(targetBytes: Long, info: VideoInfo): Plan? {
        val seconds = info.durationMs / 1000.0
        if (seconds <= 0) return null
        val total = targetBytes * 8 * MARGIN / seconds
        val audio = when {
            !info.hasSound -> 0
            total >= 1_000_000 -> AUDIO_BITRATE
            else -> 64_000
        }
        val video = (total - audio).toInt()
        if (video < MIN_VIDEO_BITRATE) return null
        // The video's own size (576p stays 576p when there's room), else the ladder's sizes below it.
        val sides = (listOf(minOf(info.shortSide, LADDER.first().first)) + LADDER.map { it.first }.filter { it < info.shortSide }).distinct()
        return Plan(video, audio, sides.firstOrNull { least(it) <= video } ?: sides.last())
    }

    /** The least picture bitrate [side]p still looks fine at: that of the ladder's next size up. */
    private fun least(side: Int): Int = LADDER.lastOrNull { it.first >= side }?.second ?: LADDER.first().second

    /**
     * The [plan] again after a try came out at [gotBytes] instead of under [targetBytes]: less data a second
     * and one size smaller, since an encoder that overshot once rarely gets lower at the same size.
     */
    fun lowered(plan: Plan, targetBytes: Long, gotBytes: Long): Plan = plan.copy(
        videoBitrate = (plan.videoBitrate * targetBytes.toDouble() / gotBytes * MARGIN).toInt(),
        shortSide = LADDER.firstOrNull { it.first < plan.shortSide }?.first ?: plan.shortSide
    )
}

/**
 * Cuts, turns, crops, mutes and shrinks videos with Android's own encoder (Media3 Transformer).
 * The result is always a new MP4 (H.264 + AAC), the kind every app takes.
 */
@Singleton
@OptIn(UnstableApi::class)
class VideoEditor @Inject constructor(@ApplicationContext private val context: Context) {

    fun info(uri: Uri): VideoInfo? = runCatching {
        MediaMetadataRetriever().run {
            try {
                setDataSource(context, uri)
                fun num(key: Int) = extractMetadata(key)?.toLongOrNull() ?: 0L
                val w = num(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
                val h = num(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
                val turned = num(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0L
                VideoInfo(
                    width = if (turned) h else w,
                    height = if (turned) w else h,
                    durationMs = num(MediaMetadataRetriever.METADATA_KEY_DURATION),
                    hasSound = extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
                ).takeIf { it.width > 0 && it.height > 0 && it.durationMs > 0 }
            } finally {
                release()
            }
        }
    }.getOrNull()

    /**
     * Writes [uri] (a video of [info]) with [edit] to [output]; [onProgress] gets 0..1 on the main thread.
     * The file only appears once it's whole: a failed or cancelled try leaves nothing behind.
     */
    suspend fun export(uri: Uri, info: VideoInfo, output: File, edit: VideoEdit, onProgress: (Float) -> Unit): Boolean =
        withContext(Dispatchers.Main) {
            val (w, h) = VideoEdits.outputSize(info.width, info.height, edit)
            val effects = buildList<Effect> {
                // Media3 turns counterclockwise.
                if (edit.rotation % 360 != 0) add(ScaleAndRotateTransformation.Builder().setRotationDegrees(360f - edit.rotation).build())
                add(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
            }
            val clip = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(edit.startMs)
                .apply { edit.endMs?.let { setEndPositionMs(it) } }
                .build()
            val item = EditedMediaItem.Builder(MediaItem.Builder().setUri(uri).setClippingConfiguration(clip).build())
                .setRemoveAudio(edit.mute)
                .setEffects(Effects(emptyList(), effects))
                .build()
            val video = DefaultEncoderFactory.Builder(context)
                .apply {
                    edit.videoBitrate?.let {
                        // A size promise wants the steady mode, where the phone's encoder has it (Media3 fails asking otherwise).
                        setRequestedVideoEncoderSettings(
                            VideoEncoderSettings.Builder().setBitrate(it)
                                .apply { if (steadyBitrate) setBitrateMode(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR) }
                                .build()
                        )
                    }
                }
                .build()
            val done = CompletableDeferred<Boolean>()
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(Encoders(video, edit.audioBitrate))
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        Log.i(TAG, "Saved with ${exportResult.videoEncoderName} at ${exportResult.averageVideoBitrate} b/s")
                        done.complete(true)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        Log.w(TAG, "Video not saved: ${exportException.errorCodeName}", exportException)
                        done.complete(false)
                    }
                })
                .build()
            val temp = File(output.parentFile, ".temp_edit_${System.nanoTime()}.mp4")
            transformer.start(item, temp.absolutePath)
            val progress = launch {
                val holder = ProgressHolder()
                while (true) {
                    if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress / 100f)
                    delay(250)
                }
            }
            try {
                done.await() && temp.length() > 0 && withContext(Dispatchers.IO) { temp.renameTo(output) }
            } finally {
                progress.cancel()
                // Leaving the screen cancels this coroutine: stop the encoder too.
                if (!done.isCompleted) transformer.cancel()
                temp.delete()
            }
        }

    /**
     * Always encodes both picture and sound: a plain copy would keep the old bitrate and could only
     * cut at the video's keyframes. The sound gets [audioBitrate] (Media3 1.4 has no setting for it).
     */
    private class Encoders(private val base: DefaultEncoderFactory, private val audioBitrate: Int) : Codec.EncoderFactory {
        override fun createForAudioEncoding(format: Format): Codec =
            base.createForAudioEncoding(format.buildUpon().setAverageBitrate(audioBitrate).build())

        override fun createForVideoEncoding(format: Format): Codec = base.createForVideoEncoding(format)
        override fun audioNeedsEncoding() = true
        override fun videoNeedsEncoding() = true
    }

    private companion object {
        const val TAG = "VideoEditor"

        val steadyBitrate: Boolean by lazy {
            runCatching {
                MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { codec ->
                    codec.isEncoder && codec.supportedTypes.any { it.equals(MimeTypes.VIDEO_H264, ignoreCase = true) } &&
                        codec.getCapabilitiesForType(MimeTypes.VIDEO_H264).encoderCapabilities
                            .isBitrateModeSupported(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
                }
            }.getOrDefault(false)
        }
    }
}
