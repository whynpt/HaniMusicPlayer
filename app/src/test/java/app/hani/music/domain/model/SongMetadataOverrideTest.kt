package app.hani.music.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongMetadataOverrideTest {
    private val scannedSong = Song(
        id = "document:track-1",
        uri = "content://music/track-1",
        title = "Original title",
        artist = "Original artist",
        album = "Original album",
        albumId = null,
        durationMs = 120_000L,
        sizeBytes = 2_000_000L,
        dateModifiedSec = 1_780_000_000L,
        trackNumber = null,
        discNumber = null,
        artworkUri = null
    )

    @Test
    fun appliesOnlyCorrectedFieldsAfterRescan() {
        val correction = requireNotNull(
            SongMetadataOverride.fromEdit(
                scanned = scannedSong,
                previous = null,
                title = "  海 边 · 的歌  ",
                artist = scannedSong.artist,
                album = scannedSong.album
            )
        )
        val rescannedSong = scannedSong.copy(artist = "New tag", durationMs = 121_000L)

        assertEquals(rescannedSong.copy(title = "海 边 · 的歌"), correction.applyTo(rescannedSong))
    }

    @Test
    fun preservesExplicitlyBlankFieldsAcrossEdits() {
        val correction = requireNotNull(
            SongMetadataOverride.fromEdit(scannedSong, null, scannedSong.title, "  ", "")
        )
        val editedSong = correction.applyTo(scannedSong)
        assertEquals("未知歌手", editedSong.artist)
        assertEquals("未知专辑", editedSong.album)

        val nextCorrection = requireNotNull(
            SongMetadataOverride.fromEdit(
                scannedSong, correction, "New title", editedSong.artist, editedSong.album
            )
        )
        assertEquals(
            SongMetadataOverride(title = "New title", artist = "", album = ""),
            nextCorrection
        )
    }

    @Test
    fun removesOverridesWhenChangedBackToScannedValues() {
        val previous = SongMetadataOverride(title = "Corrected title", artist = "", album = null)

        assertNull(
            SongMetadataOverride.fromEdit(
                scannedSong, previous, scannedSong.title, scannedSong.artist, scannedSong.album
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankTitle() {
        SongMetadataOverride.fromEdit(scannedSong, null, "  ", "Artist", "Album")
    }
}
