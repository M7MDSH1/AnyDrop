package com.anydrop.app.ui.player

import com.anydrop.app.ui.theme.AccentText
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import com.anydrop.app.ui.library.CollectionNameDialog
import com.anydrop.app.ui.library.AddToCollectionDialog
import androidx.compose.material.icons.filled.CreateNewFolder
import com.anydrop.app.service.PlaybackService
import com.anydrop.app.ui.theme.AppFont
import androidx.activity.ComponentActivity
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Rational
import android.util.TypedValue
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionDisabled
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.anydrop.app.PipLeaveHandler
import com.anydrop.app.R
import com.anydrop.app.ui.components.DeleteConfirmDialog
import com.anydrop.app.ui.theme.Amber
import com.anydrop.app.ui.theme.Black
import com.anydrop.app.ui.theme.DarkPalette
import com.anydrop.app.ui.theme.LedRed
import com.anydrop.app.ui.theme.White
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt
import com.anydrop.app.ui.theme.tracked

/**
 * @param externalFile true when playing a file another app opened with AnyDrop:
 *   the file name is shown and there is no delete (the file is not ours).
 */
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel = hiltViewModel(),
    onNavigateToMedia: (String) -> Unit = {},
    onExit: () -> Unit = {},
    externalFile: Boolean = false,
    /** Opened from the music notification: what's playing is shown as it is, not restarted or unpaused. */
    fromNotification: Boolean = false
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val currentMedia by viewModel.currentMedia.collectAsState()
    val nextMediaId by viewModel.nextMediaId.collectAsState()
    val previousMediaId by viewModel.previousMediaId.collectAsState()
    // The heart; null hides it (a file from another app isn't in the library).
    val isFavorite by viewModel.isFavorite.collectAsState()
    val favorite: Boolean? = if (externalFile) null else isFavorite
    val movieMode by viewModel.movieMode.collectAsState()
    val allMedia by viewModel.allMedia.collectAsState()
    // A video being listened to as sound only, from this position.
    val asAudioFrom by viewModel.asAudioFrom.collectAsState()

    // ---- Delete flow (video / image / audio) -------------------------------
    // Confirm → delete → advance to the neighbouring item, or exit when the
    // deleted item was the last one. MediaStore rows owned by OTHER apps need
    // the OS consent flow (same pattern as the library/audio screens).
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingDeleteTarget by rememberSaveable { mutableStateOf<String?>(null) }
    // A video from another app can be deleted when Android lets AnyDrop (asking the user first
    // when another app made it); a file inside another app can't.
    val canDeleteExternal by viewModel.canDeleteExternal.collectAsState()
    val deleteRequest: (() -> Unit)? = if (externalFile && !canDeleteExternal) null else ({ showDeleteConfirm = true })

    // A song (or a video played as sound) being deleted: it stops playing once it's gone.
    var pendingForget by rememberSaveable { mutableStateOf<String?>(null) }

    fun advanceAfterDelete() {
        pendingForget?.let { PlaybackService.forget(context, it) }
        pendingForget = null
        val target = pendingDeleteTarget
        pendingDeleteTarget = null
        if (target != null) onNavigateToMedia(target) else onExit()
    }

    val deleteConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            advanceAfterDelete()
        } else {
            // User declined the OS dialog — the row stays, remain on this item.
            pendingDeleteTarget = null
            pendingForget = null
        }
    }

    fun performDelete() {
        val media = currentMedia ?: return
        showDeleteConfirm = false
        pendingForget = media.id.takeIf { media.isAudio || asAudioFrom != null }
        val result = viewModel.deleteCurrent()
        // Prefer the atomically-captured neighbour from the queue; fall back to
        // the live nav state, and exit only when the item was genuinely last.
        pendingDeleteTarget = result.advanceTargetId ?: nextMediaId ?: previousMediaId
        viewModel.refreshLibrary()
        if (result.consent.consentUris.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pending = MediaStore.createDeleteRequest(context.contentResolver, result.consent.consentUris)
                deleteConsentLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
            } else if (result.consent.consentSender != null) {
                deleteConsentLauncher.launch(IntentSenderRequest.Builder(result.consent.consentSender).build())
            } else {
                advanceAfterDelete()
            }
        } else {
            advanceAfterDelete()
        }
    }

    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            count = 1,
            onConfirm = ::performDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (currentMedia == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(Black),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.player_no_media), color = White.copy(alpha = 0.3f), fontSize = 16.sp)
        }
        return
    }

    val uri = currentMedia!!.localUri
        ?: Uri.fromFile(File(currentMedia!!.localFilePath))

    // Images open in a simple zoomable full-screen viewer, not the video player.
    if (currentMedia!!.isImage) {
        ImageViewerContent(
            uri = uri,
            hasNext = nextMediaId != null,
            hasPrevious = previousMediaId != null,
            onNext = { nextMediaId?.let(onNavigateToMedia) },
            onPrevious = { previousMediaId?.let(onNavigateToMedia) },
            onDeleteRequest = deleteRequest,
            favorite = favorite,
            onToggleFavorite = viewModel::toggleFavorite
        )
        return
    }

    // Audio plays through a background MediaSessionService so it keeps going after
    // the app is exited, with a media notification.
    val listenFrom = asAudioFrom
    if (currentMedia!!.isAudio || listenFrom != null) {
        val videoAsAudio = !currentMedia!!.isAudio
        // Songs: the Audio tab's list is the queue. A video played as sound: just itself.
        val queue = remember(allMedia, currentMedia, videoAsAudio) {
            if (videoAsAudio || externalFile) listOf(currentMedia!!)
            else allMedia.filter { it.isAudio }.ifEmpty { listOf(currentMedia!!) }
        }
        SwipeableContent(
            hasNext = nextMediaId != null,
            hasPrevious = previousMediaId != null,
            onNext = { nextMediaId?.let(onNavigateToMedia) },
            onPrevious = { previousMediaId?.let(onNavigateToMedia) },
            swipeEnabled = !videoAsAudio
        ) {
            AudioPlayerContent(
                queue = queue,
                current = currentMedia!!,
                onCurrentChange = onNavigateToMedia,
                onDeleteRequest = deleteRequest,
                videoAsAudio = videoAsAudio,
                startPositionMs = listenFrom ?: 0L,
                takeOver = !fromNotification
            )
        }
        return
    }

    // Movie mode: a swipe seeks within the video (VideoPlayerContent) instead of changing it.
    SwipeableContent(
        hasNext = nextMediaId != null,
        hasPrevious = previousMediaId != null,
        onNext = { nextMediaId?.let(onNavigateToMedia) },
        onPrevious = { previousMediaId?.let(onNavigateToMedia) },
        swipeEnabled = !movieMode
    ) {
        VideoPlayerContent(
            uri = uri,
            activity = activity,
            viewModel = viewModel,
            hasNext = nextMediaId != null,
            hasPrevious = previousMediaId != null,
            onNext = { nextMediaId?.let(onNavigateToMedia) },
            onPrevious = { previousMediaId?.let(onNavigateToMedia) },
            onDeleteRequest = deleteRequest,
            title = currentMedia!!.title,
            shareItem = currentMedia!!,
            favorite = favorite,
            onToggleFavorite = viewModel::toggleFavorite,
            movieMode = movieMode,
            onToggleMovieMode = viewModel::toggleMovieMode,
            onListen = viewModel::listenAsAudio,
            subtitles = remember(currentMedia) { viewModel.subtitlesFor(currentMedia!!) }
        )
    }
}

