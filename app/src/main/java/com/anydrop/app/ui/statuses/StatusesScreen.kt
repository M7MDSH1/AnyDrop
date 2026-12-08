package com.anydrop.app.ui.statuses

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil.compose.AsyncImage
import com.anydrop.app.R
import com.anydrop.app.VideoViewerActivity
import com.anydrop.app.data.repository.WhatsAppStatus
import com.anydrop.app.ui.components.PillButton
import com.anydrop.app.ui.theme.AccentText
import com.anydrop.app.ui.theme.Amber
import com.anydrop.app.ui.theme.Black
import com.anydrop.app.ui.theme.DarkGray
import com.anydrop.app.ui.theme.OnAccent
import com.anydrop.app.ui.theme.TextMuted
import com.anydrop.app.ui.theme.White
import com.anydrop.app.util.Constants

@Composable
fun StatusesScreen(onBack: () -> Unit, viewModel: StatusesViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree(), viewModel::onPicked)
    // A phone without Android's folder picker has nothing to open.
    val pickFolder: () -> Unit = { runCatching { picker.launch(viewModel.pickerStart) } }

    // Read again each time the screen comes back: from WhatsApp, new statuses may be there.
    LifecycleResumeEffect(Unit) {
        viewModel.reload()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(DarkGray)
            .statusBarsPadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_desc), tint = White)
            }
            Text(
                stringResource(R.string.statuses_title),
                style = MaterialTheme.typography.titleLarge,
                color = White,
                modifier = Modifier.weight(1f)
            )
            if (state is StatusesViewModel.State.Ready) {
                IconButton(onClick = pickFolder) {
                    Icon(Icons.Outlined.FolderOpen, stringResource(R.string.statuses_change), tint = TextMuted)
                }
            }
        }

        when (val shown = state) {
            StatusesViewModel.State.Loading -> Unit
            StatusesViewModel.State.NoFolder -> CenterMessage(R.string.statuses_intro) {
                Spacer(Modifier.height(24.dp))
                PillButton(stringResource(R.string.statuses_pick), onClick = pickFolder, icon = Icons.Outlined.FolderOpen)
            }
            is StatusesViewModel.State.Ready ->
                if (shown.statuses.isEmpty()) {
                    CenterMessage(R.string.statuses_empty)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(shown.statuses, key = { it.name }) { status ->
                            StatusTile(status, onOpen = { open(context, status) }, onSave = { viewModel.save(status) })
                        }
                    }
                }
        }
    }
}

@Composable
private fun CenterMessage(text: Int, below: @Composable () -> Unit = {}) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Filled.DonutLarge, null, tint = AccentText, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(text), color = White, fontSize = 15.sp, textAlign = TextAlign.Center)
        below()
    }
}

/** A status's picture (a video's first frame); a tap opens it, the round button saves it. */
@Composable
private fun StatusTile(status: WhatsAppStatus, onOpen: () -> Unit, onSave: () -> Unit) {
    Box(
        Modifier
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(12.dp))
            .background(Black)
            .clickable(onClick = onOpen)
    ) {
        AsyncImage(
            model = status.uri,
            contentDescription = stringResource(if (status.isVideo) R.string.status_video else R.string.status_photo),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (status.isVideo) {
            Icon(
                Icons.Filled.PlayArrow,
                null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(6.dp)
            )
        }
        IconButton(
            onClick = onSave,
            enabled = !status.saved,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(if (status.saved) Amber else Color.Black.copy(alpha = 0.6f))
        ) {
            Icon(
                if (status.saved) Icons.Filled.Check else Icons.Filled.Download,
                stringResource(if (status.saved) R.string.status_saved_desc else R.string.status_save),
                tint = if (status.saved) OnAccent else Color.White
            )
        }
    }
}

/** In AnyDrop's own viewer, with no Delete: the file is WhatsApp's. */
private fun open(context: Context, status: WhatsAppStatus) {
    val intent = Intent(context, VideoViewerActivity::class.java)
        .setDataAndType(status.uri, if (status.isVideo) "video/*" else "image/*")
        .putExtra(Constants.EXTRA_KEEP_FILE, true)
    runCatching { context.startActivity(intent) }
}
