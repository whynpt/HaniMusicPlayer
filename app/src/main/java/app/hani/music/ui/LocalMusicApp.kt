package app.hani.music.ui

import android.content.Intent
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.hani.music.data.folder.MusicFolder
import app.hani.music.data.folder.MusicFolderStore
import app.hani.music.data.library.CachedLibraryLoad
import app.hani.music.data.library.ScannedMusicLibraryStore
import app.hani.music.data.media.DocumentTreeAudioScanner
import app.hani.music.data.media.UnsupportedAudioFile
import app.hani.music.domain.model.Song
import app.hani.music.domain.playback.PlayMode
import app.hani.music.playback.LocalPlaybackController
import app.hani.music.playback.PlaybackUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LibraryTab(val label: String) {
    Songs("歌曲"),
    Albums("专辑"),
    Artists("艺人"),
    Favorites("收藏")
}

private data class AlbumGroup(
    val title: String,
    val artist: String,
    val songs: List<Song>
)

private data class ArtistGroup(
    val name: String,
    val songs: List<Song>
)

@Composable
fun LocalMusicApp(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val folderStore = remember(appContext) { MusicFolderStore(appContext) }
    val scannedLibraryStore = remember(appContext) { ScannedMusicLibraryStore(appContext) }
    val scanner = remember(appContext) { DocumentTreeAudioScanner(appContext) }
    val scope = rememberCoroutineScope()

    var folders by remember { mutableStateOf(folderStore.load()) }
    var songs by remember { mutableStateOf(emptyList<Song>()) }
    var unsupportedAudioFiles by remember { mutableStateOf(emptyList<UnsupportedAudioFile>()) }
    var isLoadingLibrary by remember { mutableStateOf(folders.isNotEmpty()) }
    var isScanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var showFolders by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(LibraryTab.Songs) }
    var favoriteIds by remember { mutableStateOf(emptySet<String>()) }
    var playbackState by remember { mutableStateOf(PlaybackUiState()) }

    val onPlaybackStateChanged by rememberUpdatedState<(PlaybackUiState) -> Unit> { state ->
        playbackState = state
    }
    val playbackController = remember(appContext) {
        LocalPlaybackController(appContext) { state -> onPlaybackStateChanged(state) }
    }

    DisposableEffect(playbackController) {
        onDispose { playbackController.release() }
    }

    suspend fun scanFolders() {
        val folderSnapshot = folders
        if (folderSnapshot.isEmpty()) {
            songs = emptyList()
            unsupportedAudioFiles = emptyList()
            scanError = null
            withContext(Dispatchers.IO) { scannedLibraryStore.clear() }
            isLoadingLibrary = false
            return
        }

        isScanning = true
        scanError = null
        try {
            val result = withContext(Dispatchers.IO) {
                scanner.scan(folderSnapshot.map(MusicFolder::uri))
            }
            if (folderSnapshot == folders) {
                songs = result.songs
                unsupportedAudioFiles = result.unsupportedAudioFiles
                scanError = result.unavailableFolderUris.takeIf { it.isNotEmpty() }?.let {
                    "有些文件夹已无法读取，请移除后重新添加。"
                }
                if (result.unavailableFolderUris.isEmpty()) {
                    val didSaveCache = runCatching {
                        withContext(Dispatchers.IO) {
                            scannedLibraryStore.save(folderSnapshot.map(MusicFolder::uri), result)
                        }
                    }.isSuccess
                    if (!didSaveCache) {
                        scanError = "音乐扫描完成，但无法保存扫描结果；下次启动仍会重新扫描。"
                    }
                }
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (folderSnapshot == folders) {
                scanError = "扫描音乐文件夹失败，请重试。"
            }
        } finally {
            isScanning = false
            isLoadingLibrary = false
        }
    }

    val folderUris = folders.map(MusicFolder::uri)
    LaunchedEffect(folderUris) {
        val folderSnapshot = folders
        if (folderSnapshot.isEmpty()) {
            songs = emptyList()
            unsupportedAudioFiles = emptyList()
            scanError = null
            withContext(Dispatchers.IO) { scannedLibraryStore.clear() }
            isLoadingLibrary = false
            return@LaunchedEffect
        }

        isLoadingLibrary = true
        when (val cachedLibrary = withContext(Dispatchers.IO) {
            scannedLibraryStore.load(folderSnapshot.map(MusicFolder::uri))
        }) {
            is CachedLibraryLoad.Hit -> {
                if (folderSnapshot == folders) {
                    songs = cachedLibrary.result.songs
                    unsupportedAudioFiles = cachedLibrary.result.unsupportedAudioFiles
                    scanError = null
                    isLoadingLibrary = false
                }
            }

            CachedLibraryLoad.Missing -> scanFolders()

            CachedLibraryLoad.AccessRevoked -> {
                if (folderSnapshot == folders) {
                    songs = emptyList()
                    unsupportedAudioFiles = emptyList()
                    scanError = "有些文件夹的访问权限已失效，请重新选择。"
                    isLoadingLibrary = false
                }
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            val didSave = runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                folderStore.add(treeUri)
            }
            if (didSave.isSuccess) {
                folders = folderStore.load()
                showFolders = true
            } else {
                scanError = "系统无法保留对该文件夹的访问权限，请重新选择。"
            }
        }
    }

    val filteredSongs = songs.filter { song ->
        searchQuery.isBlank() || listOf(song.title, song.artist, song.album).any {
            it.contains(searchQuery, ignoreCase = true)
        }
    }
    val displayedSongs = if (selectedTab == LibraryTab.Favorites) {
        filteredSongs.filter { it.id in favoriteIds }
    } else {
        filteredSongs
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            playbackState.currentSong?.let { currentSong ->
                MiniPlayer(
                    song = currentSong,
                    isPlaying = playbackState.isPlaying,
                    isBuffering = playbackState.isBuffering,
                    playMode = playbackState.playMode,
                    onPrevious = playbackController::previous,
                    onTogglePlayback = playbackController::togglePlayback,
                    onNext = playbackController::next,
                    onSelectPlayMode = playbackController::setPlayMode
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Header(
                    onOpenSearch = { showSearch = !showSearch },
                    onOpenFolders = { showFolders = true }
                )
            }
            if (showSearch) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("搜索音乐库") }
                    )
                }
            }
            item {
                LibraryTabs(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it }
                )
            }
            if (folders.isNotEmpty()) {
                item {
                    FolderSummary(
                        folders = folders,
                        songCount = songs.size,
                        isLoading = isScanning || isLoadingLibrary,
                        loadingMessage = if (isScanning) "正在扫描音乐文件夹…" else "正在读取已扫描的音乐…",
                        onManageFolders = { showFolders = true },
                        onRefresh = { scope.launch { scanFolders() } }
                    )
                }
            }
            scanError?.let { error ->
                item { ErrorMessage(error) }
            }
            playbackState.errorMessage?.let { error ->
                item { ErrorMessage(error) }
            }
            unsupportedAudioFiles.takeIf { it.isNotEmpty() }?.let { files ->
                item { UnsupportedFormatsMessage(files) }
            }

            when {
                folders.isEmpty() -> item {
                    EmptyLibrary(
                        title = "选择音乐文件夹",
                        body = "添加文件夹后，应用会扫描其中的音乐文件，并在以后继续访问。",
                        buttonLabel = "添加音乐文件夹",
                        onClick = { folderPicker.launch(null) }
                    )
                }

                isLoadingLibrary || isScanning -> item { LoadingLibrary() }

                selectedTab == LibraryTab.Albums -> {
                    val albums = filteredSongs
                        .groupBy { it.album to it.artist }
                        .map { (key, albumSongs) -> AlbumGroup(key.first, key.second, albumSongs) }
                        .sortedBy { it.title.lowercase() }
                    if (albums.isEmpty()) {
                        item {
                            EmptyLibrary(
                                title = "未找到专辑",
                                body = "请扫描其他文件夹，或确认所选文件夹中包含音频文件。",
                                buttonLabel = "管理文件夹",
                                onClick = { showFolders = true }
                            )
                        }
                    } else {
                        item { SectionTitle("专辑") }
                        item {
                            AlbumRail(
                                albums = albums,
                                onPlayAlbum = { album ->
                                    playbackController.play(album.songs, album.songs.first())
                                }
                            )
                        }
                    }
                }

                selectedTab == LibraryTab.Artists -> {
                    val artists = filteredSongs
                        .groupBy(Song::artist)
                        .map { (artist, artistSongs) -> ArtistGroup(artist, artistSongs) }
                        .sortedBy { it.name.lowercase() }
                    if (artists.isEmpty()) {
                        item {
                            EmptyLibrary(
                                title = "未找到艺人",
                                body = "文件夹扫描完成后会显示艺人信息。",
                                buttonLabel = "重新扫描音乐库",
                                onClick = { scope.launch { scanFolders() } }
                            )
                        }
                    } else {
                        item { SectionTitle("艺人") }
                        items(artists, key = { it.name }) { artist ->
                            ArtistRow(
                                artist = artist,
                                onPlay = { playbackController.play(artist.songs, artist.songs.first()) }
                            )
                        }
                    }
                }

                displayedSongs.isEmpty() -> item {
                    val isFavorites = selectedTab == LibraryTab.Favorites
                    EmptyLibrary(
                        title = if (isFavorites) "还没有收藏" else "未找到音乐",
                        body = if (isFavorites) {
                            "使用歌曲右侧的菜单将歌曲加入收藏。"
                        } else {
                            "请选择包含 MP3、M4A、FLAC、WAV、OGG 等音频文件的文件夹。"
                        },
                        buttonLabel = if (isFavorites) "查看歌曲" else "管理文件夹",
                        onClick = {
                            if (isFavorites) selectedTab = LibraryTab.Songs else showFolders = true
                        }
                    )
                }

                else -> {
                    item {
                        SectionTitle(
                            when (selectedTab) {
                                LibraryTab.Songs -> "歌曲"
                                LibraryTab.Favorites -> "收藏"
                                else -> "歌曲"
                            }
                        )
                    }
                    items(displayedSongs, key = Song::id) { song ->
                        SongRow(
                            song = song,
                            isFavorite = song.id in favoriteIds,
                            onPlay = { playbackController.play(displayedSongs, song) },
                            onToggleFavorite = {
                                favoriteIds = if (song.id in favoriteIds) {
                                    favoriteIds - song.id
                                } else {
                                    favoriteIds + song.id
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showFolders) {
        FolderManagerDialog(
            folders = folders,
            isScanning = isScanning,
            onAddFolder = { folderPicker.launch(null) },
            onRefresh = { scope.launch { scanFolders() } },
            onRemoveFolder = { folder ->
                folderStore.remove(folder.uri)
                folders = folderStore.load()
            },
            onDismiss = { showFolders = false }
        )
    }
}

@Composable
private fun Header(
    onOpenSearch: () -> Unit,
    onOpenFolders: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "音乐库",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "来自已选择文件夹的音乐",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onOpenSearch) {
            Icon(Icons.Filled.Search, contentDescription = "搜索音乐")
        }
        IconButton(onClick = onOpenFolders) {
            Icon(Icons.Filled.Settings, contentDescription = "管理音乐文件夹")
        }
    }
}

@Composable
private fun LibraryTabs(
    selectedTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(LibraryTab.entries) { tab ->
            FilterChip(
                selected = tab == selectedTab,
                onClick = { onSelectTab(tab) },
                label = { Text(tab.label) }
            )
        }
    }
}

@Composable
private fun FolderSummary(
    folders: List<MusicFolder>,
    songCount: Int,
    isLoading: Boolean,
    loadingMessage: String,
    onManageFolders: () -> Unit,
    onRefresh: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isLoading) loadingMessage else "$songCount 首歌曲 · ${folders.size} 个文件夹",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = folders.joinToString { it.displayName },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onRefresh, enabled = !isLoading) { Text("重新扫描") }
            TextButton(onClick = onManageFolders) { Text("文件夹") }
        }
    }
}

