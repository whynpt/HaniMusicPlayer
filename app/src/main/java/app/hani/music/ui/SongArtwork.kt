package app.hani.music.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.hani.music.domain.model.Song
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

internal class ArtworkLoader(context: Context) {
    private val appContext = context.applicationContext
    private val directory = File(appContext.cacheDir, "artwork")
    private val workers = Semaphore(2)
    private val missing = object : LruCache<String, Boolean>(1024) {}
    private val memory = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun load(song: Song): Bitmap? = withContext(Dispatchers.IO) {
        val key = MessageDigest.getInstance("SHA-256")
            .digest("${song.uri}|${song.dateModifiedSec}|${song.sizeBytes}".toByteArray())
            .joinToString("") { "%02x".format(it) }
        memory.get(key)?.let { return@withContext it }
        if (missing.get(key) == true) return@withContext null
        workers.withPermit {
            memory.get(key)?.let { return@withPermit it }
            if (missing.get(key) == true) return@withPermit null
            val cachedFile = File(directory, "$key.jpg")
            val bitmap = runCatching {
                if (cachedFile.isFile) BitmapFactory.decodeFile(cachedFile.path) else null
            }.getOrNull()
                ?: embeddedArtwork(song)
            if (bitmap == null) {
                missing.put(key, true)
            } else {
                memory.put(key, bitmap)
                if (!cachedFile.exists()) {
                    runCatching {
                        directory.mkdirs()
                        val temporary = File.createTempFile(key, ".tmp", directory)
                        try {
                            temporary.outputStream().use {
                                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it))
                            }
                            check(temporary.renameTo(cachedFile))
                        } finally {
                            temporary.delete()
                        }
                        trimDiskCache()
                    }
                }
            }
            bitmap
        }
    }

    private fun embeddedArtwork(song: Song): Bitmap? {
        val bytes = runCatching {
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(appContext, Uri.parse(song.uri))
                retriever.embeddedPicture
            }
        }.getOrNull()
        if (bytes != null) {
            val bitmap = decodeSampled(bytes)
            if (bitmap != null) return bitmap
        }
        return song.artworkUri?.let { artwork ->
            runCatching {
                appContext.contentResolver.openInputStream(Uri.parse(artwork))?.use { stream ->
                    decodeSampled(stream.readBytes())
                }
            }.getOrNull()
        }
    }

    private fun decodeSampled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 900) sample *= 2
        return BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }

    private fun trimDiskCache() {
        val files = directory.listFiles()?.filter { it.extension == "jpg" }?.sortedBy(File::lastModified).orEmpty()
        var bytes = files.sumOf(File::length)
        for (file in files) {
            if (bytes <= 64L * 1024 * 1024) break
            val size = file.length()
            if (file.delete()) bytes -= size
        }
    }
}

internal val LocalArtworkLoader = staticCompositionLocalOf<ArtworkLoader> {
    error("ArtworkLoader is not available")
}

@Composable
internal fun SongArtwork(song: Song, modifier: Modifier = Modifier) {
    val loader = LocalArtworkLoader.current
    val bitmap by produceState<Bitmap?>(null, song.uri, song.dateModifiedSec, song.sizeBytes, loader) {
        value = null
        value = loader.load(song)
    }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.clip(RoundedCornerShape(8.dp)).background(colors.inverseSurface),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = requireNotNull(bitmap).asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val radius = size.minDimension * 0.38f
                repeat(3) { index ->
                    drawCircle(
                        color = colors.inverseOnSurface.copy(alpha = 0.08f),
                        radius = radius * (1f - index * 0.15f),
                        center = center,
                        style = Stroke(size.minDimension * 0.012f)
                    )
                }
            }
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.3f).size(32.dp),
                tint = colors.inversePrimary
            )
        }
    }
}
