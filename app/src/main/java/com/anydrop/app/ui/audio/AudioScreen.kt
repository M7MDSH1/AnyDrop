package com.anydrop.app.ui.audio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.anydrop.app.MainActivity
import com.anydrop.app.R
import com.anydrop.app.data.model.MediaItem
import com.anydrop.app.data.repository.MediaCollection
import com.anydrop.app.service.PlaybackService
import com.anydrop.app.ui.components.DeleteConfirmDialog
import com.anydrop.app.ui.components.MediaInfoDialog
import com.anydrop.app.ui.components.MediaItemDropdown
import com.anydrop.app.ui.components.MediaRenameHost
import com.anydrop.app.ui.library.AddToCollectionDialog
import com.anydrop.app.ui.library.CollectionNameDialog
import com.anydrop.app.ui.library.DeleteCollectionDialog
import com.anydrop.app.ui.library.FilterTab
import com.anydrop.app.ui.library.LibrarySearchField
import com.anydrop.app.ui.library.SortButton
import com.anydrop.app.ui.theme.AccentSoft
import com.anydrop.app.ui.theme.AccentText
import com.anydrop.app.ui.theme.Amber
import com.anydrop.app.ui.theme.AppFont
import com.anydrop.app.ui.theme.Black
import com.anydrop.app.ui.theme.DarkGray
import com.anydrop.app.ui.theme.LedRed
import com.anydrop.app.ui.theme.MediumGray
import com.anydrop.app.ui.theme.OnAccent
import com.anydrop.app.ui.theme.TextFaint
import com.anydrop.app.ui.theme.TextMuted
import com.anydrop.app.ui.theme.White
import com.anydrop.app.util.Constants
import kotlinx.coroutines.flow.Flow

/** A playlist being named: a new one (holding [Create.songs], if any) or a rename. */
private sealed interface PlaylistNaming {
    data class Create(val songs: List<MediaItem>) : PlaylistNaming
    data class Rename(val playlist: MediaCollection) : PlaylistNaming
}

private val AudioView.label: Int
    get() = when (this) {
        AudioView.SONGS -> R.string.audio_view_songs
        AudioView.ARTISTS -> R.string.audio_view_artists
        AudioView.ALBUMS -> R.string.audio_view_albums
        AudioView.PLAYLISTS -> R.string.audio_view_playlists
    }

private val AudioSort.label: Int
    get() = when (this) {
        AudioSort.DATE -> R.string.sort_date
        AudioSort.NAME -> R.string.sort_name
        AudioSort.ARTIST -> R.string.sort_artist
        AudioSort.LENGTH -> R.string.sort_length
    }

