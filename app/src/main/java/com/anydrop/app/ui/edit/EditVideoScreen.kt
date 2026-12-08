package com.anydrop.app.ui.edit

import android.text.format.DateUtils
import android.view.TextureView
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.anydrop.app.R
import com.anydrop.app.engine.VideoEdit
import com.anydrop.app.engine.VideoEdits
import com.anydrop.app.engine.VideoInfo
import com.anydrop.app.engine.sizeLabel
import com.anydrop.app.ui.components.AppChip
import com.anydrop.app.ui.components.PillButton
import com.anydrop.app.ui.components.PillStyle
import com.anydrop.app.ui.components.SectionLabel
import com.anydrop.app.ui.theme.Amber
import com.anydrop.app.ui.theme.DarkGray
import com.anydrop.app.ui.theme.MediumGray
import com.anydrop.app.ui.theme.TextMuted
import com.anydrop.app.ui.theme.White
import kotlinx.coroutines.delay
import androidx.media3.common.MediaItem as Media3Item

/** A crop shape: its name (a text, or a ratio like "9:16") and width/height; null keeps the whole picture. */
private class Crop(val name: Int?, val ratio: String, val aspect: Float?)

private val CROPS = listOf(
    Crop(R.string.crop_original, "", null),
    Crop(R.string.crop_square, "", 1f),
    Crop(null, "9:16", 9f / 16f),
    Crop(null, "16:9", 16f / 9f),
    Crop(null, "4:5", 4f / 5f)
)

