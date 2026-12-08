package com.anydrop.app.ui.components

import com.anydrop.app.ui.theme.AccentText
import com.anydrop.app.ui.theme.AppFont
import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import com.anydrop.app.data.repository.FileNameHelper
import com.anydrop.app.data.repository.RenameResult
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anydrop.app.R
import com.anydrop.app.data.model.MediaItem
import com.anydrop.app.ui.theme.Amber
import com.anydrop.app.ui.theme.LedRed
import com.anydrop.app.ui.theme.MediumGray
import com.anydrop.app.ui.theme.White
import java.io.File

/** The per-item 3-dot dropdown menu: Share / (Add to collection) / (Rename) / Delete / Info. */
@Composable
fun MediaItemDropdown(
    item: MediaItem,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    onAddToCollection: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onSaveSound: (() -> Unit)? = null,
    onEditVideo: (() -> Unit)? = null,
    onCompress: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val context = LocalContext.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_share), fontFamily = AppFont) },
            leadingIcon = { Icon(Icons.Default.Share, null, tint = AccentText) },
            onClick = {
                onDismiss()
                shareMedia(context, item)
            }
        )
        onAddToCollection?.let { add ->
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_to_collection), fontFamily = AppFont) },
                leadingIcon = { Icon(Icons.Default.CreateNewFolder, null, tint = AccentText) },
                onClick = { onDismiss(); add() }
            )
        }
        onAddToPlaylist?.let { add ->
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_to_playlist), fontFamily = AppFont) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null, tint = AccentText) },
                onClick = { onDismiss(); add() }
            )
        }
        onRemoveFromPlaylist?.let { remove ->
            DropdownMenuItem(
                text = { Text(stringResource(R.string.remove_from_playlist), fontFamily = AppFont) },
                leadingIcon = { Icon(Icons.Default.RemoveCircleOutline, null, tint = AccentText) },
                onClick = { onDismiss(); remove() }
            )
        }
        onSaveSound?.let { save ->
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_save_sound), fontFamily = AppFont) },
                leadingIcon = { Icon(Icons.Default.MusicNote, null, tint = AccentText) },
                onClick = { onDismiss(); save() }
            )
        }
        onEditVideo?.let { edit ->
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_edit_video), fontFamily = AppFont) },
                leadingIcon = { Icon(Icons.Default.ContentCut, null, tint = AccentText) },
                onClick = { onDismiss(); edit() }
            )
        }
        onCompress?.let { compress ->
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_compress), fontFamily = AppFont) },
                leadingIcon = { Icon(Icons.Default.Compress, null, tint = AccentText) },
                onClick = { onDismiss(); compress() }
            )
        }
        onRename?.let { rename ->
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_rename), fontFamily = AppFont) },
                leadingIcon = { Icon(Icons.Default.Edit, null, tint = AccentText) },
                onClick = { onDismiss(); rename() }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_delete), fontFamily = AppFont) },
            leadingIcon = { Icon(Icons.Default.Delete, null, tint = LedRed) },
            onClick = { onDismiss(); onDelete() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_info), fontFamily = AppFont) },
            leadingIcon = { Icon(Icons.Default.Info, null, tint = White) },
            onClick = { onDismiss(); onInfo() }
        )
    }
}

/**
 * Rename for a library item: the dialog, then (for a file another app made) Android's "allow
 * AnyDrop to modify this?" step, after which the rename runs again. Keep it in the screen at
 * all times; [target] non-null opens the dialog.
 */
@Composable
fun MediaRenameHost(
    target: MediaItem?,
    onDismiss: () -> Unit,
    rename: (MediaItem, String, (RenameResult) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Pair<MediaItem, String>?>(null) }
    val report: (RenameResult) -> Unit = { result ->
        val message = when (result) {
            is RenameResult.Done -> R.string.rename_done
            is RenameResult.Failed -> when (result.reason) {
                RenameResult.Reason.INVALID_NAME -> R.string.rename_invalid
                RenameResult.Reason.NAME_TAKEN -> R.string.rename_taken
                RenameResult.Reason.ERROR -> R.string.rename_failed
            }
            is RenameResult.NeedsConsent -> R.string.rename_failed
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val (item, name) = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (res.resultCode == Activity.RESULT_OK) rename(item, name, report)
    }
    target?.let { item ->
        RenameMediaDialog(
            item = item,
            onDismiss = onDismiss,
            onConfirm = { name ->
                onDismiss()
                rename(item, name) { result ->
                    if (result is RenameResult.NeedsConsent) {
                        pending = item to name
                        consent.launch(IntentSenderRequest.Builder(result.sender).build())
                    } else {
                        report(result)
                    }
                }
            }
        )
    }
}

/** Asks for the new name; it opens with the current one (without its extension) selected. */
@Composable
private fun RenameMediaDialog(item: MediaItem, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val current = remember(item) {
        val name = item.title.ifBlank { File(item.localFilePath).name }
        val ext = name.substringAfterLast('.', "")
        // Titles of files usually carry their extension; songs show their title tag.
        if (ext.isNotEmpty() && ext.length <= 4 && ext.all { it.isLetterOrDigit() }) name.substringBeforeLast('.') else name
    }
    var field by remember(item) { mutableStateOf(TextFieldValue(current, TextRange(0, current.length))) }
    val valid = FileNameHelper.cleanName(field.text) != null
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MediumGray,
        title = { Text(stringResource(R.string.rename_title), color = AccentText, fontFamily = AppFont) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = { field = it.copy(text = it.text.replace("\n", "")) },
                singleLine = true,
                isError = !valid,
                label = { Text(stringResource(R.string.rename_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(field.text) }),
                textStyle = TextStyle(textDirection = TextDirection.Content),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Amber,
                    unfocusedBorderColor = White.copy(alpha = 0.3f),
                    cursorColor = Amber,
                    focusedTextColor = White,
                    unfocusedTextColor = White,
                    focusedLabelColor = Amber,
                    unfocusedLabelColor = White.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(field.text) }, enabled = valid) {
                Text(stringResource(R.string.btn_save), color = if (valid) Amber else White.copy(alpha = 0.3f), fontFamily = AppFont)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.6f), fontFamily = AppFont)
            }
        }
    )
}

