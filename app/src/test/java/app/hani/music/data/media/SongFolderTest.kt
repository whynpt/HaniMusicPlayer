package app.hani.music.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongFolderTest {
    @Test
    fun findsImmediateParentOfNestedSong() {
        assertEquals(
            "primary:Music/现场演出/Disc 1",
            parentExternalStorageDocumentId("primary:Music/现场演出/Disc 1/01. 海边 & 雨.flac")
        )
    }

    @Test
    fun findsVolumeRootForSongStoredAtRoot() {
        assertEquals("ABCD-1234:", parentExternalStorageDocumentId("ABCD-1234:track.mp3"))
    }

    @Test
    fun preservesColonsInFolderNames() {
        assertEquals(
            "primary:Music/Live: 2026",
            parentExternalStorageDocumentId("primary:Music/Live: 2026/track.mp3")
        )
    }

    @Test
    fun rejectsMissingFileAndNonPathIds() {
        assertNull(parentExternalStorageDocumentId("primary:"))
        assertNull(parentExternalStorageDocumentId("primary:Music/"))
        assertNull(parentExternalStorageDocumentId("opaque-id"))
    }
}
