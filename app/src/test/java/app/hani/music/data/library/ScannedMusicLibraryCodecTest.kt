package app.hani.music.data.library

import app.hani.music.data.media.UnsupportedAudioFile
import app.hani.music.domain.model.Song
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class ScannedMusicLibraryCodecTest {
    @Test
    fun roundTripsSongsAndUnsupportedAudioFiles() {
        val snapshot = ScannedMusicLibrarySnapshot(
            folderUris = listOf("content://provider/tree/music", "content://provider/tree/downloads"),
            songs = listOf(
                Song(
                    id = "document:content://provider/document/track-1",
                    uri = "content://provider/document/track-1",
                    title = "海边的歌",
                    artist = "测试歌手",
                    album = "夏日精选",
                    albumId = null,
                    durationMs = 245_000L,
                    sizeBytes = 8_500_000L,
                    dateModifiedSec = 1_780_000_000L,
                    trackNumber = 7,
                    discNumber = null,
                    artworkUri = null,
                    isFavorite = true
                )
            ),
            unsupportedAudioFiles = listOf(
                UnsupportedAudioFile(
                    uri = "content://provider/document/track-2",
                    name = "坚强的理由.dsf",
                    format = "DSF"
                )
            )
        )

        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { stream ->
            ScannedMusicLibraryCodec.write(snapshot, stream)
        }
        val restored = DataInputStream(ByteArrayInputStream(output.toByteArray())).use { stream ->
            ScannedMusicLibraryCodec.read(stream)
        }

        assertEquals(snapshot, restored)
    }

    @Test
    fun rejectsAnUnrecognizedCache() {
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { stream ->
            stream.writeInt(0)
            stream.writeInt(1)
        }

        try {
            DataInputStream(ByteArrayInputStream(output.toByteArray())).use { stream ->
                ScannedMusicLibraryCodec.read(stream)
            }
            fail("Expected an invalid cache to be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected: an old or corrupted cache must trigger a fresh scan instead of a crash.
        }
    }
}
