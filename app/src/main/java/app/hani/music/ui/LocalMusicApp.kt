package app.hani.music.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.hani.music.data.folder.MusicFolder
import app.hani.music.data.folder.MusicFolderStore
import app.hani.music.data.library.CachedLibraryLoad
import app.hani.music.data.library.ScannedMusicLibraryStore
import app.hani.music.data.library.SongMetadataStore
import app.hani.music.data.media.DocumentTreeAudioScanner
import app.hani.music.data.media.UnsupportedAudioFile
import app.hani.music.domain.model.Song
import app.hani.music.domain.model.SongMetadataOverride
import app.hani.music.playback.LocalPlaybackController
import app.hani.music.playback.PlaybackUiState
import app.hani.music.ui.theme.MusicPalette
import app.hani.music.ui.theme.ThemePaletteDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

internal enum class LibraryTab(val label: String, val title: String) {
    Songs("歌曲", "音乐库"),
    Albums("专辑", "专辑"),
    Artists("艺人", "艺人"),
    Favorites("收藏", "收藏")
}

internal data class MusicCollection(
    val key: String,
    val title: String,
    val subtitle: String,
    val songs: List<Song>
)

@Composable
internal fun LocalMusicApp(
    selectedPalette: MusicPalette?,
    onSelectPalette: (MusicPalette?) -> Unit,
    modifier: Modifier = Modifier
) {
    val appContext = LocalContext.current.applicationContext
    val folderStore = remember(appContext) { MusicFolderStore(appContext) }
    val cache = remember(appContext) { ScannedMusicLibraryStore(appContext) }
    val scanner = remember(appContext) { DocumentTreeAudioScanner(appContext) }
    val artworkLoader = remember(appContext) { ArtworkLoader(appContext) }
    val scanMutex = remember { Mutex() }
    val scope = rememberCoroutineScope()

    var folders by remember { mutableStateOf(folderStore.load()) }
    var scannedSongs by remember { mutableStateOf(emptyList<Song>()) }
    var corrections by remember { mutableStateOf(emptyMap<String, SongMetadataOverride>()) }
    var isLoadingCorrections by remember { mutableStateOf(true) }
    var correctionLoadError by remember { mutableStateOf(false) }
    var unsupported by remember { mutableStateOf(emptyList<UnsupportedAudioFile>()) }
    var isLoadingLibrary by remember { mutableStateOf(folders.isNotEmpty()) }
    var isScanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var showFolders by rememberSaveable { mutableStateOf(false) }
    var showThemes by rememberSaveable { mutableStateOf(false) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    var editingSongId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableStateOf(LibraryTab.Songs) }
    var collectionKey by rememberSaveable { mutableStateOf<String?>(null) }
    var favoriteIds by remember { mutableStateOf(emptySet<String>()) }
    var playbackState by remember { mutableStateOf(PlaybackUiState()) }

    val onPlaybackChanged by rememberUpdatedState<(PlaybackUiState) -> Unit> { playbackState = it }
    val controller = remember(appContext) {
        LocalPlaybackController(appContext) { onPlaybackChanged(it) }
    }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var isStarted by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            isStarted = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(controller, isStarted) {
        while (isStarted && isActive) {
            controller.refreshProgress()
            delay(500L)
        }
    }

    LaunchedEffect(appContext) {
        try {
            corrections = withContext(Dispatchers.IO) {
                SongMetadataStore(appContext).use { it.load() }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            correctionLoadError = true
        } finally {
            isLoadingCorrections = false
        }
    }

    suspend fun scanFolders() {
        scanMutex.lock()
        val snapshot = folders
        isScanning = true
        scanError = null
        try {
            if (snapshot.isEmpty()) {
                scannedSongs = emptyList()
                unsupported = emptyList()
                withContext(Dispatchers.IO) { cache.clear() }
            } else {
                val result = withContext(Dispatchers.IO) { scanner.scan(snapshot.map(MusicFolder::uri)) }
                if (snapshot == folders) {
                    scannedSongs = result.songs
                    unsupported = result.unsupportedAudioFiles
                    if (result.unavailableFolderUris.isNotEmpty()) {
                        scanError = "有些文件夹已无法读取，请移除后重新添加。"
                    } else {
                        try {
                            withContext(Dispatchers.IO) { cache.save(snapshot.map(MusicFolder::uri), result) }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            scanError = "音乐扫描完成，但无法保存索引，请重新扫描。"
                        }
                    }
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            if (snapshot == folders) scanError = "扫描音乐文件夹失败，请重试。"
        } finally {
            isScanning = false
            isLoadingLibrary = false
            scanMutex.unlock()
        }
    }

    val folderUris = folders.map(MusicFolder::uri)
    LaunchedEffect(folderUris) {
        val snapshot = folders
        if (snapshot.isEmpty()) {
            scannedSongs = emptyList()
            unsupported = emptyList()
            scanError = null
            withContext(Dispatchers.IO) { cache.clear() }
            isLoadingLibrary = false
            return@LaunchedEffect
        }
        isLoadingLibrary = true
        when (val cached = withContext(Dispatchers.IO) { cache.load(snapshot.map(MusicFolder::uri)) }) {
            is CachedLibraryLoad.Hit -> {
                if (snapshot == folders) {
                    scannedSongs = cached.result.songs
                    unsupported = cached.result.unsupportedAudioFiles
                    scanError = null
                    isLoadingLibrary = false
                }
            }
            CachedLibraryLoad.Missing -> scanFolders()
            CachedLibraryLoad.AccessRevoked -> {
                if (snapshot == folders) {
                    scannedSongs = emptyList()
                    unsupported = emptyList()
                    scanError = "文件夹访问权限已失效，请在设置中重新选择。"
                    isLoadingLibrary = false
                }
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                appContext.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                folderStore.add(uri)
                folders = folderStore.load()
                showFolders = true
            } catch (_: Exception) {
                scanError = "无法保留文件夹访问权限，请重新选择。"
            }
        }
    }

    val scannedById = remember(scannedSongs) { scannedSongs.associateBy(Song::id) }
    val songs = remember(scannedSongs, corrections) {
        scannedSongs.map { corrections[it.id]?.applyTo(it) ?: it }
    }
    val effectiveById = remember(songs) { songs.associateBy(Song::id) }
    val filtered = remember(songs, searchQuery) {
        if (searchQuery.isBlank()) songs else songs.filter {
            it.title.contains(searchQuery, true) ||
                it.artist.contains(searchQuery, true) || it.album.contains(searchQuery, true)
        }
    }
    val albums = remember(songs) {
        songs.groupBy { it.album to it.artist }.map { (key, tracks) ->
            MusicCollection("album:${key.first.length}:${key.first}${key.second}", key.first, key.second, tracks)
        }.sortedBy { it.title.lowercase() }
    }
    val artists = remember(songs) {
        songs.groupBy(Song::artist).map { (name, tracks) ->
            MusicCollection("artist:$name", name, "${tracks.size} 首歌曲", tracks)
        }.sortedBy { it.title.lowercase() }
    }
    val collection = (albums + artists).firstOrNull { it.key == collectionKey }
    val listedSongs = remember(filtered, selectedTab, favoriteIds, collection) {
        when {
            collection != null -> {
                val identifiers = collection.songs.mapTo(hashSetOf(), Song::id)
                filtered.filter { it.id in identifiers }
            }
            selectedTab == LibraryTab.Favorites -> filtered.filter { it.id in favoriteIds }
            else -> filtered
        }
    }
    val filteredIds = remember(filtered) { filtered.mapTo(hashSetOf(), Song::id) }
    val collections = when (selectedTab) {
        LibraryTab.Albums -> albums
        LibraryTab.Artists -> artists
        else -> emptyList()
    }.filter { group -> group.songs.any { it.id in filteredIds } }
    val queued = remember(playbackState.queue, effectiveById, corrections) {
        playbackState.queue.map { effectiveById[it.id] ?: corrections[it.id]?.applyTo(it) ?: it }
    }
    val currentSong = playbackState.currentSong?.let {
        effectiveById[it.id] ?: corrections[it.id]?.applyTo(it) ?: it
    }

    fun toggleFavorite(song: Song) {
        favoriteIds = if (song.id in favoriteIds) favoriteIds - song.id else favoriteIds + song.id
    }

    fun play(selection: List<Song>, song: Song) {
        val raw = selection.map { scannedById[it.id] ?: it }
        controller.play(raw, scannedById[song.id] ?: song)
    }

    BackHandler(enabled = showPlayer || collection != null || showSearch) {
        when {
            showPlayer -> showPlayer = false
            showSearch -> {
                searchQuery = ""
                showSearch = false
            }
            else -> collectionKey = null
        }
    }

    CompositionLocalProvider(LocalArtworkLoader provides artworkLoader) {
        if (showPlayer && currentSong != null) {
            NowPlayingScreen(
                song = currentSong,
                state = playbackState,
                isFavorite = currentSong.id in favoriteIds,
                onBack = { showPlayer = false },
                onToggle = controller::togglePlayback,
                onPrevious = controller::previous,
                onNext = controller::next,
                onSeek = controller::seekTo,
                onMode = controller::setPlayMode,
                onQueue = { showQueue = true },
                onFavorite = { toggleFavorite(currentSong) },
                onEdit = { editingSongId = currentSong.id },
                modifier = modifier
            )
        } else {
            MusicLibraryScreen(
                selectedTab = selectedTab,
                onTab = { selectedTab = it; collectionKey = null },
                songs = listedSongs,
                collections = collections,
                collection = collection,
                onCollection = { collectionKey = it.key },
                onBack = { collectionKey = null },
                totalSongs = songs.size,
                folderCount = folders.size,
                hasFolders = folders.isNotEmpty(),
                loading = isLoadingLibrary || isLoadingCorrections || isScanning,
                scanning = isScanning,
                error = scanError ?: if (correctionLoadError) "无法读取已保存的歌曲信息。" else playbackState.errorMessage,
                unsupportedCount = unsupported.size,
                currentSong = currentSong,
                featuredSong = currentSong ?: songs.firstOrNull(),
                playbackState = playbackState,
                favoriteIds = favoriteIds,
                showSearch = showSearch,
                query = searchQuery,
                onSearch = { showSearch = !showSearch; if (!showSearch) searchQuery = "" },
                onQuery = { searchQuery = it },
                onFolders = { showFolders = true },
                onThemes = { showThemes = true },
                onAddFolder = { folderPicker.launch(null) },
                onRefresh = { scope.launch { scanFolders() } },
                onPlay = { play(listedSongs, it) },
                onFeaturedPlay = {
                    if (currentSong != null) controller.togglePlayback()
                    else songs.firstOrNull()?.let { play(songs, it) }
                },
                onFavorite = ::toggleFavorite,
                onEdit = { editingSongId = it.id },
                onPlayer = { showPlayer = true },
                onToggle = controller::togglePlayback,
                onPrevious = controller::previous,
                onNext = controller::next,
                modifier = modifier
            )
        }

        if (showFolders) {
            MusicFoldersDialog(
                folders, songs.size, unsupported, isScanning || isLoadingLibrary, scanError,
                onAdd = { folderPicker.launch(null) },
                onRefresh = { scope.launch { scanFolders() } },
                onRemove = { folder ->
                    folderStore.remove(folder.uri)
                    folders = folderStore.load()
                },
                onDismiss = { showFolders = false }
            )
        }
        if (showThemes) ThemePaletteDialog(selectedPalette, onSelectPalette) { showThemes = false }
        if (showQueue) {
            QueueSheet(
                queued, currentSong?.id, favoriteIds,
                onPlay = controller::playQueueItem,
                onEdit = { editingSongId = it.id },
                onFavorite = ::toggleFavorite,
                onDismiss = { showQueue = false }
            )
        }
        val editingSong = scannedById[editingSongId] ?: playbackState.queue.firstOrNull { it.id == editingSongId }
        if (!isLoadingCorrections && editingSong != null) {
            EditSongDialog(
                scannedSong = editingSong,
                correction = corrections[editingSong.id],
                onSave = { correction ->
                    withContext(Dispatchers.IO) {
                        SongMetadataStore(appContext).use { it.save(editingSong.id, correction) }
                    }
                    corrections = if (correction == null) corrections - editingSong.id
                    else corrections + (editingSong.id to correction)
                },
                onDismiss = { editingSongId = null }
            )
        }
    }
}