@Composable
private fun AlbumRail(
    albums: List<AlbumGroup>,
    onPlayAlbum: (AlbumGroup) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(albums, key = { "${it.title}:${it.artist}" }) { album ->
            Column(
                modifier = Modifier
                    .width(148.dp)
                    .clickable { onPlayAlbum(album) },
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(148.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(coverBrushFor("${album.title}:${album.artist}")),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Text(
                        text = initialsFor(album.title),
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArtistRow(
    artist: ArtistGroup,
    onPlay: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(coverBrushFor(artist.name)),
            contentAlignment = Alignment.Center
        ) {
            Text(initialsFor(artist.name), color = Color.White, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(artist.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = "${artist.songs.size} 首歌曲",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onPlay) { Text("播放") }
    }
}

@Composable
private fun SongRow(
    song: Song,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    var menuExpanded by remember(song.id) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(coverBrushFor(song.id)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initialsFor(song.title),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${song.artist} · ${song.album}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "歌曲菜单")
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("播放") },
                    onClick = {
                        menuExpanded = false
                        onPlay()
                    }
                )
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "取消收藏" else "加入收藏") },
                    onClick = {
                        menuExpanded = false
                        onToggleFavorite()
                    }
                )
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playMode: PlayMode,
    onPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onSelectPlayMode: (PlayMode) -> Unit
) {
    var playModeMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
        color = MaterialTheme.colorScheme.inverseSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(coverBrushFor(song.id)),
                contentAlignment = Alignment.Center
            ) {
                Text(initialsFor(song.title), color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isBuffering) "正在加载…" else song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                TextButton(onClick = { playModeMenuExpanded = true }) {
                    Text(
                        text = playMode.shortLabel(),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                DropdownMenu(
                    expanded = playModeMenuExpanded,
                    onDismissRequest = { playModeMenuExpanded = false }
                ) {
                    PlayMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.longLabel()) },
                            onClick = {
                                playModeMenuExpanded = false
                                onSelectPlayMode(mode)
                            }
                        )
                    }
                }
            }
            IconButton(onClick = onPrevious) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "上一首",
                    tint = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
            FilledIconButton(onClick = onTogglePlayback, modifier = Modifier.size(42.dp)) {
                if (isPlaying) {
                    Text("Ⅱ", style = MaterialTheme.typography.titleLarge)
                } else {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "播放")
                }
            }
            IconButton(onClick = onNext) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "下一首",
                    tint = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        }
    }
}

