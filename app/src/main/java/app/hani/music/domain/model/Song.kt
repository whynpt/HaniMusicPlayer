package app.hani.music.domain.model

data class Song(
    /**
     * Stable identity across every library source. MediaStore songs use `media:<id>`
     * and documents selected through the Storage Access Framework use
     * `document:<uri>`.
     */
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long?,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateModifiedSec: Long,
    val trackNumber: Int?,
    val discNumber: Int?,
    val artworkUri: String?,
    val isFavorite: Boolean = false
)
