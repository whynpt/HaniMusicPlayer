package app.hani.music.data.library

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import app.hani.music.domain.model.SongMetadataOverride

internal class SongMetadataStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    "song_metadata.db",
    null,
    1
) {
    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE song_metadata (song_id TEXT PRIMARY KEY NOT NULL, title TEXT, artist TEXT, album TEXT)"
        )
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Unsupported song metadata database upgrade from $oldVersion to $newVersion")
    }

    fun load(): Map<String, SongMetadataOverride> = buildMap {
        readableDatabase.query(
            "song_metadata", arrayOf("song_id", "title", "artist", "album"),
            null, null, null, null, null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                put(cursor.getString(0), SongMetadataOverride(
                    title = cursor.getString(1),
                    artist = cursor.getString(2),
                    album = cursor.getString(3)
                ))
            }
        }
    }

    fun save(songId: String, correction: SongMetadataOverride?) {
        if (correction == null) {
            writableDatabase.delete("song_metadata", "song_id = ?", arrayOf(songId))
        } else {
            val values = ContentValues().apply {
                put("song_id", songId)
                put("title", correction.title)
                put("artist", correction.artist)
                put("album", correction.album)
            }
            writableDatabase.replaceOrThrow("song_metadata", null, values)
        }
    }
}
