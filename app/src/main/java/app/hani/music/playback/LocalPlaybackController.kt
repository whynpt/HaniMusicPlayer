package app.hani.music.playback

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import app.hani.music.domain.model.Song
import app.hani.music.domain.playback.PlayMode

data class PlaybackUiState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null,
    val playMode: PlayMode = PlayMode.Sequential
)

/**
 * A foreground playback controller for songs selected from a persisted SAF tree.
 * The UI owns this controller and releases it when the activity composition is disposed.
 */
class LocalPlaybackController(
    context: Context,
    private val onStateChanged: (PlaybackUiState) -> Unit
) {
    private val player = ExoPlayer.Builder(context.applicationContext).build()
    private var queue: List<Song> = emptyList()
    private var playbackError: String? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                publishState()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                publishState()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                publishState()
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                publishState()
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                publishState()
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                playbackError = "无法播放此音频文件。"
                publishState()
            }
        })
    }

    fun play(songs: List<Song>, startSong: Song) {
        queue = songs.distinctBy(Song::id)
        val startIndex = queue.indexOfFirst { it.id == startSong.id }
        if (startIndex < 0) return

        playbackError = null
        player.setMediaItems(queue.map(::toMediaItem), startIndex, 0L)
        player.prepare()
        player.play()
        publishState()
    }

    fun togglePlayback() {
        if (player.mediaItemCount == 0) return
        if (player.isPlaying) player.pause() else player.play()
        publishState()
    }

    fun setPlayMode(playMode: PlayMode) {
        when (playMode) {
            PlayMode.Sequential -> {
                player.shuffleModeEnabled = false
                player.repeatMode = Player.REPEAT_MODE_OFF
            }

            PlayMode.RepeatAll -> {
                player.shuffleModeEnabled = false
                player.repeatMode = Player.REPEAT_MODE_ALL
            }

            PlayMode.RepeatOne -> {
                player.shuffleModeEnabled = false
                player.repeatMode = Player.REPEAT_MODE_ONE
            }

            PlayMode.Shuffle -> {
                player.repeatMode = Player.REPEAT_MODE_ALL
                player.shuffleModeEnabled = true
            }
        }
        publishState()
    }

    fun next() {
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    fun previous() {
        if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        } else {
            player.seekTo(0L)
        }
    }

    fun release() {
        player.release()
    }

    private fun toMediaItem(song: Song): MediaItem {
        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(song.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .build()
            )
            .build()
    }

    private fun publishState() {
        val currentSong = queue.getOrNull(player.currentMediaItemIndex)
        onStateChanged(
            PlaybackUiState(
                currentSong = currentSong,
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                errorMessage = playbackError,
                playMode = currentPlayMode()
            )
        )
    }

    private fun currentPlayMode(): PlayMode {
        if (player.shuffleModeEnabled) return PlayMode.Shuffle

        return when (player.repeatMode) {
            Player.REPEAT_MODE_ALL -> PlayMode.RepeatAll
            Player.REPEAT_MODE_ONE -> PlayMode.RepeatOne
            else -> PlayMode.Sequential
        }
    }
}
