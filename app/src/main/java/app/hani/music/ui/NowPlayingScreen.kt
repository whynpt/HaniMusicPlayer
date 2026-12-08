package app.hani.music.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.hani.music.domain.model.Song
import app.hani.music.domain.playback.PlayMode
import app.hani.music.playback.PlaybackUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingScreen(
    song: Song,
    state: PlaybackUiState,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onMode: (PlayMode) -> Unit,
    onQueue: () -> Unit,
    onFavorite: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val activity = LocalContext.current as? Activity
    val restoreLightBars by rememberUpdatedState(colors.background.luminance() > 0.5f)
    SideEffect {
        activity?.let {
            WindowCompat.getInsetsController(it.window, it.window.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.let {
                WindowCompat.getInsetsController(it.window, it.window.decorView).apply {
                    isAppearanceLightStatusBars = restoreLightBars
                    isAppearanceLightNavigationBars = restoreLightBars
                }
            }
        }
    }

    var draggedPosition by remember(song.id) { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(0L)
    val shownPosition = draggedPosition?.toLong() ?: state.positionMs.coerceAtMost(duration)
    var modeMenuOpen by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalContentColor provides colors.inverseOnSurface) {
        BoxWithConstraints(modifier.fillMaxSize().background(colors.inverseSurface).safeDrawingPadding()) {
            val artworkSize = minOf(maxWidth - 48.dp, maxHeight * 0.44f, 360.dp).coerceAtLeast(100.dp)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MusicIconButton(Icons.Filled.KeyboardArrowDown, "收起播放页", onBack)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text("正在播放", style = MaterialTheme.typography.bodyMedium)
                    }
                    SongActionMenu(song, isFavorite, null, onEdit, onFavorite)
                }
                Spacer(Modifier.height(20.dp))
                SongArtwork(song, Modifier.size(artworkSize))
                Spacer(Modifier.height(24.dp))
                Row(
                    Modifier.fillMaxWidth().widthIn(max = 420.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title, style = MaterialTheme.typography.headlineLarge,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (state.isBuffering) "正在加载…" else "${song.artist} · ${song.album}",
                            modifier = Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inverseOnSurface.copy(alpha = 0.72f),
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                    MusicIconButton(
                        if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        if (isFavorite) "取消收藏" else "加入收藏",
                        onFavorite,
                        tint = if (isFavorite) colors.inversePrimary else colors.inverseOnSurface
                    )
                }
                Spacer(Modifier.height(16.dp))
                Slider(
                    value = shownPosition.toFloat().coerceIn(0f, duration.coerceAtLeast(1L).toFloat()),
                    onValueChange = { draggedPosition = it },
                    onValueChangeFinished = {
                        draggedPosition?.let { onSeek(it.toLong()) }
                        draggedPosition = null
                    },
                    valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                    enabled = duration > 0L,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.inversePrimary,
                        activeTrackColor = colors.inversePrimary,
                        inactiveTrackColor = colors.inverseOnSurface.copy(alpha = 0.24f)
                    ),
                    thumb = {
                        Box(
                            Modifier.size(14.dp).background(
                                colors.inversePrimary, androidx.compose.foundation.shape.CircleShape
                            )
                        )
                    },
                    track = { slider ->
                        SliderDefaults.Track(
                            sliderState = slider,
                            modifier = Modifier.height(4.dp),
                            colors = SliderDefaults.colors(
                                activeTrackColor = colors.inversePrimary,
                                inactiveTrackColor = colors.inverseOnSurface.copy(alpha = 0.24f)
                            ),
                            drawStopIndicator = null,
                            thumbTrackGapSize = 0.dp
                        )
                    }
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatMusicTime(shownPosition), style = MaterialTheme.typography.labelMedium)
                    Text(formatMusicTime(duration), style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(22.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        MusicIconButton(state.playMode.icon(), state.playMode.label(), { modeMenuOpen = true })
                        androidx.compose.material3.DropdownMenu(
                            expanded = modeMenuOpen, onDismissRequest = { modeMenuOpen = false }
                        ) {
                            PlayMode.entries.forEach { mode ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(mode.label()) },
                                    leadingIcon = { Icon(mode.icon(), null) },
                                    onClick = {
                                        onMode(mode)
                                        modeMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    MusicIconButton(Icons.Filled.SkipPrevious, "上一首", onPrevious, Modifier.size(52.dp))
                    FilledIconButton(
                        onClick = onToggle, modifier = Modifier.size(72.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.inversePrimary, contentColor = colors.inverseSurface
                        )
                    ) {
                        if (state.isBuffering) {
                            CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.dp, color = colors.inverseSurface)
                        } else {
                            Icon(
                                if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (state.isPlaying) "暂停" else "播放", Modifier.size(34.dp)
                            )
                        }
                    }
                    MusicIconButton(Icons.Filled.SkipNext, "下一首", onNext, Modifier.size(52.dp))
                    MusicIconButton(Icons.AutoMirrored.Filled.QueueMusic, "播放队列", onQueue)
                }
                if (state.errorMessage != null) {
                    Text(
                        state.errorMessage, modifier = Modifier.padding(top = 16.dp),
                        style = MaterialTheme.typography.bodyMedium, color = colors.inversePrimary
                    )
                }
                Spacer(Modifier.height(24.dp))
                TextButton(
                    onClick = onQueue,
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = colors.inverseOnSurface)
                ) {
                    Icon(Icons.AutoMirrored.Filled.QueueMusic, null, Modifier.size(20.dp))
                    Text("  播放队列 · ${state.queue.size} 首", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

internal fun PlayMode.icon(): ImageVector = when (this) {
    PlayMode.Sequential -> Icons.AutoMirrored.Filled.PlaylistPlay
    PlayMode.RepeatAll -> Icons.Filled.Repeat
    PlayMode.RepeatOne -> Icons.Filled.RepeatOne
    PlayMode.Shuffle -> Icons.Filled.Shuffle
}

internal fun PlayMode.label(): String = when (this) {
    PlayMode.Sequential -> "顺序播放"
    PlayMode.RepeatAll -> "列表循环"
    PlayMode.RepeatOne -> "单曲循环"
    PlayMode.Shuffle -> "随机循环"
}
