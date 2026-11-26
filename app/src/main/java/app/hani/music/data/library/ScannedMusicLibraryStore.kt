package app.hani.music.data.library

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import androidx.documentfile.provider.DocumentFile
import app.hani.music.data.media.FolderScanResult
import app.hani.music.data.media.UnsupportedAudioFile
import app.hani.music.domain.model.Song
import java.io.DataInput
import java.io.DataInputStream
import java.io.DataOutput
import java.io.DataOutputStream
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Stores the most recent complete SAF folder scan in app-private storage.
 *
 * The cache is deliberately bound to the exact set of selected tree URIs. It is an index for
 * quick startup rather than a new source of truth: users can explicitly rescan to pick up files
 * added, removed, or renamed outside the app.
 */
class ScannedMusicLibraryStore(context: Context) {
    private val appContext = context.applicationContext
    private val cacheFile = AtomicFile(File(appContext.filesDir, CacheFileName))

    fun load(folderUris: Collection<String>): CachedLibraryLoad {
        val normalizedUris = normalizedFolderUris(folderUris)
        if (normalizedUris.isEmpty()) return CachedLibraryLoad.Missing
        if (!hasReadAccess(normalizedUris)) return CachedLibraryLoad.AccessRevoked

        val snapshot = runCatching {
            cacheFile.openRead().use { input ->
                ScannedMusicLibraryCodec.read(DataInputStream(input))
            }
        }.getOrNull() ?: return CachedLibraryLoad.Missing

        if (snapshot.folderUris != normalizedUris) return CachedLibraryLoad.Missing

        return CachedLibraryLoad.Hit(
            FolderScanResult(
                songs = snapshot.songs,
                unavailableFolderUris = emptySet(),
                unsupportedAudioFiles = snapshot.unsupportedAudioFiles
            )
        )
    }

    /**
     * Replaces the cache only after every currently selected folder was readable. This preserves
     * the last complete index when a provider is temporarily unavailable.
     */
    fun save(folderUris: Collection<String>, scanResult: FolderScanResult) {
        val normalizedUris = normalizedFolderUris(folderUris)
        if (normalizedUris.isEmpty() || scanResult.unavailableFolderUris.isNotEmpty()) return

        val output = cacheFile.startWrite()
        try {
            ScannedMusicLibraryCodec.write(
                ScannedMusicLibrarySnapshot(
                    folderUris = normalizedUris,
                    songs = scanResult.songs,
                    unsupportedAudioFiles = scanResult.unsupportedAudioFiles
                ),
                DataOutputStream(output)
            )
            output.flush()
            cacheFile.finishWrite(output)
        } catch (error: Throwable) {
            cacheFile.failWrite(output)
            throw error
        }
    }

    fun clear() {
        cacheFile.delete()
    }

    private fun hasReadAccess(folderUris: List<String>): Boolean {
        return folderUris.all { uriString ->
            runCatching {
                DocumentFile.fromTreeUri(appContext, Uri.parse(uriString))
                    ?.let { folder -> folder.isDirectory && folder.canRead() }
                    ?: false
            }.getOrDefault(false)
        }
    }

    private companion object {
        const val CacheFileName = "scanned_music_library.bin"
    }
}

sealed interface CachedLibraryLoad {
    data class Hit(val result: FolderScanResult) : CachedLibraryLoad

    data object Missing : CachedLibraryLoad

    data object AccessRevoked : CachedLibraryLoad
}

data class ScannedMusicLibrarySnapshot(
    val folderUris: List<String>,
    val songs: List<Song>,
    val unsupportedAudioFiles: List<UnsupportedAudioFile>
)

/** A small versioned binary codec so large music libraries do not live in SharedPreferences. */
object ScannedMusicLibraryCodec {
    fun write(snapshot: ScannedMusicLibrarySnapshot, output: DataOutput) {
        output.writeInt(Magic)
        output.writeInt(Version)
        writeCollection(snapshot.folderUris, output, ::writeString)
        writeCollection(snapshot.songs, output, ::writeSong)
        writeCollection(snapshot.unsupportedAudioFiles, output, ::writeUnsupportedAudioFile)
    }