@Composable
private fun ImageViewerContent(
    uri: Uri,
    hasNext: Boolean = false,
    hasPrevious: Boolean = false,
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onDeleteRequest: (() -> Unit)? = null,
    favorite: Boolean? = null,
    onToggleFavorite: () -> Unit = {}
) {
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 96.dp.toPx() }
    // Reset zoom/swipe state whenever a different media item opens.
    var scale by remember(uri) { mutableFloatStateOf(1f) }
    var offset by remember(uri) { mutableStateOf(Offset.Zero) }
    var swipeDrag by remember(uri) { mutableFloatStateOf(0f) }
    var isDragging by remember(uri) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Black)
            .graphicsLayer {
                translationX = if (isDragging) swipeDrag * 0.35f else 0f
            }
            .pointerInput(hasNext, hasPrevious) {
                // One handler for everything: at 1× a single-finger drag swipes
                // to the next/previous item; pinch (or any drag while zoomed in)
                // transforms the image. A nested swipe detector can't work here —
                // the transform gesture consumes all drags first.
                detectTransformGestures { _, pan, zoom, _ ->
                    if (zoom != 1f || scale > 1f) {
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                        isDragging = false
                        swipeDrag = 0f
                    } else {
                        swipeDrag += pan.x
                        isDragging = true
                        when {
                            swipeDrag <= -swipeThresholdPx && hasNext -> {
                                onNext()
                                swipeDrag = 0f
                                isDragging = false
                            }
                            swipeDrag >= swipeThresholdPx && hasPrevious -> {
                                onPrevious()
                                swipeDrag = 0f
                                isDragging = false
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = uri,
            contentDescription = stringResource(R.string.image_viewer_desc),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            if (favorite != null) FavoriteButton(favorite, onToggleFavorite, idleTint = White)
            // No delete for a photo inside another app that Android won't let AnyDrop remove.
            onDeleteRequest?.let { requestDelete ->
                IconButton(onClick = requestDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.menu_delete),
                        tint = LedRed
                    )
                }
            }
        }

        // Affordance hint: show which direction is available while the drag moves.
        if (isDragging) {
            val showNext = swipeDrag < 0f && hasNext
            val showPrevious = swipeDrag > 0f && hasPrevious
            if (showNext || showPrevious) {
                Text(
                    text = when {
                        showNext -> stringResource(R.string.swipe_next)
                        showPrevious -> stringResource(R.string.swipe_prev)
                        else -> ""
                    },
                    color = AccentText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    letterSpacing = tracked(2f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoPlayerContent(
    uri: Uri,
    activity: ComponentActivity,
    viewModel: PlayerViewModel,
    hasNext: Boolean = false,
    hasPrevious: Boolean = false,
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onDeleteRequest: (() -> Unit)? = null,
    title: String? = null,
    shareItem: com.anydrop.app.data.model.MediaItem? = null,
    favorite: Boolean? = null,
    onToggleFavorite: () -> Unit = {},
    movieMode: Boolean = false,
    onToggleMovieMode: () -> Unit = {},
    /** Keep playing the sound only (screen off), from this position. */
    onListen: ((Long) -> Unit)? = null,
    /** Subtitles saved with the video, language → file. */
    subtitles: Map<String, File> = emptyMap()
) {
    val context: Context = activity
    FullScreen(activity)
    // Movie mode keeps the viewer on this video: no previous/next (buttons, PiP actions,
    // auto-advance at the end).
    val canPrevious = hasPrevious && !movieMode
    val canNext = hasNext && !movieMode
    val autoAdvance by rememberUpdatedState(canNext)
    val currentOnNext by rememberUpdatedState(onNext)

    val player = remember {
        // HW decoders first (default); fall back to bundled SW/FFmpeg decoders
        // for codecs a device can't decode in hardware (some HEVC/AV1/VP9).
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        ExoPlayer.Builder(context, renderersFactory)
            // handleAudioFocus=true → auto-pause on phone calls, duck on notifications.
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true
            )
            // Pause when headphones are unplugged / Bluetooth disconnects.
            .setHandleAudioBecomingNoisy(true)
            .build().also { exo ->
                exo.setMediaItem(mediaWithSubtitles(uri, subtitles))
                exo.prepare()
                exo.playWhenReady = true
            }
    }
    // Saved subtitles show from the start; the CC button hides them.
    var subtitlesOn by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(subtitlesOn) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesOn)
            .build()
    }

    var isPlaying by remember { mutableStateOf(true) }
    // Timeline state. uiPosition/bufferedPosition move every frame while the
    // controls are up and are only read in draw/derived scopes (see ScrubBar).
    var uiPosition by remember { mutableLongStateOf(0L) }
    var bufferedPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubTarget by remember { mutableLongStateOf(0L) }
    var resumeAfterScrub by remember { mutableStateOf(false) }
    var showRemaining by rememberSaveable { mutableStateOf(false) }
    // Double-tap seeks stack: each extra double-tap on the same side within a
    // second adds another 10s to the jump (and to the on-screen total).
    var seekStreakDirection by remember { mutableIntStateOf(0) }
    var seekStreakSeconds by remember { mutableIntStateOf(0) }
    var lastSeekTapAt by remember { mutableLongStateOf(0L) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var showControls by remember { mutableStateOf(true) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var shareMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    // "Add to collection" (⋮): the video it was asked for, while a collection is picked or a
    // new one is named. The video goes on playing behind the dialog, so until it's answered
    // the end of the video doesn't move on to the next one (this screen would go with it).
    var collectTarget by remember { mutableStateOf<com.anydrop.app.data.model.MediaItem?>(null) }
    var collectIntoNew by remember { mutableStateOf<com.anydrop.app.data.model.MediaItem?>(null) }
    val collecting = collectTarget != null || collectIntoNew != null
    val holdAdvance by rememberUpdatedState(collecting)
    val collections by viewModel.collections.collectAsState()
    fun added(collection: String) =
        Toast.makeText(context, context.getString(R.string.added_to_collection, collection), Toast.LENGTH_SHORT).show()
    collectTarget?.let { item ->
        AddToCollectionDialog(
            collections = collections,
            counts = emptyMap(),
            onPick = { collection ->
                collectTarget = null
                viewModel.addToCollection(collection, item)
                added(collection.name)
            },
            onNew = { collectTarget = null; collectIntoNew = item },
            onDismiss = { collectTarget = null }
        )
    }
    collectIntoNew?.let { item ->
        CollectionNameDialog(
            title = stringResource(R.string.new_collection_title),
            initial = "",
            confirmLabel = stringResource(R.string.btn_create),
            onConfirm = { name ->
                collectIntoNew = null
                added(viewModel.createCollection(name, item).name)
            },
            onDismiss = { collectIntoNew = null }
        )
    }
    var showSeekFeedback by remember { mutableStateOf<String?>(null) }
    // Which side the feedback shows on: -1 left (rewind), 1 right (forward), 0 centre.
    var seekFeedbackSide by remember { mutableIntStateOf(0) }
    // How long the feedback stays: a seek is read at a glance, a sentence needs longer.
    var feedbackHoldMs by remember { mutableLongStateOf(700L) }
    // Movie mode's swipe-to-seek: where the swipe started (null when not swiping).
    var swipeSeekFrom by remember { mutableStateOf<Long?>(null) }
    var volume by remember { mutableFloatStateOf(context.getSystemVolume()) }
    var brightness by remember { mutableFloatStateOf(context.getScreenBrightness()) }
    var showVolumeFeedback by remember { mutableStateOf(false) }
    var showBrightnessFeedback by remember { mutableStateOf(false) }
    // Aspect-ratio / resize mode: cycles Fit -> Fill -> Zoom -> Fit.
    var resizeModeIndex by remember { mutableIntStateOf(0) }
    // Repeat-one: loops the current video instead of auto-advancing. Off by
    // default and reset automatically whenever a different item opens.
    var repeatOne by remember { mutableStateOf(false) }

    LaunchedEffect(repeatOne) {
        player.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    val speeds = listOf(0.5f, 1f, 1.25f, 1.5f, 2f, 3f, 4f)
    val resizeModes = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to stringResource(R.string.resize_fit),
        AspectRatioFrameLayout.RESIZE_MODE_FILL to stringResource(R.string.resize_fill),
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to stringResource(R.string.resize_zoom)
    )

    val hideHandler = remember { Handler(Looper.getMainLooper()) }
    val hideRunnable = remember {
        // An open menu lives inside the controls; hiding them would close it under the finger.
        Runnable { if (!showSpeedMenu && !shareMenuOpen && !moreMenuOpen) showControls = false }
    }
    fun resetHideTimer() {
        hideHandler.removeCallbacks(hideRunnable)
        showControls = true
        hideHandler.postDelayed(hideRunnable, 3000)
    }

    /** A tap on the video shows the controls, or hides them when they're up. */
    fun toggleControls() {
        if (showControls) {
            hideHandler.removeCallbacks(hideRunnable)
            showControls = false
        } else {
            resetHideTimer()
        }
    }

    fun showFeedback(text: String, holdMs: Long = 700L) {
        seekFeedbackSide = 0
        feedbackHoldMs = holdMs
        showSeekFeedback = text
    }

    fun seekBy(direction: Int) {
        val now = SystemClock.uptimeMillis()
        seekStreakSeconds =
            if (direction == seekStreakDirection && now - lastSeekTapAt < 1_000L) seekStreakSeconds + 10 else 10
        seekStreakDirection = direction
        lastSeekTapAt = now
        val target = player.currentPosition + direction * 10_000L
        val end = player.duration
        player.seekTo(if (end > 0L) target.coerceIn(0L, end) else target.coerceAtLeast(0L))
        seekFeedbackSide = direction
        feedbackHoldMs = 700L
        showSeekFeedback = context.getString(
            if (direction < 0) R.string.seek_back_feedback else R.string.seek_forward_feedback,
            seekStreakSeconds
        )
        resetHideTimer()
    }

    // Scrubbing pauses playback and previews frames with fast key-frame seeks;
    // lifting the finger does one exact seek and resumes if it was playing.
    fun beginScrub() {
        scrubTarget = player.currentPosition
        resumeAfterScrub = player.playWhenReady
        scrubbing = true
        player.pause()
        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        hideHandler.removeCallbacks(hideRunnable)
        showControls = true
    }

    fun endScrub(targetMs: Long) {
        player.setSeekParameters(SeekParameters.DEFAULT)
        player.seekTo(targetMs)
        uiPosition = targetMs
        scrubbing = false
        if (resumeAfterScrub) player.play()
        viewModel.onSeek(targetMs)
        resetHideTimer()
    }

    LaunchedEffect(scrubbing) {
        if (!scrubbing) return@LaunchedEffect
        var shown = -1L
        while (scrubbing) {
            val target = scrubTarget
            if (target != shown) {
                player.seekTo(target)
                shown = target
            }
            delay(50)
        }
    }

    LaunchedEffect(player) {
        while (true) {
            duration = player.duration.coerceAtLeast(0L)
            // Watch-progress heartbeat: 5s save tick + completion detection
            // (completion is suppressed while repeat-one is looping).
            viewModel.onPlaybackTick(player.isPlaying, player.currentPosition, duration, repeatOne)
            delay(500)
        }
    }

    // The video ended while a collection was being picked: move on now that it's answered.
    LaunchedEffect(collecting) {
        if (!collecting && player.playbackState == Player.STATE_ENDED && autoAdvance) currentOnNext()
    }

    // Listen for buffering, playback errors, and end-of-video so we can show a
    // spinner / error message and auto-advance to the next item. Also drives
    // watch-progress: restore on first READY, save immediately on seek, and
    // mark completed on STATE_ENDED.
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                when (state) {
                    Player.STATE_READY -> {
                        val seekTo = viewModel.onPlayerReady(player.duration)
                        if (seekTo > 0L) player.seekTo(seekTo)
                    }
                    Player.STATE_ENDED -> {
                        viewModel.complete()
                        if (autoAdvance && !holdAdvance) currentOnNext()
                    }
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                // Scrub previews are not saved; endScrub saves the final spot.
                if (reason == Player.DISCONTINUITY_REASON_SEEK && !scrubbing &&
                    newPosition.positionMs != C.TIME_UNSET
                ) {
                    viewModel.onSeek(newPosition.positionMs)
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                playbackError = error.localizedMessage ?: context.getString(R.string.player_error_generic)
                isBuffering = false
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(showSeekFeedback) {
        if (showSeekFeedback != null) {
            delay(feedbackHoldMs)
            showSeekFeedback = null
        }
    }

    LaunchedEffect(showVolumeFeedback) {
        if (showVolumeFeedback) { delay(1200); showVolumeFeedback = false }
    }
    LaunchedEffect(showBrightnessFeedback) {
        if (showBrightnessFeedback) { delay(1200); showBrightnessFeedback = false }
    }

    LaunchedEffect(playbackSpeed) {
        player.setPlaybackSpeed(playbackSpeed)
    }

    var isInPipMode by remember { mutableStateOf(activity.isInPictureInPictureModeCompat()) }

    // Keep the PiP action buttons in sync with play state / navigation availability.
    fun refreshPipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            updatePipParams(activity, player.pipAspectRatio(), isPlaying, canPrevious, canNext)
        }
    }
    LaunchedEffect(isPlaying, canNext, canPrevious, isInPipMode) {
        if (isInPipMode) refreshPipParams()
    }

    // Receive PiP control-button broadcasts (play/pause/next/previous).
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != PipActions.ACTION_CONTROL) return
                when (intent.getIntExtra(PipActions.EXTRA_CONTROL_TYPE, 0)) {
                    PipActions.CONTROL_PLAY -> player.play()
                    PipActions.CONTROL_PAUSE -> player.pause()
                    PipActions.CONTROL_NEXT -> onNext()
                    PipActions.CONTROL_PREVIOUS -> onPrevious()
                }
            }
        }
        val filter = IntentFilter(PipActions.ACTION_CONTROL)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.registerReceiver(receiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            activity.registerReceiver(receiver, filter)
        }
        onDispose { runCatching { activity.unregisterReceiver(receiver) } }
    }

    // Frame clock for the timeline while it is on screen, so the bar glides instead
    // of stepping twice a second. Nothing recomposes: only ScrubBar's draw phase and
    // the time labels' derived text read these values.
    LaunchedEffect(player, showControls, isInPipMode) {
        if (!showControls || isInPipMode) return@LaunchedEffect
        while (true) {
            withFrameMillis { }
            uiPosition = player.currentPosition
            bufferedPosition = player.bufferedPosition
        }
    }

    // Track PiP mode so we hide the in-app overlay controls while in PiP.
    LaunchedEffect(Unit) {
        while (true) {
            val inPip = activity.isInPictureInPictureModeCompat()
            if (inPip != isInPipMode) {
                isInPipMode = inPip
                if (inPip) showControls = false
            }
            delay(400)
        }
    }

    // Auto-enter PiP ONLY when the user genuinely leaves the app (Home/recents),
    // via MainActivity.onUserLeaveHint — never on Back or in-app navigation (skip).
    DisposableEffect(canNext, canPrevious) {
        PipLeaveHandler.onUserLeave = {
            if (player.isPlaying && !activity.isInPictureInPictureModeCompat() &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ) {
                enterPip(activity, player.pipAspectRatio(), isPlaying = true, hasPrevious = canPrevious, hasNext = canNext)
            }
        }
        onDispose { PipLeaveHandler.onUserLeave = null }
    }

    // Pause when backgrounded (unless in PiP) and release on exit. ON_PAUSE is
    // the guaranteed exit hook (fires before ON_STOP, and even on a low-memory
    // kill defers nothing once the lifecycle dispatches) — save progress here.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        resetHideTimer()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onSeek(player.currentPosition)
                Lifecycle.Event.ON_STOP -> {
                    if (!activity.isInPictureInPictureModeCompat()) player.pause()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            hideHandler.removeCallbacks(hideRunnable)
            player.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    keepScreenOn = true
                    resizeMode = resizeModes[resizeModeIndex].first
                    // Subtitles at a readable size in both orientations (a share of the video's
                    // height is tiny when the phone is upright), styled by the phone's caption settings.
                    subtitleView?.apply {
                        setUserDefaultStyle()
                        setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    }
                }
            },
            update = { view ->
                // Reapply resize mode whenever the aspect-ratio toggle changes.
                view.resizeMode = resizeModes[resizeModeIndex].first
            },
            modifier = Modifier.fillMaxSize()
        )

        // Gesture halves kept LTR in every locale: double-tap left = back 10s,
        // right = forward 10s (coherent with the LTR seek bar), and the vertical
        // drags stay brightness-left / volume-right. In movie mode a sideways swipe
        // seeks (right = forward), a full screen width being SWIPE_SEEK_SCREEN_MS.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(movieMode) {
                        if (!movieMode) return@pointerInput
                        var dragPx = 0f
                        fun finish() {
                            swipeSeekFrom = null
                            endScrub(scrubTarget)
                        }
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragPx = 0f
                                beginScrub()
                                swipeSeekFrom = scrubTarget
                            },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                dragPx += amount
                                val from = swipeSeekFrom ?: return@detectHorizontalDragGestures
                                val target = from + (dragPx / size.width * SWIPE_SEEK_SCREEN_MS).toLong()
                                val end = player.duration
                                scrubTarget = if (end > 0L) target.coerceIn(0L, end) else target.coerceAtLeast(0L)
                            },
                            onDragEnd = { finish() },
                            onDragCancel = { finish() }
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { seekBy(-1) },
                                onTap = { toggleControls() }
                            )
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { _, dragAmount ->
                                val delta = -dragAmount / 800f
                                brightness = (brightness + delta).coerceIn(0.01f, 1f)
                                context.setScreenBrightness(activity, brightness)
                                showBrightnessFeedback = true
                            }
                        }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { seekBy(1) },
                                onTap = { toggleControls() }
                            )
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { _, dragAmount ->
                                val delta = -dragAmount / 800f
                                volume = (volume + delta).coerceIn(0f, 1f)
                                context.setSystemVolume(volume)
                                showVolumeFeedback = true
                            }
                        }
                )
            }
        }

        // Buffering spinner — shown while ExoPlayer is loading and there's no error.
        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                color = VideoAccent,
                modifier = Modifier.align(Alignment.Center).size(48.dp)
            )
        }

        // Playback error overlay.
        playbackError?.let { err ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("⚠", fontSize = 28.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.player_playback_failed),
                        color = OnVideo,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        err,
                        color = OnVideo.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(onClick = {
                        playbackError = null
                        isBuffering = true
                        player.prepare()
                        player.play()
                    }) {
                        Text(stringResource(R.string.btn_retry), color = VideoAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showSeekFeedback != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(300)),
            // Seek jumps show on the side that was double-tapped (the gesture halves
            // are LTR in every locale, hence the absolute alignment).
            modifier = Modifier
                .align(
                    when (seekFeedbackSide) {
                        -1 -> AbsoluteAlignment.CenterLeft
                        1 -> AbsoluteAlignment.CenterRight
                        else -> Alignment.Center
                    }
                )
                .padding(horizontal = 28.dp)
                // Feedback sits above the play/previous/next buttons, not on them.
                .offset(y = (-104).dp)
        ) {
            // A sentence (e.g. movie mode's hint) gets smaller type than a seek jump.
            val sentence = feedbackHoldMs > 700L
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    showSeekFeedback ?: "",
                    color = Color.White,
                    fontSize = if (sentence) 15.sp else 22.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    // LTR so the arrows keep pointing the way the video moves; an RTL
                    // paragraph would mirror » into «. A sentence reads in its own direction.
                    style = TextStyle(textDirection = if (sentence) TextDirection.Content else TextDirection.Ltr)
                )
            }
        }

        // Movie mode's swipe-to-seek: how far the swipe moves and where it lands.
        swipeSeekFrom?.let { from ->
            val delta = scrubTarget - from
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    (if (delta < 0) "−" else "+") + kotlin.math.abs(delta).toTimeString() +
                        "  ·  " + scrubTarget.toTimeString(),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(textDirection = TextDirection.Ltr)
                )
            }
        }

        // Volume/brightness indicators anchored to the LTR gesture halves above.
        // align(CenterStart/CenterEnd) resolves against the PARENT's layout
        // direction, so the LTR override must wrap a full-size Box (the parent),
        // not just the indicators themselves.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = showVolumeFeedback,
                    enter = fadeIn(tween(100)),
                    exit = fadeOut(tween(300)),
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 24.dp)
                ) {
                    VolumeOrBrightnessIndicator(
                        value = volume,
                        label = stringResource(R.string.player_volume),
                        icon = "\uD83D\uDD0A"
                    )
                }

                AnimatedVisibility(
                    visible = showBrightnessFeedback,
                    enter = fadeIn(tween(100)),
                    exit = fadeOut(tween(300)),
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp)
                ) {
                    VolumeOrBrightnessIndicator(
                        value = brightness,
                        label = stringResource(R.string.player_brightness),
                        icon = "\u2600\uFE0F"
                    )
                }
            }
        }

        val chromeAlpha by animateFloatAsState(
            targetValue = if (scrubbing) 0f else 1f,
            animationSpec = tween(160),
            label = "chromeAlpha"
        )

        AnimatedVisibility(
            visible = showControls && !isInPipMode,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(400)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        // A light dim in the middle keeps the bare play/skip icons readable
                        // on bright frames.
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.5f),
                                Color.Black.copy(alpha = 0.2f),
                                Color.Black.copy(alpha = 0.2f),
                                Color.Black.copy(alpha = 0.8f)
                            )
                        )
                    )
            ) {
                // The top bar always has room for the heart, share and delete. The other buttons
                // show while they fit (a long name only gets shortened); on a narrow screen, or
                // next to a file name, the last of them move under ⋮ instead of being squeezed out.
                val more = buildList {
                    // Like the heart: only for what's in the library (not a file another app opened).
                    if (favorite != null && shareItem != null) {
                        add(
                            ChromeAction(Icons.Filled.CreateNewFolder, stringResource(R.string.add_to_collection)) {
                                collectTarget = shareItem
                            }
                        )
                    }
                    add(
                        ChromeAction(Icons.Default.AspectRatio, stringResource(R.string.player_aspect_ratio)) {
                            resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size
                            showFeedback(resizeModes[resizeModeIndex].second)
                        }
                    )
                    add(ChromeAction(Icons.Default.ScreenRotation, stringResource(R.string.player_rotate)) { toggleOrientation(activity) })
                    onListen?.let { listen ->
                        add(
                            ChromeAction(Icons.Filled.Headphones, stringResource(R.string.player_listen)) {
                                Toast.makeText(context, R.string.video_as_audio_toast, Toast.LENGTH_SHORT).show()
                                listen(player.currentPosition)
                            }
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        add(
                            ChromeAction(Icons.Default.PictureInPicture, stringResource(R.string.player_pip)) {
                                enterPip(activity, player.pipAspectRatio(), isPlaying, canPrevious, canNext)
                            }
                        )
                    }
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .align(Alignment.TopCenter)
                        .graphicsLayer { alpha = chromeAlpha }
                ) {
                    val fixed = listOf(favorite != null, shareItem != null, onDeleteRequest != null).count { it }
                    val slots = ((maxWidth - if (title != null) MIN_TITLE_WIDTH else 0.dp) / CHROME_BUTTON).toInt() - fixed
                    val inline = emptyList<ChromeAction>()
                    val overflow = more
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (title != null) {
                        Text(
                            title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            // File names read in their own direction in the Arabic UI too.
                            style = TextStyle(textDirection = TextDirection.Content),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                    }
                    if (favorite != null) {
                        FavoriteButton(favorite, { onToggleFavorite(); resetHideTimer() }, idleTint = OnVideo)
                    }
                    shareItem?.let { item ->
                        PlayerShareButton(
                            item = item,
                            tint = OnVideo,
                            menuColor = VideoMenu,
                            onMenuOpenChange = { open ->
                                shareMenuOpen = open
                                resetHideTimer()
                            }
                        )
                    }
                    onDeleteRequest?.let { requestDelete ->
                        IconButton(onClick = { requestDelete(); resetHideTimer() }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.menu_delete), tint = LedRed)
                        }
                    }
                    inline.forEach { action ->
                        IconButton(onClick = { action.onClick(); resetHideTimer() }) {
                            Icon(action.icon, contentDescription = action.label, tint = OnVideo)
                        }
                    }
                    if (overflow.isNotEmpty()) {
                        Box {
                            IconButton(onClick = { moreMenuOpen = true; resetHideTimer() }) {
                                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.player_more), tint = OnVideo)
                            }
                            DropdownMenu(
                                expanded = moreMenuOpen,
                                onDismissRequest = { moreMenuOpen = false; resetHideTimer() },
                                modifier = Modifier.background(VideoMenu)
                            ) {
                                overflow.forEach { action ->
                                    DropdownMenuItem(
                                        text = { Text(action.label, color = Color.White) },
                                        leadingIcon = { Icon(action.icon, contentDescription = null, tint = OnVideo) },
                                        onClick = {
                                            moreMenuOpen = false
                                            action.onClick()
                                            resetHideTimer()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .graphicsLayer { alpha = chromeAlpha },
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Movie mode hides previous/next: the viewer stays on this video.
                        if (!movieMode) {
                            IconButton(
                                onClick = {
                                    onPrevious()
                                    resetHideTimer()
                                },
                                enabled = hasPrevious,
                                modifier = Modifier.size(56.dp)
                            ) {
                                ShadowedIcon(
                                    imageVector = Icons.Default.SkipPrevious,
                                    contentDescription = stringResource(R.string.player_previous),
                                    tint = if (hasPrevious) OnVideo else OnVideo.copy(alpha = 0.3f),
                                    size = 40.dp
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (player.isPlaying) player.pause() else player.play()
                                resetHideTimer()
                            },
                            modifier = Modifier.size(80.dp)
                        ) {
                            ShadowedIcon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = stringResource(R.string.player_play_pause),
                                tint = OnVideo,
                                size = 60.dp
                            )
                        }

                        if (!movieMode) {
                            IconButton(
                                onClick = {
                                    onNext()
                                    resetHideTimer()
                                },
                                enabled = hasNext,
                                modifier = Modifier.size(56.dp)
                            ) {
                                ShadowedIcon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = stringResource(R.string.player_next),
                                    tint = if (hasNext) OnVideo else OnVideo.copy(alpha = 0.3f),
                                    size = 40.dp
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Time · seek bar · duration (tap it for time remaining). Kept
                    // LTR in every locale; the speed row below follows the layout.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TimeLabel(
                                text = { (if (scrubbing) scrubTarget else uiPosition).toTimeString() },
                                color = Color.White
                            )
                            ScrubBar(
                                position = { uiPosition },
                                buffered = { bufferedPosition },
                                duration = duration,
                                accent = VideoAccent,
                                onScrubStart = ::beginScrub,
                                onScrub = { scrubTarget = it },
                                onScrubEnd = ::endScrub,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                            )
                            TimeLabel(
                                text = {
                                    if (showRemaining) "\u2212" + (duration - uiPosition).coerceAtLeast(0L).toTimeString()
                                    else duration.toTimeString()
                                },
                                color = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable {
                                        showRemaining = !showRemaining
                                        resetHideTimer()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (subtitles.isNotEmpty()) {
                            IconButton(onClick = { subtitlesOn = !subtitlesOn; resetHideTimer() }) {
                                Icon(
                                    if (subtitlesOn) Icons.Filled.ClosedCaption else Icons.Filled.ClosedCaptionDisabled,
                                    contentDescription = stringResource(R.string.player_subtitles),
                                    tint = if (subtitlesOn) VideoAccent else OnVideo.copy(alpha = 0.4f)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                onToggleMovieMode()
                                showFeedback(
                                    context.getString(if (movieMode) R.string.movie_mode_off else R.string.movie_mode_on),
                                    holdMs = 1800L
                                )
                                resetHideTimer()
                            }
                        ) {
                            Icon(
                                if (movieMode) Icons.Filled.Movie else Icons.Outlined.Movie,
                                contentDescription = stringResource(R.string.player_movie_mode),
                                tint = if (movieMode) VideoAccent else OnVideo.copy(alpha = 0.4f)
                            )
                        }
                        IconButton(
                            onClick = {
                                repeatOne = !repeatOne
                                resetHideTimer()
                            }
                        ) {
                            Icon(
                                Icons.Default.RepeatOne,
                                contentDescription = stringResource(R.string.player_repeat_one),
                                tint = if (repeatOne) VideoAccent else OnVideo.copy(alpha = 0.4f)
                            )
                        }
                        Box {
                            Text(
                                text = if (playbackSpeed == 1f) stringResource(R.string.player_speed_1x) else "${playbackSpeed}\u00D7",
                                color = OnVideo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable { showSpeedMenu = true; resetHideTimer() }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )

                            DropdownMenu(
                                expanded = showSpeedMenu,
                                onDismissRequest = { showSpeedMenu = false; resetHideTimer() },
                                modifier = Modifier.background(VideoMenu)
                            ) {
                                speeds.forEach { speed ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (speed == 1f) stringResource(R.string.player_speed_normal) else "${speed}\u00D7",
                                                color = if (speed == playbackSpeed) VideoAccent else OnVideo.copy(alpha = 0.7f),
                                                fontWeight = if (speed == playbackSpeed) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            playbackSpeed = speed
                                            showSpeedMenu = false
                                            resetHideTimer()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// The video player always sits on black, so it keeps the dark-mode palette in both
// themes (the light palette's dark text and deep amber would vanish on video).
private val OnVideo = Color.White
private val VideoAccent = DarkPalette.accent
private val VideoMenu = DarkPalette.surface

// Video players on screen, per window (a video opened from another app has its own). Moving
// to the next video shows two for a moment (the new one arrives before the old one leaves),
// so the phone's bars come back only with the window's last.
private val fullScreenPlayers = java.util.WeakHashMap<Activity, Int>()

/**
 * A video takes the whole screen: the phone's status bar (time, notifications) and navigation
 * bar are hidden while it's open, and a swipe from the edge shows them for a moment.
 */
@Composable
internal fun FullScreen(activity: Activity) {
    DisposableEffect(activity) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        fullScreenPlayers[activity] = (fullScreenPlayers[activity] ?: 0) + 1
        onDispose {
            val left = (fullScreenPlayers[activity] ?: 1) - 1
            fullScreenPlayers[activity] = left
            if (left == 0) bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/** A top-bar button of the video player, shown as an icon or as a line of the ⋮ menu. */
private class ChromeAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

private val CHROME_BUTTON = 48.dp
/** Room kept for a file's name in the top bar (a few words) before buttons move under ⋮. */
private val MIN_TITLE_WIDTH = 140.dp

/** The video with its saved subtitles attached (the first one shows by default). */
private fun mediaWithSubtitles(uri: Uri, subtitles: Map<String, File>): Media3Item =
    Media3Item.Builder()
        .setUri(uri)
        .setSubtitleConfigurations(
            subtitles.entries.mapIndexed { i, (language, file) ->
                Media3Item.SubtitleConfiguration.Builder(Uri.fromFile(file))
                    .setMimeType(if (file.extension.equals("srt", true)) MimeTypes.APPLICATION_SUBRIP else MimeTypes.TEXT_VTT)
                    .setLanguage(language.removeSuffix("-orig"))
                    .setSelectionFlags(if (i == 0) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }
        )
        .build()

/** Movie mode: how far a swipe across the whole screen seeks. */
private const val SWIPE_SEEK_SCREEN_MS = 90_000f

/**
 * A play/skip icon without a backdrop: a soft dark shadow under it keeps it readable on
 * bright frames (blurred from Android 12; a plain offset shadow before that).
 */
@Composable
private fun ShadowedIcon(imageVector: ImageVector, contentDescription: String?, tint: Color, size: Dp) {
    Box {
        Icon(
            imageVector,
            contentDescription = null,
            tint = Color.Black.copy(alpha = 0.5f * tint.alpha),
            modifier = Modifier
                .size(size)
                .offset(y = 1.dp)
                .blur(3.dp, BlurredEdgeTreatment.Unbounded)
        )
        Icon(imageVector, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size))
    }
}

/** The player's heart: red when the item is a favorite. */
@Composable
private fun FavoriteButton(favorite: Boolean, onToggle: () -> Unit, idleTint: Color) {
    IconButton(onClick = onToggle) {
        Icon(
            if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = stringResource(if (favorite) R.string.favorite_remove else R.string.favorite_add),
            tint = if (favorite) LedRed else idleTint
        )
    }
}

@Composable
private fun SwipeableContent(
    hasNext: Boolean,
    hasPrevious: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    swipeEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    var dragTotal by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 96.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = if (isDragging) dragTotal * 0.35f else 0f
            }
            .pointerInput(swipeEnabled, hasNext, hasPrevious) {
                if (!swipeEnabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragTotal = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragTotal += dragAmount
                    },
                    onDragEnd = {
                        when {
                            dragTotal <= -swipeThresholdPx && hasNext -> onNext()
                            dragTotal >= swipeThresholdPx && hasPrevious -> onPrevious()
                        }
                        dragTotal = 0f
                        isDragging = false
                    },
                    onDragCancel = {
                        dragTotal = 0f
                        isDragging = false
                    }
                )
            }
    ) {
        content()

        // Affordance hint: show which direction is available while the drag moves.
        if (isDragging) {
            val showNext = dragTotal < 0f && hasNext
            val showPrevious = dragTotal > 0f && hasPrevious
            if (showNext || showPrevious) {
                Text(
                    text = when {
                        showNext -> stringResource(R.string.swipe_next)
                        showPrevious -> stringResource(R.string.swipe_prev)
                        else -> ""
                    },
                    color = AccentText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    letterSpacing = tracked(2f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun VolumeOrBrightnessIndicator(value: Float, label: String, icon: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = 12.dp, vertical = 16.dp)
    ) {
        Text(icon, fontSize = 20.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(100.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.2f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(value)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Amber)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "${(value * 100).toInt()}%",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)
    }
}

private fun Context.getSystemVolume(): Float {
    val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    return cur.toFloat() / max.toFloat()
}

private fun Context.setSystemVolume(fraction: Float) {
    val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val target = (fraction.coerceIn(0f, 1f) * max).toInt()
    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
}

private fun Context.getScreenBrightness(): Float {
    return try {
        val brightness = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        brightness / 255f
    } catch (_: Exception) { 0.5f }
}

private fun Context.setScreenBrightness(activity: ComponentActivity, fraction: Float) {
    val clamped = fraction.coerceIn(0.01f, 1f)
    val lp = activity.window.attributes
    lp.screenBrightness = clamped
    activity.window.attributes = lp
}

private fun ComponentActivity.isInPictureInPictureModeCompat(): Boolean {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode
}

/**
 * The PiP window takes the video's own shape (portrait reels get a tall window)
 * instead of letterboxing everything into 16:9. Android only accepts ratios
 * between 1:2.39 and 2.39:1, so extreme videos are clamped just inside that.
 */
private fun Player.pipAspectRatio(): Rational {
    val size = videoSize
    if (size.width <= 0 || size.height <= 0) return Rational(16, 9)
    val ratio = (size.width * size.pixelWidthHeightRatio / size.height).coerceIn(0.42f, 2.38f)
    return Rational((ratio * 1000).roundToInt(), 1000)
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
private fun buildPipParams(
    activity: ComponentActivity,
    aspectRatio: Rational,
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean
): android.app.PictureInPictureParams {
    return android.app.PictureInPictureParams.Builder()
        .setAspectRatio(aspectRatio)
        .setActions(PipActions.buildActions(activity, isPlaying, hasPrevious, hasNext))
        .build()
}

private fun enterPip(
    activity: ComponentActivity,
    aspectRatio: Rational,
    isPlaying: Boolean = true,
    hasPrevious: Boolean = false,
    hasNext: Boolean = false
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        activity.enterPictureInPictureMode(
            buildPipParams(activity, aspectRatio, isPlaying, hasPrevious, hasNext)
        )
    }
}

/** Update the PiP action buttons live (e.g. play<->pause) while already in PiP. */
@androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
private fun updatePipParams(
    activity: ComponentActivity,
    aspectRatio: Rational,
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean
) {
    runCatching {
        activity.setPictureInPictureParams(
            buildPipParams(activity, aspectRatio, isPlaying, hasPrevious, hasNext)
        )
    }
}

private fun toggleOrientation(activity: ComponentActivity) {
    activity.requestedOrientation = if (activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    } else {
        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }
}
