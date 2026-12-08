package com.anydrop.app.ui.audio

import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import com.anydrop.app.ui.theme.TextFaint
import com.anydrop.app.ui.theme.TextMuted

import com.anydrop.app.ui.theme.AccentSoft
import com.anydrop.app.ui.theme.AccentText
import com.anydrop.app.ui.theme.AppFont
import android.Manifest
import android.content.Intent
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import com.anydrop.app.MainActivity
import com.anydrop.app.service.PlaybackService
import com.anydrop.app.util.Constants
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.anydrop.app.R
import com.anydrop.app.data.model.MediaItem
import com.anydrop.app.ui.components.DeleteConfirmDialog
import com.anydrop.app.ui.components.MediaInfoDialog
import com.anydrop.app.ui.components.MediaItemDropdown
import com.anydrop.app.ui.components.MediaRenameHost
import com.anydrop.app.ui.theme.Amber
import com.anydrop.app.ui.theme.Black
import com.anydrop.app.ui.theme.DarkGray
import com.anydrop.app.ui.theme.LedRed
import com.anydrop.app.ui.theme.MediumGray
import com.anydrop.app.ui.theme.White
import kotlinx.coroutines.flow.Flow
import com.anydrop.app.ui.theme.tracked

@Composable
fun AudioScreen(
    viewModel: AudioViewModel = hiltViewModel(),
    onPlayMedia: (MediaItem) -> Unit = {},
    scrollToTopFlow: Flow<String>? = null
) {
    val audioItems by viewModel.audioItems.collectAsState()
    val nowPlaying by PlaybackService.nowPlaying.collectAsState()
    val listState = rememberLazyListState()

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedIds.isNotEmpty()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var infoItem by remember { mutableStateOf<MediaItem?>(null) }
    var renameTarget by remember { mutableStateOf<MediaItem?>(null) }

    fun toggleSelect(item: MediaItem) {
        selectedIds = if (selectedIds.contains(item.id)) selectedIds - item.id else selectedIds + item.id
    }

    val context = LocalContext.current

    // Launcher for the OS delete-permission flow (MediaStore.createDeleteRequest
    // on Android 11+, RecoverableSecurityException sender on Android 10). Only
    // fires when deleting media that belongs to OTHER apps.
    val deleteConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) {
        viewModel.refresh()
    }

    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            count = selectedIds.size,
            onConfirm = {
                val selected = audioItems.filter { selectedIds.contains(it.id) }
                val result = viewModel.deleteItems(selected)
                selectedIds = emptySet()
                showDeleteConfirm = false
                if (result.consentUris.isNotEmpty()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val pending = MediaStore.createDeleteRequest(context.contentResolver, result.consentUris)
                        deleteConsentLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                    } else if (result.consentSender != null) {
                        deleteConsentLauncher.launch(
                            IntentSenderRequest.Builder(result.consentSender).build()
                        )
                    }
                }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
    infoItem?.let { item -> MediaInfoDialog(item = item, onDismiss = { infoItem = null }) }
    MediaRenameHost(target = renameTarget, onDismiss = { renameTarget = null }, rename = viewModel::rename)

    // Request audio-read permission so we can list all device audio, then refresh.
    val permissions = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
        // Android 10 and older: changing the gallery too, so deleting other apps' songs takes
        // one confirmation instead of one per file.
        Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q ->
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) viewModel.refresh()
    }
    LaunchedEffect(Unit) {
        val alreadyGranted = permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (alreadyGranted) viewModel.refresh() else permLauncher.launch(permissions)
    }

    LaunchedEffect(scrollToTopFlow) {
        scrollToTopFlow?.collect { route ->
            if (route == "audio") {
                listState.animateScrollToItem(0)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkGray)
            .padding(16.dp)
    ) {
        if (selectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { selectedIds = emptySet() }) {
                    Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.7f), fontFamily = AppFont, fontSize = 12.sp)
                }
                Text(stringResource(R.string.selected_count, selectedIds.size), color = AccentText, fontFamily = AppFont, fontSize = 13.sp)
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete_desc), tint = LedRed)
                }
            }
        } else {
            Text(
                text = stringResource(R.string.audio_title),
                style = MaterialTheme.typography.headlineMedium,
                color = White,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.tracks_count, audioItems.size),
            color = TextFaint,
            fontSize = 13.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (audioItems.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.audio_empty),
                    color = White.copy(alpha = 0.3f),
                    fontFamily = AppFont,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                state = listState
            ) {
                items(audioItems, key = { it.id }) { item ->
                    AudioRow(
                        item = item,
                        playing = nowPlaying?.takeIf { it.mediaId == item.id }?.playing,
                        selected = selectedIds.contains(item.id),
                        selectionMode = selectionMode,
                        onClick = { if (selectionMode) toggleSelect(item) else onPlayMedia(item) },
                        onLongClick = { toggleSelect(item) },
                        onTogglePlay = { PlaybackService.togglePlay(context) },
                        onDeleteMenu = { selectedIds = setOf(item.id); showDeleteConfirm = true },
                        onRename = { renameTarget = item },
                        onInfo = { infoItem = item }
                    )
                }
            }
        }

        nowPlaying?.let { now ->
            Spacer(modifier = Modifier.height(8.dp))
            NowPlayingBar(
                title = audioItems.firstOrNull { it.id == now.mediaId }?.title ?: now.title,
                playing = now.playing,
                onToggle = { PlaybackService.togglePlay(context) },
                // The way the music notification opens it: a video playing as sound comes back as sound.
                onOpen = {
                    context.startActivity(
                        Intent(context, MainActivity::class.java).putExtra(Constants.EXTRA_OPEN_NOW_PLAYING, true)
                    )
                }
            )
        }
    }
}