@Composable
private fun EmptyLibrary(
    title: String,
    body: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onClick) { Text(buttonLabel) }
        }
    }
}

@Composable
private fun LoadingLibrary() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
        Spacer(Modifier.width(12.dp))
        Text("正在扫描音乐文件…")
    }
}

@Composable
private fun ErrorMessage(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun UnsupportedFormatsMessage(files: List<UnsupportedAudioFile>) {
    val formats = files.map(UnsupportedAudioFile::format).distinct().joinToString()
    val examples = files.take(2).joinToString { it.name }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "已跳过 ${files.size} 个不支持的音频文件（$formats）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "系统内置播放器无法解码这些格式。例如：$examples",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FolderManagerDialog(
    folders: List<MusicFolder>,
    isScanning: Boolean,
    onAddFolder: () -> Unit,
    onRefresh: () -> Unit,
    onRemoveFolder: (MusicFolder) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("音乐文件夹") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "请选择需要扫描的文件夹。系统只会授予应用访问你所选文件夹的权限。",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (folders.isEmpty()) {
                    Text(
                        "尚未添加文件夹。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    folders.forEach { folder ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    folder.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    folder.uri,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { onRemoveFolder(folder) }) { Text("移除") }
                        }
                    }
                }
                if (isScanning) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("正在扫描…")
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onRefresh, enabled = folders.isNotEmpty() && !isScanning) {
                    Text("重新扫描")
                }
                TextButton(onClick = onAddFolder) { Text("添加文件夹") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onBackground
    )
}

