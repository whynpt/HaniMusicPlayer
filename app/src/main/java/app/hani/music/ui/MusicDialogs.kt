package app.hani.music.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.hani.music.data.folder.MusicFolder
import app.hani.music.data.media.UnsupportedAudioFile
import app.hani.music.domain.model.Song

@Composable
internal fun MusicFoldersDialog(
    folders: List<MusicFolder>,
    songCount: Int,
    unsupported: List<UnsupportedAudioFile>,
    loading: Boolean,
    error: String?,
    onAdd: () -> Unit,
    onRefresh: () -> Unit,
    onRemove: (MusicFolder) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        title = { Text("音乐文件夹", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 410.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (loading) "正在读取音乐…" else "$songCount 首歌曲 · ${folders.size} 个文件夹",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
                )
                folders.forEach { folder ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(folder.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                Uri.decode(folder.uri).substringAfter("/tree/").substringAfter(':'),
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!loading) {
                            MusicIconButton(Icons.Filled.Close, "移除文件夹 ${folder.displayName}", { onRemove(folder) })
                        }
                    }
                }
                if (folders.isEmpty()) Text("尚未添加音乐文件夹。")
                if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = colors.error)
                if (unsupported.isNotEmpty()) {
                    Text(
                        "已跳过 ${unsupported.size} 首不支持的音频（${unsupported.map { it.format }.distinct().joinToString()}）",
                        modifier = Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        unsupported.take(5).joinToString("\n") { it.name },
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onRefresh, enabled = folders.isNotEmpty() && !loading) { Text("重新扫描") }
                TextButton(onClick = onAdd) { Text("添加文件夹") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("完成") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueueSheet(
    songs: List<Song>,
    currentSongId: String?,
    favorites: Set<String>,
    onPlay: (String) -> Unit,
    onEdit: (Song) -> Unit,
    onFavorite: (Song) -> Unit,
    onDismiss: () -> Unit
) {
    val currentIndex = songs.indexOfFirst { it.id == currentSongId }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("播放队列 · ${songs.size} 首", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            MusicIconButton(Icons.Filled.Close, "关闭播放队列", onDismiss)
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 510.dp).padding(horizontal = 20.dp),
            state = listState
        ) {
            items(songs, key = Song::id) { song ->
                SongListRow(
                    song, song.id == currentSongId, song.id in favorites,
                    onPlay = { onPlay(song.id) },
                    onEdit = { onEdit(song) },
                    onFavorite = { onFavorite(song) }
                )
            }
        }
    }
}