@Composable
fun AudioScreen(
    viewModel: AudioViewModel = hiltViewModel(),
    onPlayMedia: (MediaItem) -> Unit = {},
    scrollToTopFlow: Flow<String>? = null
) {
    val audioItems by viewModel.audioItems.collectAsState()
    val shelf by viewModel.shelf.collectAsState()
    val query by viewModel.query.collectAsState()
    val sort by viewModel.sort.collectAsState()
    val view by viewModel.view.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val playlistCounts by viewModel.playlistCounts.collectAsState()
    val nowPlaying by PlaybackService.nowPlaying.collectAsState()
    val opened = shelf.opened

    // A scroll position for each view, and one for the open artist, album or playlist.
    val songsList = rememberLazyListState()
    val artistsList = rememberLazyListState()
    val albumsList = rememberLazyListState()
    val playlistsList = rememberLazyListState()
    val openList = key(opened?.key) { rememberLazyListState() }
    val listState = when {
        opened != null -> openList
        view == AudioView.ARTISTS -> artistsList
        view == AudioView.ALBUMS -> albumsList
        view == AudioView.PLAYLISTS -> playlistsList
        else -> songsList
    }

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedIds.isNotEmpty()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var infoItem by remember { mutableStateOf<MediaItem?>(null) }
    var renameTarget by remember { mutableStateOf<MediaItem?>(null) }
    var addTargets by remember { mutableStateOf<List<MediaItem>?>(null) }
    var naming by remember { mutableStateOf<PlaylistNaming?>(null) }
    var deleteTarget by remember { mutableStateOf<MediaCollection?>(null) }

    // A selection belongs to the list it was made in.
    LaunchedEffect(view, opened?.key) { selectedIds = emptySet() }

    fun toggleSelect(item: MediaItem) {
        selectedIds = if (selectedIds.contains(item.id)) selectedIds - item.id else selectedIds + item.id
    }

    /** [song] plays, then the rest of [from]: the list it was picked in. */
    fun play(song: MediaItem, from: List<MediaItem>) {
        viewModel.playFrom(from)
        onPlayMedia(song)
    }

    val context = LocalContext.current
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    BackHandler(enabled = opened != null) { viewModel.close() }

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

    addTargets?.let { songs ->
        AddToCollectionDialog(
            collections = playlists,
            counts = playlistCounts,
            onPick = { playlist ->
                viewModel.addToPlaylist(playlist.id, songs)
                addTargets = null
                selectedIds = emptySet()
                toast(context.getString(R.string.added_to_collection, playlist.name))
            },
            onNew = {
                addTargets = null
                naming = PlaylistNaming.Create(songs)
            },
            onDismiss = { addTargets = null },
            title = stringResource(R.string.add_to_playlist),
            newLabel = stringResource(R.string.new_playlist),
            icon = Icons.AutoMirrored.Filled.QueueMusic
        )
    }
    when (val n = naming) {
        is PlaylistNaming.Create -> CollectionNameDialog(
            title = stringResource(R.string.new_playlist),
            initial = "",
            confirmLabel = stringResource(R.string.btn_create),
            onConfirm = { name ->
                val playlist = viewModel.createPlaylist(name, n.songs)
                naming = null
                selectedIds = emptySet()
                if (n.songs.isNotEmpty()) toast(context.getString(R.string.added_to_collection, playlist.name))
            },
            onDismiss = { naming = null },
            hint = stringResource(R.string.playlist_name_hint)
        )
        is PlaylistNaming.Rename -> CollectionNameDialog(
            title = stringResource(R.string.collection_rename),
            initial = n.playlist.name,
            confirmLabel = stringResource(R.string.btn_save),
            onConfirm = { name ->
                viewModel.renamePlaylist(n.playlist.id, name)
                naming = null
            },
            onDismiss = { naming = null },
            hint = stringResource(R.string.playlist_name_hint)
        )
        null -> Unit
    }
    deleteTarget?.let { playlist ->
        DeleteCollectionDialog(
            name = playlist.name,
            onConfirm = {
                viewModel.deletePlaylist(playlist.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
            title = stringResource(R.string.playlist_delete),
            message = stringResource(R.string.playlist_delete_message, playlist.name),
            confirmLabel = stringResource(R.string.playlist_delete)
        )
    }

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

    val visibleList by rememberUpdatedState(listState)
    LaunchedEffect(scrollToTopFlow) {
        scrollToTopFlow?.collect { route ->
            if (route == "audio") {
                visibleList.animateScrollToItem(0)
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { selectedIds = emptySet() }) {
                    Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.7f), fontFamily = AppFont, fontSize = 12.sp)
                }
                Text(
                    stringResource(R.string.selected_count, selectedIds.size),
                    color = AccentText,
                    fontFamily = AppFont,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { addTargets = audioItems.filter { it.id in selectedIds } }) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = stringResource(R.string.add_to_playlist), tint = AccentText)
                }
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

        Spacer(modifier = Modifier.height(12.dp))
        LibrarySearchField(query = query, onQueryChange = viewModel::setQuery, hint = stringResource(R.string.audio_search_hint))
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            AudioView.entries.forEach { v ->
                FilterTab(label = stringResource(v.label), active = v == view) { viewModel.setView(v) }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        val unknownName = stringResource(if (view == AudioView.ALBUMS) R.string.unknown_album else R.string.unknown_artist)
        if (opened != null) {
            GroupHeader(
                name = opened.name.ifBlank { unknownName },
                count = opened.songs.size,
                onBack = viewModel::close,
                onPlayAll = opened.songs.firstOrNull()?.let { first -> { play(first, opened.songs) } }
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when (view) {
                        AudioView.SONGS -> pluralStringResource(R.plurals.tracks_count, shelf.songs.size, shelf.songs.size)
                        AudioView.ARTISTS -> pluralStringResource(R.plurals.artists_count, shelf.groups.size, shelf.groups.size)
                        AudioView.ALBUMS -> pluralStringResource(R.plurals.albums_count, shelf.groups.size, shelf.groups.size)
                        AudioView.PLAYLISTS -> pluralStringResource(R.plurals.playlists_count, shelf.groups.size, shelf.groups.size)
                    },
                    color = TextFaint,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                if (view == AudioView.SONGS) {
                    AudioSort.entries.forEach { s ->
                        SortButton(label = stringResource(s.label), active = s == sort) { viewModel.setSort(s) }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        // Songs on screen (the open group's, or the Songs view's); null when the view lists groups.
        val songRows: List<MediaItem>? = when {
            opened != null -> opened.songs
            view == AudioView.SONGS -> shelf.songs
            else -> null
        }
        val noMatch = stringResource(R.string.audio_no_match, query.trim())
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when {
                audioItems.isEmpty() -> EmptyText(stringResource(R.string.audio_empty))
                songRows != null && songRows.isEmpty() -> EmptyText(
                    when {
                        query.isNotBlank() -> noMatch
                        view == AudioView.PLAYLISTS -> stringResource(R.string.playlist_empty)
                        else -> ""
                    }
                )
                songRows != null -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    state = listState
                ) {
                    items(songRows, key = { it.id }) { item ->
                        AudioRow(
                            item = item,
                            playing = nowPlaying?.takeIf { it.mediaId == item.id }?.playing,
                            selected = selectedIds.contains(item.id),
                            selectionMode = selectionMode,
                            onClick = { if (selectionMode) toggleSelect(item) else play(item, songRows) },
                            onLongClick = { toggleSelect(item) },
                            onTogglePlay = { PlaybackService.togglePlay(context) },
                            onDeleteMenu = { selectedIds = setOf(item.id); showDeleteConfirm = true },
                            onRename = { renameTarget = item },
                            onInfo = { infoItem = item },
                            onAddToPlaylist = { addTargets = listOf(item) },
                            onRemoveFromPlaylist = if (opened != null && view == AudioView.PLAYLISTS) {
                                { viewModel.removeFromPlaylist(opened.key, listOf(item)) }
                            } else null
                        )
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    state = listState
                ) {
                    if (view == AudioView.PLAYLISTS) {
                        item(key = "+new") {
                            GroupRow(
                                icon = Icons.Default.Add,
                                name = stringResource(R.string.new_playlist),
                                subtitle = null,
                                accent = true,
                                onClick = { naming = PlaylistNaming.Create(emptyList()) }
                            )
                        }
                    }
                    items(shelf.groups, key = { "g:" + it.key }) { group ->
                        val playlist = if (view == AudioView.PLAYLISTS) playlists.firstOrNull { it.id == group.key } else null
                        GroupRow(
                            icon = when (view) {
                                AudioView.ARTISTS -> Icons.Default.Person
                                AudioView.ALBUMS -> Icons.Default.Album
                                else -> Icons.AutoMirrored.Filled.QueueMusic
                            },
                            name = group.name.ifBlank { unknownName },
                            subtitle = pluralStringResource(R.plurals.tracks_count, group.songs.size, group.songs.size),
                            onClick = { viewModel.open(group) },
                            onRename = playlist?.let { p -> { naming = PlaylistNaming.Rename(p) } },
                            onDelete = playlist?.let { p -> { deleteTarget = p } }
                        )
                    }
                    if (shelf.groups.isEmpty()) {
                        item(key = "+empty") {
                            EmptyText(
                                if (query.isNotBlank()) noMatch else stringResource(R.string.playlists_empty),
                                Modifier.padding(top = 24.dp)
                            )
                        }
                    }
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

@Composable
private fun EmptyText(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = White.copy(alpha = 0.3f),
            fontFamily = AppFont,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
        )
    }
}

/** The open artist, album or playlist: back, its name and song count, and "Play all". */
@Composable
private fun GroupHeader(name: String, count: Int, onBack: () -> Unit, onPlayAll: (() -> Unit)?) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_desc), tint = White)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                name,
                color = White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.Content)
            )
            Text(pluralStringResource(R.plurals.tracks_count, count, count), color = TextFaint, fontSize = 12.sp)
        }
        if (onPlayAll != null) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Amber)
                    .clickable(onClick = onPlayAll)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = OnAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.play_all), color = OnAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** An artist, album or playlist in its view; a playlist also has rename and delete. */
