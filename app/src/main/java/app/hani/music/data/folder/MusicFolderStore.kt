package app.hani.music.data.folder

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile

data class MusicFolder(
    val uri: String,
    val displayName: String
)

/**
 * Stores the directories selected through the system document-tree picker.
 *
 * The caller is responsible for taking the persistable read grant from the picker result before
 * calling [add]. Keeping only URI strings means a renamed directory gets its current display name
 * the next time [load] runs.
 */
class MusicFolderStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(
        PreferencesName,
        Context.MODE_PRIVATE
    )

    fun load(): List<MusicFolder> {
        return folderUris()
            .map(::folderFor)
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
    }

    fun add(uri: Uri): MusicFolder {
        require(DocumentsContract.isTreeUri(uri)) {
            "Music folders must be selected with a document-tree URI."
        }

        val uriString = uri.toString()
        val updatedUris = folderUris().toMutableSet().apply { add(uriString) }
        preferences.edit().putStringSet(FolderUrisKey, updatedUris).apply()

        return folderFor(uriString)
    }

    fun remove(uri: String): Boolean {
        val updatedUris = folderUris().toMutableSet()
        val removed = updatedUris.remove(uri)

        if (removed) {
            preferences.edit().putStringSet(FolderUrisKey, updatedUris).apply()
            runCatching {
                appContext.contentResolver.releasePersistableUriPermission(
                    Uri.parse(uri),
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }

        return removed
    }

    private fun folderUris(): Set<String> {
        return preferences.getStringSet(FolderUrisKey, emptySet())
            ?.toSet()
            .orEmpty()
    }

    private fun folderFor(uriString: String): MusicFolder {
        val uri = Uri.parse(uriString)
        val displayName = runCatching {
            DocumentFile.fromTreeUri(appContext, uri)?.name
        }.getOrNull()
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: fallbackDisplayName(uri)

        return MusicFolder(uri = uriString, displayName = displayName)
    }

    private fun fallbackDisplayName(uri: Uri): String {
        val treeDocumentId = runCatching {
            DocumentsContract.getTreeDocumentId(uri)
        }.getOrNull()

        return treeDocumentId
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')
            ?.takeIf(String::isNotBlank)
            ?: "已选择的文件夹"
    }

    private companion object {
        const val PreferencesName = "music_folders"
        const val FolderUrisKey = "tree_uris"
    }
}
