package app.hani.music.domain.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueManagerTest {
    @Test
    fun createQueueFromListKeepsSourceItemsAndCurrentIndex() {
        val songs = listOf(
            QueueSong(id = "media:1", uri = "content://media/external/audio/media/1", title = "Intro"),
            QueueSong(id = "media:2", uri = "content://media/external/audio/media/2", title = "Golden Thread"),
            QueueSong(id = "media:3", uri = "content://media/external/audio/media/3", title = "Outro")
        )

        val queue = QueueManager.createQueue(
            source = QueueSource.Album,
            songs = songs,
            startSongId = "media:2"
        )

        assertEquals(QueueSource.Album, queue.source)
        assertEquals(3, queue.items.size)
        assertEquals(1, queue.currentIndex)
        assertEquals("media:2", queue.currentItem.id)
        assertEquals(PlayMode.Sequential, queue.playMode)
        assertTrue(queue.queueId.startsWith("album-"))
    }
}