/** The song the player holds, under the list: a tap opens the player, the button pauses or plays. */
@Composable
private fun NowPlayingBar(title: String, playing: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AccentSoft)
            .border(1.dp, Amber, RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            if (playing) Icons.Default.GraphicEq else Icons.Default.MusicNote,
            contentDescription = null,
            tint = AccentText,
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (playing) R.string.audio_now_playing else R.string.audio_paused),
                color = AccentText,
                fontSize = 11.sp
            )
            Text(title, color = White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onToggle, modifier = Modifier.size(40.dp)) {
            Icon(
                if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = stringResource(if (playing) R.string.pip_pause else R.string.play_desc),
                tint = AccentText
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun AudioRow(
    item: MediaItem,
    /** Null: not the player's song. True: it plays. False: it's the paused one. */
    playing: Boolean?,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePlay: () -> Unit,
    onDeleteMenu: () -> Unit,
    onRename: () -> Unit,
    onInfo: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val current = playing != null
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selected || current) Modifier.border(if (selected) 1.5.dp else 1.dp, Amber, RoundedCornerShape(20.dp))
                else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Black)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MediumGray),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (playing == true) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = AccentText,
                    modifier = Modifier.size(22.dp)
                )
            }

            Text(
                text = item.title,
                color = if (current) AccentText else White,
                fontSize = 15.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (selectionMode) {
                Icon(
                    if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (selected) Amber else TextFaint,
                    modifier = Modifier.size(32.dp).padding(4.dp)
                )
            } else {
                // The player's song pauses and plays on here; any other one opens the player.
                IconButton(onClick = if (current) onTogglePlay else onClick, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (playing == true) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = stringResource(if (playing == true) R.string.pip_pause else R.string.play_desc),
                        tint = AccentText
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.menu_desc), tint = TextMuted)
                    }
                    MediaItemDropdown(
                        item = item,
                        expanded = menuOpen,
                        onDismiss = { menuOpen = false },
                        onDelete = onDeleteMenu,
                        onInfo = onInfo,
                        onRename = onRename
                    )
                }
            }
        }
    }
}