    fun read(input: DataInput): ScannedMusicLibrarySnapshot {
        require(input.readInt() == Magic) { "Unrecognized music library cache." }
        require(input.readInt() == Version) { "Unsupported music library cache version." }

        return ScannedMusicLibrarySnapshot(
            folderUris = readCollection(input, ::readString),
            songs = readCollection(input, ::readSong),
            unsupportedAudioFiles = readCollection(input, ::readUnsupportedAudioFile)
        )
    }

    private fun <T> writeCollection(
        values: Collection<T>,
        output: DataOutput,
        writeValue: (T, DataOutput) -> Unit
    ) {
        require(values.size <= MaxCollectionSize) { "Music library cache is too large." }
        output.writeInt(values.size)
        values.forEach { value -> writeValue(value, output) }
    }

    private fun <T> readCollection(
        input: DataInput,
        readValue: (DataInput) -> T
    ): List<T> {
        val size = input.readInt()
        require(size in 0..MaxCollectionSize) { "Invalid music library cache size." }
        return List(size) { readValue(input) }
    }

    private fun writeSong(song: Song, output: DataOutput) {
        writeString(song.id, output)
        writeString(song.uri, output)
        writeString(song.title, output)
        writeString(song.artist, output)
        writeString(song.album, output)
        writeNullableLong(song.albumId, output)
        output.writeLong(song.durationMs)
        output.writeLong(song.sizeBytes)
        output.writeLong(song.dateModifiedSec)
        writeNullableInt(song.trackNumber, output)
        writeNullableInt(song.discNumber, output)
        writeNullableString(song.artworkUri, output)
        output.writeBoolean(song.isFavorite)
    }

    private fun readSong(input: DataInput): Song {
        return Song(
            id = readString(input),
            uri = readString(input),
            title = readString(input),
            artist = readString(input),
            album = readString(input),
            albumId = readNullableLong(input),
            durationMs = input.readLong(),
            sizeBytes = input.readLong(),
            dateModifiedSec = input.readLong(),
            trackNumber = readNullableInt(input),
            discNumber = readNullableInt(input),
            artworkUri = readNullableString(input),
            isFavorite = input.readBoolean()
        )
    }

    private fun writeUnsupportedAudioFile(file: UnsupportedAudioFile, output: DataOutput) {
        writeString(file.uri, output)
        writeString(file.name, output)
        writeString(file.format, output)
    }

    private fun readUnsupportedAudioFile(input: DataInput): UnsupportedAudioFile {
        return UnsupportedAudioFile(
            uri = readString(input),
            name = readString(input),
            format = readString(input)
        )
    }

    private fun writeString(value: String, output: DataOutput) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= MaxStringSizeBytes) { "Music library cache value is too large." }
        output.writeInt(bytes.size)
        output.write(bytes)
    }

    private fun readString(input: DataInput): String {
        val size = input.readInt()
        require(size in 0..MaxStringSizeBytes) { "Invalid music library cache value." }
        val bytes = ByteArray(size)
        input.readFully(bytes)
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun writeNullableString(value: String?, output: DataOutput) {
        output.writeBoolean(value != null)
        value?.let { writeString(it, output) }
    }

    private fun readNullableString(input: DataInput): String? {
        return if (input.readBoolean()) readString(input) else null
    }

    private fun writeNullableLong(value: Long?, output: DataOutput) {
        output.writeBoolean(value != null)
        value?.let(output::writeLong)
    }

    private fun readNullableLong(input: DataInput): Long? {
        return if (input.readBoolean()) input.readLong() else null
    }

    private fun writeNullableInt(value: Int?, output: DataOutput) {
        output.writeBoolean(value != null)
        value?.let(output::writeInt)
    }

    private fun readNullableInt(input: DataInput): Int? {
        return if (input.readBoolean()) input.readInt() else null
    }

    private const val Magic = 0x484D4C43 // HMLC
    private const val Version = 1
    private const val MaxCollectionSize = 100_000
    private const val MaxStringSizeBytes = 1_048_576
}

private fun normalizedFolderUris(folderUris: Collection<String>): List<String> {
    return folderUris.asSequence()
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()
        .sorted()
        .toList()
}