@Composable
private fun GroupRow(
    icon: ImageVector,
    name: String,
    subtitle: String?,
    onClick: () -> Unit,
    accent: Boolean = false,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Black)
            .clickable(onClick = onClick)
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
            Icon(icon, contentDescription = null, tint = AccentText, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                name,
                color = if (accent) Amber else White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.Content)
            )
            if (subtitle != null) Text(subtitle, color = TextFaint, fontSize = 12.sp, maxLines = 1)
        }
        if (onRename != null || onDelete != null) {
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.menu_desc), tint = TextMuted)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    onRename?.let { rename ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.collection_rename), fontFamily = AppFont) },
                            leadingIcon = { Icon(Icons.Default.Edit, null, tint = AccentText) },
                            onClick = { menuOpen = false; rename() }
                        )
                    }
                    onDelete?.let { delete ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.playlist_delete), fontFamily = AppFont, color = LedRed) },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = LedRed) },
                            onClick = { menuOpen = false; delete() }
                        )
                    }
                }
            }
        } else if (!accent) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextMuted)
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
    onInfo: () -> Unit,
    onAddToPlaylist: () -> Unit,
    /** Null outside a playlist. */
    onRemoveFromPlaylist: (() -> Unit)?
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

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = if (current) AccentText else White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(textDirection = TextDirection.Content)
                )
                val details = remember(item.creator, item.durationMs) {
                    listOfNotNull(
                        item.creator.takeIf { it.isNotBlank() },
                        item.durationMs.takeIf { it > 0 }?.let { DateUtils.formatElapsedTime(it / 1000) }
                    ).joinToString(" · ")
                }
                if (details.isNotEmpty()) {
                    Text(
                        details,
                        color = TextFaint,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(textDirection = TextDirection.Content)
                    )
                }
            }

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
                        onRename = onRename,
                        onAddToPlaylist = onAddToPlaylist,
                        onRemoveFromPlaylist = onRemoveFromPlaylist
                    )
                }
            }
        }
    }
}
