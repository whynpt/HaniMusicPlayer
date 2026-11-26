package app.hani.music.data.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import app.hani.music.domain.model.Song
import java.util.ArrayDeque
import java.util.Locale

data class FolderScanResult(
    val songs: List<Song>,
    val unavailableFolderUris: Set<String>,
    val unsupportedAudioFiles: List<UnsupportedAudioFile> = emptyList()
)

data class UnsupportedAudioFile(
    val uri: String,
    val name: String,
    val format: String
)

private enum class AudioKind {
    Ignore,
    Playable,
    Unsupported
}

private data class AudioClassification(
    val kind: AudioKind,
    val format: String? = null
)

private data class FileNameMetadata(
    val title: String,
    val artist: String,
    val trackNumber: Int?
)

/**
 * Scans audio files beneath document-tree URIs granted by the system folder picker.
 *
 * The scan intentionally indexes only containers ExoPlayer can play with the installed
 * Android platform decoders. Other audio containers (for example DSD/DSF) are surfaced as
 * unsupported instead of misleading the user with a normal, but unplayable, song row.
 */
class DocumentTreeAudioScanner(context: Context) {
    private val appContext = context.applicationContext

    fun scan(folderUris: Collection<String>): FolderScanResult {
        val songsById = linkedMapOf<String, Song>()
        val unavailableFolderUris = linkedSetOf<String>()
        val unsupportedByUri = linkedMapOf<String, UnsupportedAudioFile>()

        folderUris.distinct().forEach { folderUriString ->
            val folderUri = runCatching { Uri.parse(folderUriString) }.getOrNull()
            val root = try {
                folderUri?.let { DocumentFile.fromTreeUri(appContext, it) }
            } catch (_: Exception) {
                null
            }

            if (root == null || !root.isDirectory || !root.canRead()) {
                unavailableFolderUris += folderUriString
                return@forEach
            }

            val treeScan = try {
                scanTree(root)
            } catch (_: Exception) {
                unavailableFolderUris += folderUriString
                TreeScan()
            }

            treeScan.songs.forEach { song -> songsById.putIfAbsent(song.id, song) }
            treeScan.unsupported.forEach { file -> unsupportedByUri.putIfAbsent(file.uri, file) }
        }

        return FolderScanResult(
            songs = songsById.values.sortedWith(
                compareByDescending<Song> { it.dateModifiedSec }.thenBy { it.title.lowercase(Locale.ROOT) }
            ),
            unavailableFolderUris = unavailableFolderUris,
            unsupportedAudioFiles = unsupportedByUri.values.sortedBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    private fun scanTree(root: DocumentFile): TreeScan {
        val songs = mutableListOf<Song>()
        val unsupported = mutableListOf<UnsupportedAudioFile>()
        val directories = ArrayDeque<DocumentFile>().apply { addLast(root) }
        val visitedDirectories = mutableSetOf(root.uri.toString())

        while (directories.isNotEmpty()) {
            val directory = directories.removeFirst()

            directory.listFiles().forEach { document ->
                when {
                    document.isDirectory && visitedDirectories.add(document.uri.toString()) -> {
                        directories.addLast(document)
                    }

                    document.isFile -> {
                        val classification = classifyAudio(document)
                        when (classification.kind) {
                            AudioKind.Playable -> {
                                document.toSong()?.let(songs::add)
                            }

                            AudioKind.Unsupported -> {
                                unsupported += UnsupportedAudioFile(
                                    uri = document.uri.toString(),
                                    name = document.name?.trim().orEmpty().ifBlank { "未命名音频文件" },
                                    format = classification.format ?: "不支持的音频格式"
                                )
                            }

                            AudioKind.Ignore -> Unit
                        }
                    }
                }
            }
        }

        return TreeScan(songs = songs, unsupported = unsupported)
    }

    private fun classifyAudio(document: DocumentFile): AudioClassification {
        val extension = document.fileExtension()
        val mimeType = document.type?.lowercase(Locale.ROOT)
        val format = extension?.uppercase(Locale.ROOT)
            ?: mimeType?.removePrefix("audio/")?.uppercase(Locale.ROOT)

        return when {
            extension in UnsupportedExtensions || mimeType in UnsupportedMimeTypes -> {
                AudioClassification(AudioKind.Unsupported, format)
            }

            extension in PlayableExtensions || mimeType in PlayableMimeTypes -> {
                AudioClassification(AudioKind.Playable)
            }

            mimeType?.startsWith("audio/") == true -> {
                AudioClassification(AudioKind.Unsupported, format)
            }

            else -> AudioClassification(AudioKind.Ignore)
        }
    }

    private fun DocumentFile.toSong(): Song? {
        val displayName = name?.trim().orEmpty()
        if (displayName.isBlank()) return null

        val fallback = fallbackMetadata(displayName)
        val retriever = MediaMetadataRetriever()
        var title = fallback.title
        var artist = fallback.artist
        var album = "未知专辑"
        var durationMs = 0L
        var trackNumber = fallback.trackNumber
        var discNumber: Int? = null

        try {
            retriever.setDataSource(appContext, uri)
            title = retriever.metadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: title
            artist = retriever.metadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: retriever.metadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                ?: artist
            album = retriever.metadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: album
            durationMs = retriever.metadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: durationMs
            trackNumber = retriever.trackNumber() ?: trackNumber
            discNumber = retriever.metadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
                .toTrackNumberOrNull()
        } catch (_: Exception) {
            // A damaged tag must not hide an otherwise playable file. The filename fallback
            // remains visible and ExoPlayer will make the final decoder decision on play.
        } finally {
            runCatching { retriever.release() }
        }

        return Song(
            id = "document:$uri",
            uri = uri.toString(),
            title = title,
            artist = artist,
            album = album,
            albumId = null,
            durationMs = durationMs,
            sizeBytes = length().coerceAtLeast(0L),
            dateModifiedSec = (lastModified() / MillisecondsPerSecond).coerceAtLeast(0L),
            trackNumber = trackNumber,
            discNumber = discNumber,
            artworkUri = null
        )
    }

    private fun fallbackMetadata(displayName: String): FileNameMetadata {
        val stem = displayName.substringBeforeLast('.', missingDelimiterValue = displayName).trim()
        val numberedMatch = TrackPrefix.matchEntire(stem)
        val trackNumber = numberedMatch?.groupValues?.get(1)?.toIntOrNull()
        val withoutTrackPrefix = numberedMatch?.groupValues?.get(2)?.trim().orEmpty().ifBlank { stem }
        val artistMatch = ParenthesizedArtist.matchEntire(withoutTrackPrefix)
        val title = artistMatch?.groupValues?.get(1)?.trim().orEmpty().ifBlank { withoutTrackPrefix }
        val artist = artistMatch?.groupValues?.get(2)
            ?.trim()
            ?.replace(",", " · ")
            ?.takeIf(String::isNotBlank)
            ?: "未知歌手"

        return FileNameMetadata(
            title = title.ifBlank { "未知歌曲" },
            artist = artist,
            trackNumber = trackNumber
        )
    }

    private fun DocumentFile.fileExtension(): String? {
        return name
            ?.substringAfterLast('.', missingDelimiterValue = "")
            ?.lowercase(Locale.ROOT)
            ?.takeIf(String::isNotBlank)
    }

    private fun MediaMetadataRetriever.metadata(key: Int): String? {
        return extractMetadata(key)
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?.takeUnless { value ->
                value.equals("<unknown>", ignoreCase = true) ||
                    value.equals("unknown", ignoreCase = true)
            }
    }

    private fun MediaMetadataRetriever.trackNumber(): Int? {
        return metadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER).toTrackNumberOrNull()
    }

    private fun String?.toTrackNumberOrNull(): Int? {
        return this
            ?.substringBefore('/')
            ?.trim()
            ?.toIntOrNull()
    }

    private data class TreeScan(
        val songs: List<Song> = emptyList(),
        val unsupported: List<UnsupportedAudioFile> = emptyList()
    )

    private companion object {
        const val MillisecondsPerSecond = 1_000L

        val PlayableExtensions = setOf(
            "3ga",
            "3gp",
            "aac",
            "amr",
            "flac",
            "m4a",
            "m4b",
            "mp3",
            "oga",
            "ogg",
            "opus",
            "wav",
            "weba",
            "webm"
        )
        val PlayableMimeTypes = setOf(
            "audio/aac",
            "audio/amr",
            "audio/flac",
            "audio/mp4",
            "audio/mpeg",
            "audio/ogg",
            "audio/opus",
            "audio/wav",
            "audio/webm",
            "audio/x-wav"
        )
        val UnsupportedExtensions = setOf("ape", "dff", "dsf", "wma")
        val UnsupportedMimeTypes = setOf("audio/x-dff", "audio/x-dsf", "audio/x-ms-wma")
        val TrackPrefix = Regex("""^\s*(\d{1,3})[.、\-\s]+(.+?)\s*$""")
        val ParenthesizedArtist = Regex("""^\s*(.+?)\s*[（(]([^()（）]+)[）)]\s*$""")
    }
}