private val CoverRed = Brush.linearGradient(listOf(Color(0xFFE75A5A), Color(0xFF7A1D3A)))
private val CoverBlue = Brush.linearGradient(listOf(Color(0xFF4E8BBE), Color(0xFF1F344C)))
private val CoverGreen = Brush.linearGradient(listOf(Color(0xFF7DA879), Color(0xFF2C4A3D)))
private val CoverBlack = Brush.linearGradient(listOf(Color(0xFF3A3A3A), Color(0xFF111111)))
private val CoverBrushes = listOf(CoverRed, CoverBlue, CoverGreen, CoverBlack)

private fun coverBrushFor(key: String): Brush {
    return CoverBrushes[(key.hashCode() and Int.MAX_VALUE) % CoverBrushes.size]
}

private fun initialsFor(value: String): String {
    val words = value.trim().split(Regex("\\s+")).filter(String::isNotBlank)
    return when {
        words.isEmpty() -> "♪"
        words.size == 1 -> words.first().take(2).uppercase()
        else -> "${words.first().first()}${words.last().first()}".uppercase()
    }
}

private fun PlayMode.shortLabel(): String {
    return when (this) {
        PlayMode.Sequential -> "顺序"
        PlayMode.RepeatAll -> "循环"
        PlayMode.RepeatOne -> "单曲"
        PlayMode.Shuffle -> "随机"
    }
}

private fun PlayMode.longLabel(): String {
    return when (this) {
        PlayMode.Sequential -> "顺序播放"
        PlayMode.RepeatAll -> "列表循环"
        PlayMode.RepeatOne -> "单曲循环"
        PlayMode.Shuffle -> "随机循环"
    }
}
