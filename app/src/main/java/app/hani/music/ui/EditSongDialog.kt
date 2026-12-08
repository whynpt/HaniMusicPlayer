package app.hani.music.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.hani.music.R
import app.hani.music.data.media.SongFolder
import app.hani.music.data.media.findSongFolder
import app.hani.music.domain.model.Song
import app.hani.music.domain.model.SongMetadataOverride
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditSongDialog(
    scannedSong: Song,
    correction: SongMetadataOverride?,
    onSave: suspend (SongMetadataOverride?) -> Unit,
    onDismiss: () -> Unit
) {
    val displayedSong = correction?.applyTo(scannedSong) ?: scannedSong
    val context = LocalContext.current
    var title by rememberSaveable(scannedSong.id) { mutableStateOf(displayedSong.title) }
    var artist by rememberSaveable(scannedSong.id) { mutableStateOf(displayedSong.artist) }
    var album by rememberSaveable(scannedSong.id) { mutableStateOf(displayedSong.album) }
    var restoreRequested by rememberSaveable(scannedSong.id) { mutableStateOf(false) }
    var titleInvalid by rememberSaveable(scannedSong.id) { mutableStateOf(false) }
    var saveFailed by rememberSaveable(scannedSong.id) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var folder by remember(scannedSong.uri) { mutableStateOf<SongFolder?>(null) }
    var isLoadingFolder by remember(scannedSong.uri) { mutableStateOf(true) }
    var folderOpenFailed by remember(scannedSong.uri) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(context, scannedSong.uri) {
        folder = withContext(Dispatchers.IO) { findSongFolder(context, scannedSong.uri) }
        isLoadingFolder = false
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = RoundedCornerShape(16.dp),
        title = { Text("编辑歌曲信息", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        titleInvalid = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isSaving,
                    singleLine = true,
                    label = { Text("歌名") },
                    isError = titleInvalid,
                    supportingText = if (titleInvalid) ({ Text("请输入歌名") }) else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isSaving,
                    singleLine = true,
                    label = { Text("艺人") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isSaving,
                    singleLine = true,
                    label = { Text("专辑") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.song_folder_label), style = MaterialTheme.typography.labelMedium)
                        SelectionContainer {
                            Text(
                                text = if (isLoadingFolder) stringResource(R.string.song_folder_loading)
                                else folder?.displayPath ?: stringResource(R.string.song_folder_unavailable),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    folder?.let { location ->
                        OutlinedButton(
                            enabled = !isSaving,
                            shape = RoundedCornerShape(8.dp),
                            onClick = { folderOpenFailed = !openSongFolder(context, location.uri) }
                        ) {
                            Icon(Icons.Filled.FolderOpen, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.song_folder_open))
                        }
                    }
                    TextButton(
                        enabled = !isSaving,
                        onClick = {
                            title = scannedSong.title
                            artist = scannedSong.artist
                            album = scannedSong.album
                            restoreRequested = true
                            titleInvalid = false
                        }
                    ) { Text("恢复扫描信息") }
                }
                if (folderOpenFailed) {
                    Text(stringResource(R.string.song_folder_open_failed), color = MaterialTheme.colorScheme.error)
                }
                if (saveFailed) {
                    Text("无法保存歌曲信息，请重试。", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                shape = RoundedCornerShape(8.dp),
                onClick = {
                    if (title.isBlank()) {
                        titleInvalid = true
                        return@Button
                    }

                    val updated = SongMetadataOverride.fromEdit(
                        scannedSong, correction.takeUnless { restoreRequested }, title, artist, album
                    )
                    isSaving = true
                    saveFailed = false
                    scope.launch {
                        try {
                            onSave(updated)
                            onDismiss()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            saveFailed = true
                        } finally {
                            isSaving = false
                        }
                    }
                }
            ) { Text(if (isSaving) "正在保存…" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isSaving) { Text("取消") } }
    )
}

private fun openSongFolder(context: Context, uri: Uri): Boolean {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val activity = context.packageManager.queryIntentActivities(
        intent, PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY
    ).firstOrNull()?.activityInfo ?: return false

    return try {
        context.startActivity(intent.setClassName(activity.packageName, activity.name))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