/** Confirm-before-delete dialog. Handles single or multiple items. */
@Composable
fun DeleteConfirmDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MediumGray,
        title = { Text(stringResource(R.string.delete_title), color = LedRed, fontFamily = AppFont) },
        text = {
            Text(
                if (count > 1) stringResource(R.string.delete_confirm_multi, count)
                else stringResource(R.string.delete_confirm_single),
                color = White,
                fontFamily = AppFont,
                fontSize = 13.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.delete_title), color = LedRed, fontFamily = AppFont)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.6f), fontFamily = AppFont)
            }
        }
    )
}

/** Info dialog: title, location, length, clickable source URL, clickable creator. */
@Composable
fun MediaInfoDialog(
    item: MediaItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MediumGray,
        title = { Text(stringResource(R.string.info_title), color = AccentText, fontFamily = AppFont) },
        text = {
            Column {
                InfoRow(stringResource(R.string.info_title_label), item.title)
                InfoRow(stringResource(R.string.info_saved_to), item.localFilePath)
                if (!item.isImage) {
                    InfoRow(stringResource(R.string.info_length), formatDuration(context, item.durationMs))
                }
                if (item.creator.isNotBlank()) {
                    val creatorLink = item.creatorUrl.ifBlank { item.url }
                    InfoLinkRow(stringResource(R.string.info_creator), item.creator, creatorLink, context)
                }
                if (item.url.isNotBlank()) {
                    InfoLinkRow(stringResource(R.string.info_source), stringResource(R.string.info_open_original), item.url, context)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_close), color = AccentText, fontFamily = AppFont)
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label.uppercase(), color = AccentText.copy(alpha = 0.7f), fontFamily = AppFont, fontSize = 9.sp)
        Text(value, color = White, fontFamily = AppFont, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun InfoLinkRow(label: String, value: String, url: String, context: android.content.Context) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label.uppercase(), color = AccentText.copy(alpha = 0.7f), fontFamily = AppFont, fontSize = 9.sp)
        Text(
            value,
            color = AccentText,
            fontFamily = AppFont,
            fontSize = 12.sp,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.fillMaxWidth().clickableNoRipple {
                if (url.isNotBlank()) {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            }
        )
        Spacer(Modifier.height(10.dp))
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = MutableInteractionSource(),
        indication = null,
        onClick = onClick
    )

private fun formatDuration(context: android.content.Context, ms: Long): String {
    if (ms <= 0) return context.getString(R.string.info_unknown_duration)
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/**
 * Share the media via its MediaStore content URI (works for all library items
 * on Android 10+). App-private files fall back to a FileProvider URI.
 */
fun shareMedia(context: android.content.Context, item: MediaItem) {
    try {
        val mime = when {
            item.isImage -> "image/*"
            item.isAudio -> "audio/*"
            else -> "video/*"
        }
        val uri: Uri? = when {
            item.localUri?.scheme == "content" -> item.localUri
            else -> {
                val file = File(item.localFilePath)
                if (file.exists()) {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                } else {
                    null
                }
            }
        } ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(shareChooser(context, intent))
    } catch (_: Exception) {}
}

/**
 * The system share sheet for [intent]. NO_USER_ACTION tells Android this is not the
 * user leaving the app, so a playing video does not jump into picture-in-picture.
 */
private fun shareChooser(context: android.content.Context, intent: Intent): Intent =
    Intent.createChooser(intent, context.getString(R.string.share_via))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)

/** The web page the item was downloaded from, or null when it has none (e.g. a device video). */
val MediaItem.sourceUrl: String?
    get() = url.trim().takeIf { it.startsWith("https://") || it.startsWith("http://") }

/** Share the link to the page the item was downloaded from, instead of the file. */
fun shareSourceLink(context: android.content.Context, item: MediaItem) {
    val link = item.sourceUrl ?: return
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, link)
            if (item.title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, item.title)
        }
        context.startActivity(shareChooser(context, intent))
    } catch (_: Exception) {}
}
