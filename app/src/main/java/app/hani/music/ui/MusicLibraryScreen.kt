package app.hani.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.hani.music.domain.model.Song
import app.hani.music.playback.PlaybackUiState
import java.util.Locale

@Composable
internal fun MusicLibraryScreen(
    selectedTab: LibraryTab,
    onTab: (LibraryTab) -> Unit,
    songs: List<Song>,
    collections: List<MusicCollection>,
    collection: MusicCollection?,
    onCollection: (MusicCollection) -> Unit,
    onBack: () -> Unit,
    totalSongs: Int,
    folderCount: Int,
    hasFolders: Boolean,
    loading: Boolean,
    scanning: Boolean,
    error: String?,
    unsupportedCount: Int,
    currentSong: Song?,
    featuredSong: Song?,
    playbackState: PlaybackUiState,
    favoriteIds: Set<String>,
    showSearch: Boolean,
    query: String,
    onSearch: () -> Unit,
    onQuery: (String) -> Unit,
    onFolders: () -> Unit,
    onThemes: () -> Unit,
    onAddFolder: () -> Unit,
    onRefresh: () -> Unit,
    onPlay: (Song) -> Unit,
    onFeaturedPlay: () -> Unit,
    onFavorite: (Song) -> Unit,
    onEdit: (Song) -> Unit,
    onPlayer: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LibraryHeader(
                title = collection?.title ?: selectedTab.title,
                subtitle = if (collection != null) collection.subtitle else "本地音乐",
                canGoBack = collection != null,
                onBack = onBack,
                onSearch = onSearch,
                onFolders = onFolders,
                onThemes = onThemes
            )
        },
        bottomBar = {
            Column(Modifier.background(colors.surface).navigationBarsPadding()) {
                if (currentSong != null) {
                    MiniPlayer(currentSong, playbackState, onPlayer, onToggle, onPrevious, onNext)
                }
                LibraryNavigation(selectedTab, onTab)
            }
        }
    ) { insets ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.padding(insets).consumeWindowInsets(insets).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(
                if (selectedTab == LibraryTab.Albums && collection == null) 16.dp else 0.dp
            )
        ) {
            if (showSearch) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQuery,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        placeholder = { Text("搜索歌名、艺人或专辑", style = MaterialTheme.typography.bodyMedium) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        shape = RoundedCornerShape(10.dp),
                        trailingIcon = { MusicIconButton(Icons.Filled.Close, "关闭搜索", onSearch) }
                    )
                }
            }
            if (collection == null && hasFolders) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "$totalSongs 首歌曲 · $folderCount 个文件夹",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        if (loading) {
                            CircularProgressIndicator(Modifier.padding(12.dp).size(18.dp), strokeWidth = 2.dp)
                        } else {
                            MusicIconButton(Icons.Filled.Refresh, "重新扫描", onRefresh, Modifier.size(40.dp))
                        }
                    }
                }
            }
            if (error != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, null, Modifier.size(18.dp), tint = colors.error)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            error, modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall, color = colors.error
                        )
                    }
                }
            }
            when {
                !hasFolders -> item(span = { GridItemSpan(maxLineSpan) }) {
                    LibraryEmptyState("把喜欢的音乐带进来", "选择音乐文件夹，建立你的本地曲库。", "添加音乐文件夹", onAddFolder)
                }
                loading && songs.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 50.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(if (scanning) "正在扫描音乐…" else "正在读取曲库…")
                    }
                }
                collection == null && selectedTab in listOf(LibraryTab.Albums, LibraryTab.Artists) -> {
                    if (collections.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LibraryEmptyState("未找到${selectedTab.label}", "试试其他搜索关键词或添加音乐文件夹。", "管理文件夹", onFolders)
                        }
                    }
                    items(
                        collections,
                        key = { it.key },
                        span = { if (selectedTab == LibraryTab.Artists) GridItemSpan(2) else GridItemSpan(1) }
                    ) { group ->
                        if (selectedTab == LibraryTab.Albums) {
                            AlbumTile(group) { onCollection(group) }
                        } else {
                            ArtistListRow(group) { onCollection(group) }
                        }
                    }
                }
                else -> {
                    if (collection != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            CollectionHeader(collection) {
                                songs.firstOrNull()?.let(onPlay)
                            }
                        }
                    } else if (selectedTab == LibraryTab.Songs && query.isBlank() && featuredSong != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            FeaturedSong(
                                featuredSong, currentSong != null, playbackState.isPlaying,
                                onOpen = { if (currentSong != null) onPlayer() else onFeaturedPlay() },
                                onToggle = onFeaturedPlay
                            )
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            when {
                                query.isNotBlank() -> "搜索结果 · ${songs.size} 首"
                                collection != null -> "${songs.size} 首歌曲"
                                selectedTab == LibraryTab.Favorites -> "我的收藏"
                                else -> "全部歌曲"
                            },
                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (songs.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val favorites = selectedTab == LibraryTab.Favorites
                            LibraryEmptyState(
                                if (favorites) "还没有收藏" else "未找到音乐",
                                if (favorites) "在歌曲菜单里收藏喜欢的音乐。" else "试试其他关键词，或重新扫描音乐文件夹。",
                                if (favorites) "查看歌曲" else "管理文件夹",
                                if (favorites) ({ onTab(LibraryTab.Songs) }) else onFolders
                            )
                        }
                    }
                    items(songs, key = Song::id, span = { GridItemSpan(2) }) { song ->
                        SongListRow(
                            song, song.id == currentSong?.id, song.id in favoriteIds,
                            onPlay = { onPlay(song) },
                            onEdit = { onEdit(song) },
                            onFavorite = { onFavorite(song) }
                        )
                    }
                }
            }
            if (unsupportedCount > 0 && collection == null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    TextButton(onClick = onFolders, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Filled.Info, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("已跳过 $unsupportedCount 首不支持的音频", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    title: String,
    subtitle: String,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onFolders: () -> Unit,
    onThemes: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (canGoBack) 8.dp else 20.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (canGoBack) MusicIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回曲库", onBack)
        Column(Modifier.weight(1f)) {
            Text(
                subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(title, style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        MusicIconButton(Icons.Filled.Search, "搜索音乐", onSearch)
        Box {
            MusicIconButton(Icons.Filled.Settings, "设置", { expanded = true })
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("音乐文件夹") },
                    leadingIcon = { Icon(Icons.Filled.FolderOpen, null) },
                    onClick = { expanded = false; onFolders() }
                )
                DropdownMenuItem(
                    text = { Text("主题配色") },
                    onClick = { expanded = false; onThemes() }
                )
            }
        }
    }
}

@Composable
private fun LibraryNavigation(selected: LibraryTab, onTab: (LibraryTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 8.dp)) {
        LibraryTab.entries.forEach { tab ->
            val active = tab == selected
            Column(
                Modifier.weight(1f).selectable(active, role = Role.Tab, onClick = { onTab(tab) })
                    .padding(top = 8.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    Modifier.size(width = 46.dp, height = 26.dp)
                        .background(if (active) colors.secondaryContainer else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        when (tab) {
                            LibraryTab.Songs -> Icons.Filled.MusicNote
                            LibraryTab.Albums -> Icons.Filled.Album
                            LibraryTab.Artists -> Icons.Filled.PersonOutline
                            LibraryTab.Favorites -> Icons.Filled.FavoriteBorder
                        },
                        contentDescription = null, modifier = Modifier.size(21.dp),
                        tint = if (active) colors.primary else colors.onSurfaceVariant
                    )
                }
                Text(tab.label, style = MaterialTheme.typography.labelSmall, color = if (active) colors.primary else colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FeaturedSong(
    song: Song,
    hasCurrent: Boolean,
    playing: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.secondaryContainer)
            .clickable(onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongArtwork(song, Modifier.size(60.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (hasCurrent) song.artist else "${song.artist} · ${song.album}",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        FilledIconButton(
            onClick = onToggle, modifier = Modifier.size(44.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
        ) {
            Icon(if (hasCurrent && playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (hasCurrent && playing) "暂停" else "播放")
        }
    }
}

@Composable
private fun AlbumTile(collection: MusicCollection, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)) {
        SongArtwork(collection.songs.first(), Modifier.fillMaxWidth().aspectRatio(1f))
        Text(
            collection.title, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            collection.subtitle, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ArtistListRow(collection: MusicCollection, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongArtwork(collection.songs.first(), Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(collection.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(collection.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CollectionHeader(collection: MusicCollection, onPlay: () -> Unit) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SongArtwork(collection.songs.first(), Modifier.size(96.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${collection.songs.size} 首歌曲", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onPlay, shape = RoundedCornerShape(8.dp)) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Text("播放全部")
            }
        }
    }
}

@Composable
internal fun SongListRow(
    song: Song,
    current: Boolean,
    favorite: Boolean,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onFavorite: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(if (current) colors.secondaryContainer.copy(alpha = 0.48f) else Color.Transparent)
                .clickable(onClick = onPlay).padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SongArtwork(song, Modifier.size(46.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title, style = MaterialTheme.typography.titleSmall,
                    color = if (current) colors.primary else colors.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${song.artist} · ${song.album}", style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(formatMusicTime(song.durationMs), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            SongActionMenu(song, favorite, onPlay, onEdit, onFavorite)
        }
        HorizontalDivider(Modifier.padding(start = 58.dp), color = colors.outlineVariant.copy(alpha = 0.48f))
    }
}

@Composable
internal fun SongActionMenu(
    song: Song,
    favorite: Boolean,
    onPlay: (() -> Unit)?,
    onEdit: () -> Unit,
    onFavorite: () -> Unit,
    tint: Color = LocalContentColor.current
) {
    var expanded by remember(song.id) { mutableStateOf(false) }
    Box {
        MusicIconButton(Icons.Filled.MoreVert, "歌曲菜单", { expanded = true }, Modifier.size(40.dp), tint)
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            if (onPlay != null) {
                DropdownMenuItem(
                    text = { Text("播放") }, leadingIcon = { Icon(Icons.Filled.PlayArrow, null) },
                    onClick = { expanded = false; onPlay() }
                )
            }
            DropdownMenuItem(
                text = { Text(if (favorite) "取消收藏" else "加入收藏") },
                leadingIcon = { Icon(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null) },
                onClick = { expanded = false; onFavorite() }
            )
            DropdownMenuItem(
                text = { Text("编辑歌曲信息") }, leadingIcon = { Icon(Icons.Filled.Edit, null) },
                onClick = { expanded = false; onEdit() }
            )
        }
    }
}

@Composable
private fun MiniPlayer(
    song: Song,
    state: PlaybackUiState,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp)
            .fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpen),
        color = colors.inverseSurface, contentColor = colors.inverseOnSurface, shape = RoundedCornerShape(12.dp)
    ) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SongArtwork(song, Modifier.size(40.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (state.isBuffering) "正在加载…" else song.artist,
                    style = MaterialTheme.typography.bodySmall, color = colors.inverseOnSurface.copy(alpha = 0.75f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            MusicIconButton(Icons.Filled.SkipPrevious, "上一首", onPrevious, Modifier.size(40.dp))
            FilledIconButton(
                onClick = onToggle, modifier = Modifier.size(42.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colors.inversePrimary, contentColor = colors.inverseSurface
                )
            ) {
                Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (state.isPlaying) "暂停" else "播放")
            }
            MusicIconButton(Icons.Filled.SkipNext, "下一首", onNext, Modifier.size(40.dp))
        }
    }
}

@Composable
private fun LibraryEmptyState(title: String, message: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Filled.MusicNote, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onAction) { Text(action) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MusicIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState()
    ) {
        IconButton(onClick = onClick, modifier = modifier) {
            Icon(icon, label, Modifier.size(22.dp), tint = tint)
        }
    }
}

internal fun formatMusicTime(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0L) / 1000L
    return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
}
