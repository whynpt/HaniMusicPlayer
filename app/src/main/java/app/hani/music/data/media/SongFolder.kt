package app.hani.music.data.media

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.DocumentsContract

internal data class SongFolder(val uri: Uri, val displayPath: String?)

internal fun findSongFolder(context: Context, songUri: String): SongFolder? {
    val uri = Uri.parse(songUri)
    if (uri.scheme != ContentResolver.SCHEME_CONTENT || !DocumentsContract.isTreeUri(uri)) {
        return null
    }

    if (uri.authority == "com.android.externalstorage.documents") {
        val documentId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
        val parentId = parentExternalStorageDocumentId(documentId) ?: return null
        return SongFolder(
            uri = DocumentsContract.buildDocumentUriUsingTree(uri, parentId),
            displayPath = externalStoragePath(context, parentId)
        )
    }

    val resolver = context.contentResolver
    val path = runCatching { DocumentsContract.findDocumentPath(resolver, uri) }.getOrNull()
    val parentIds = path?.path?.dropLast(1).orEmpty()
    val parentId = parentIds.lastOrNull() ?: return null
    val displayPath = runCatching {
        parentIds.map { id ->
            resolver.query(
                DocumentsContract.buildDocumentUriUsingTree(uri, id),
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: return@runCatching null
        }.joinToString("/")
    }.getOrNull()

    return SongFolder(DocumentsContract.buildDocumentUriUsingTree(uri, parentId), displayPath)
}

internal fun parentExternalStorageDocumentId(documentId: String): String? {
    val separator = documentId.indexOf(':')
    if (separator <= 0) return null
    val path = documentId.substring(separator + 1)
    if (path.isEmpty() || path.endsWith('/')) return null
    return documentId.substring(0, separator + 1) + path.substringBeforeLast('/', "")
}

private fun externalStoragePath(context: Context, documentId: String): String {
    val volumeId = documentId.substringBefore(':')
    val relativePath = documentId.substringAfter(':')
    val volume = context.getSystemService(StorageManager::class.java)?.storageVolumes?.firstOrNull {
        if (volumeId == "primary") it.isPrimary else volumeId.equals(it.uuid, ignoreCase = true)
    }
    val root = volume?.directory?.path ?: volume?.getDescription(context) ?: volumeId
    return if (relativePath.isEmpty()) root else "$root/$relativePath"
}