/** The shortest part a cut keeps. */
private const val MIN_CUT_MS = 1_000f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditVideoScreen(onBack: () -> Unit, viewModel: EditVideoViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val item by viewModel.item.collectAsState()
    val info by viewModel.info.collectAsState()
    val notFound by viewModel.notFound.collectAsState()
    val progress by viewModel.progress.collectAsState()
    val again by viewModel.again.collectAsState()
    val fileBytes by viewModel.fileBytes.collectAsState()
    val compress = viewModel.compressMode
    val saving = progress != null

    LaunchedEffect(notFound) {
        if (notFound) {
            Toast.makeText(context, R.string.edit_not_found, Toast.LENGTH_SHORT).show()
            onBack()
        }
    }
    LaunchedEffect(Unit) {
        viewModel.outcomes.collect { outcome ->
            when (outcome) {
                EditVideoViewModel.Outcome.Saved -> {
                    Toast.makeText(context, R.string.edit_saved, Toast.LENGTH_SHORT).show()
                    onBack()
                }
                is EditVideoViewModel.Outcome.Failed ->
                    Toast.makeText(context, context.getString(outcome.message, outcome.arg), Toast.LENGTH_LONG).show()
            }
        }
    }

    // The choices (in ms of the video, and the edits).
    var startMs by rememberSaveable { mutableFloatStateOf(0f) }
    var endMs by rememberSaveable { mutableFloatStateOf(-1f) }
    var rotation by rememberSaveable { mutableIntStateOf(0) }
    var cropIndex by rememberSaveable { mutableIntStateOf(0) }
    var mute by rememberSaveable { mutableStateOf(false) }
    var sizeMb by rememberSaveable { mutableStateOf<Int?>(null) }
    val duration = (info?.durationMs ?: 0L).toFloat()
    if (endMs < 0f && duration > 0f) endMs = duration

    // Preview: plays the part kept, over and over; the encoder needs the decoder back while saving.
    val player = remember { ExoPlayer.Builder(context).build().apply { repeatMode = Player.REPEAT_MODE_OFF } }
    var playing by remember { mutableStateOf(false) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(item) {
        val uri = item?.localUri ?: return@LaunchedEffect
        player.setMediaItem(Media3Item.fromUri(uri))
        player.prepare()
    }
    LaunchedEffect(saving) {
        if (saving) player.stop() else if (item != null && player.playbackState == Player.STATE_IDLE) player.prepare()
    }
    // A long save gets no touches: the phone mustn't sleep in the middle of it.
    val view = LocalView.current
    DisposableEffect(saving) {
        view.keepScreenOn = saving
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(playing, startMs, endMs) {
        while (playing && !compress) {
            val at = player.currentPosition
            if (at >= endMs || at < startMs - 500) player.seekTo(startMs.toLong())
            delay(50)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(DarkGray)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_desc), tint = White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (compress) R.string.compress_title else R.string.edit_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = White
                )
                Text(
                    item?.title.orEmpty(),
                    color = TextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(textDirection = TextDirection.Content)
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
        ) {
            info?.let { EditPreview(player, it, rotation, if (compress) null else CROPS[cropIndex].aspect) }
            if (!compress && !saving) {
                IconButton(
                    onClick = {
                        if (playing) player.pause() else {
                            if (player.currentPosition !in startMs.toLong() until endMs.toLong()) player.seekTo(startMs.toLong())
                            player.play()
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        stringResource(if (playing) R.string.pip_pause else R.string.play_desc),
                        tint = Color.White
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        val info = info
        if (info != null) {
            if (compress) {
                val options = remember(info, fileBytes) {
                    VideoEdits.SIZES_MB.filter { it * 1_000_000L < fileBytes * 0.95 }
                        .mapNotNull { mb -> VideoEdits.compressPlan(mb * 1_000_000L, info)?.let { mb to it } }
                }
                LaunchedEffect(options) {
                    if (sizeMb == null || options.none { it.first == sizeMb }) {
                        sizeMb = (options.firstOrNull { it.first == 16 } ?: options.lastOrNull())?.first
                    }
                }
                Text(
                    stringResource(R.string.compress_now, sizeLabel(fileBytes), "${info.shortSide}p", DateUtils.formatElapsedTime(info.durationMs / 1000)),
                    color = TextMuted,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(12.dp))
                SectionLabel(stringResource(R.string.compress_size))
                Spacer(Modifier.height(8.dp))
                when {
                    fileBytes in 1 until 10_500_000L -> Text(stringResource(R.string.compress_already_small), color = White, fontSize = 14.sp)
                    options.isEmpty() -> Text(stringResource(R.string.compress_too_long), color = White, fontSize = 14.sp)
                    else -> {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            options.forEach { (mb, _) ->
                                // Isolated: "16 MB" reads the same in right-to-left text.
                                AppChip("\u2068$mb MB\u2069", selected = sizeMb == mb, onClick = { if (!saving) sizeMb = mb })
                            }
                        }
                        options.firstOrNull { it.first == sizeMb }?.let { (_, plan) ->
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.compress_picture, "${plan.shortSide}p"), color = TextMuted, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel(stringResource(R.string.edit_cut), Modifier.weight(1f))
                    Text(
                        stringResource(R.string.edit_cut_range, clock(startMs), clock(endMs), clock(endMs - startMs)),
                        color = TextMuted,
                        fontSize = 13.sp,
                        // Start on the left, like the slider under it.
                        style = TextStyle(textDirection = TextDirection.Ltr)
                    )
                }
                // Left to right in every language, like the player's seek bar.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    RangeSlider(
                        value = startMs..endMs.coerceAtLeast(startMs),
                        onValueChange = { range ->
                            if (saving || range.endInclusive - range.start < MIN_CUT_MS) return@RangeSlider
                            val movedEnd = range.endInclusive != endMs
                            startMs = range.start
                            endMs = range.endInclusive
                            player.pause()
                            player.seekTo((if (movedEnd) endMs else startMs).toLong())
                        },
                        valueRange = 0f..duration,
                        // The handles sit at the screen's edges, where a drag is also the system's Back.
                        modifier = Modifier.systemGestureExclusion(),
                        colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber, inactiveTrackColor = MediumGray)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppChip(
                        stringResource(R.string.edit_turn),
                        selected = rotation != 0,
                        icon = Icons.Filled.Rotate90DegreesCw,
                        onClick = { if (!saving) rotation = (rotation + 90) % 360 }
                    )
                    AppChip(
                        stringResource(if (mute) R.string.edit_sound_off else R.string.edit_sound_on),
                        selected = mute,
                        icon = if (mute) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        onClick = {
                            if (!saving) {
                                mute = !mute
                                player.volume = if (mute) 0f else 1f
                            }
                        }
                    )
                }
                Spacer(Modifier.height(12.dp))
                SectionLabel(stringResource(R.string.edit_crop))
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CROPS.forEachIndexed { i, crop ->
                        AppChip(
                            crop.name?.let { stringResource(it) } ?: crop.ratio,
                            selected = cropIndex == i,
                            onClick = { if (!saving) cropIndex = i }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        val shown = progress
        if (shown != null) {
            LinearProgressIndicator(
                progress = { shown },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = Amber,
                trackColor = MediumGray
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (again) R.string.compress_saving_again else R.string.edit_saving, (shown * 100).toInt()),
                    color = White,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                PillButton(stringResource(R.string.btn_cancel), onClick = viewModel::cancel, style = PillStyle.Ghost, small = true)
            }
        } else {
            val untouched = startMs <= 0f && endMs >= duration && rotation == 0 && cropIndex == 0 && !mute
            PillButton(
                text = stringResource(R.string.edit_save),
                onClick = {
                    player.pause()
                    if (compress) sizeMb?.let(viewModel::compress)
                    else viewModel.save(
                        VideoEdit(
                            startMs = startMs.toLong(),
                            endMs = endMs.toLong().takeIf { endMs < duration },
                            rotation = rotation,
                            aspect = CROPS[cropIndex].aspect,
                            mute = mute
                        )
                    )
                },
                enabled = info != null && if (compress) sizeMb != null else !untouched,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

/**
 * The video as it will come out: turned by [rotation], with what a crop to [aspect] leaves out
 * dimmed. A TextureView, so it turns (and fades) with the screen.
 */
@Composable
private fun EditPreview(player: ExoPlayer, info: VideoInfo, rotation: Int, aspect: Float?) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val turned = rotation % 180 != 0
        val shownW = (if (turned) info.height else info.width).toFloat()
        val shownH = (if (turned) info.width else info.height).toFloat()
        val scale = minOf(constraints.maxWidth / shownW, constraints.maxHeight / shownH)
        val density = LocalDensity.current
        with(density) {
            AndroidView(
                factory = { ctx -> TextureView(ctx).also { player.setVideoTextureView(it) } },
                modifier = Modifier
                    .requiredSize((info.width * scale).toDp(), (info.height * scale).toDp())
                    .graphicsLayer { rotationZ = rotation.toFloat() }
            )
            Canvas(Modifier.requiredSize((shownW * scale).toDp(), (shownH * scale).toDp())) {
                val (cw, ch) = VideoEdits.cropSize(size.width, size.height, aspect)
                val left = (size.width - cw) / 2f
                val top = (size.height - ch) / 2f
                val dim = Color.Black.copy(alpha = 0.6f)
                if (top > 0.5f) {
                    drawRect(dim, Offset.Zero, Size(size.width, top))
                    drawRect(dim, Offset(0f, top + ch), Size(size.width, size.height - top - ch))
                }
                if (left > 0.5f) {
                    drawRect(dim, Offset.Zero, Size(left, size.height))
                    drawRect(dim, Offset(left + cw, 0f), Size(size.width - left - cw, size.height))
                }
                if (aspect != null) drawRect(Color.White, Offset(left, top), Size(cw, ch), style = Stroke(2.dp.toPx()))
            }
        }
    }
}

private fun clock(ms: Float): String = DateUtils.formatElapsedTime((ms / 1000f).toLong().coerceAtLeast(0))
