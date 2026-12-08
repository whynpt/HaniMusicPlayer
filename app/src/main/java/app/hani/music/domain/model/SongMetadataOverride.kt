package app.hani.music.domain.model

internal data class SongMetadataOverride(
    val title: String?,
    val artist: String?,
    val album: String?
) {
    fun applyTo(scanned: Song): Song = scanned.copy(
        title = title ?: scanned.title,
        artist = artist?.ifEmpty { UnknownArtist } ?: scanned.artist,
        album = album?.ifEmpty { UnknownAlbum } ?: scanned.album
    )

    companion object {
        private const val UnknownArtist = "未知歌手"
        private const val UnknownAlbum = "未知专辑"

        fun fromEdit(
            scanned: Song,
            previous: SongMetadataOverride?,
            title: String,
            artist: String,
            album: String
        ): SongMetadataOverride? {
            require(title.isNotBlank())

            val correction = SongMetadataOverride(
                title = correctedField(title, scanned.title, previous?.title),
                artist = correctedField(artist, scanned.artist, previous?.artist, UnknownArtist),
                album = correctedField(album, scanned.album, previous?.album, UnknownAlbum)
            )
            return correction.takeUnless { it.title == null && it.artist == null && it.album == null }
        }

        private fun correctedField(
            input: String,
            scanned: String,
            previous: String?,
            emptyLabel: String = ""
        ): String? {
            val trimmed = input.trim()
            if (previous != null && trimmed == previous.ifEmpty { emptyLabel }) return previous
            return trimmed.takeUnless { it == scanned }
        }
    }
}
