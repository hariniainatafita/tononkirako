package com.tonokira.voromahery.sync

import org.json.JSONArray
import org.json.JSONObject

data class ManifestSong(
    val id: String,
    val title: String,
    val artist: String,
    val lyricsFile: String,
    val instFile: String,
    val lyricsSha256: String,
    val instSha256: String,
    val sizeBytes: Long
)

data class ContentManifest(
    val schemaVersion: Int,
    val contentVersion: Int,
    val updatedAt: String,
    val songs: List<ManifestSong>
)

object ManifestParser {

    fun parse(jsonString: String): ContentManifest {
        val root = JSONObject(jsonString)
        val songsArray = root.optJSONArray("songs") ?: JSONArray()
        val songs = buildList {
            for (i in 0 until songsArray.length()) {
                val obj = songsArray.getJSONObject(i)
                add(
                    ManifestSong(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        artist = obj.optString("artist", "Tanora TEV"),
                        lyricsFile = obj.getString("lyrics_file"),
                        instFile = obj.getString("inst_file"),
                        lyricsSha256 = obj.optString("lyrics_sha256", ""),
                        instSha256 = obj.optString("inst_sha256", ""),
                        sizeBytes = obj.optLong("size_bytes", 0L)
                    )
                )
            }
        }
        return ContentManifest(
            schemaVersion = root.optInt("schema_version", 1),
            contentVersion = root.optInt("content_version", 1),
            updatedAt = root.optString("updated_at", ""),
            songs = songs
        )
    }

    fun toJson(manifest: ContentManifest): String {
        val songsArray = JSONArray()
        manifest.songs.forEach { song ->
            songsArray.put(
                JSONObject().apply {
                    put("id", song.id)
                    put("title", song.title)
                    put("artist", song.artist)
                    put("lyrics_file", song.lyricsFile)
                    put("inst_file", song.instFile)
                    put("lyrics_sha256", song.lyricsSha256)
                    put("inst_sha256", song.instSha256)
                    put("size_bytes", song.sizeBytes)
                }
            )
        }
        return JSONObject().apply {
            put("schema_version", manifest.schemaVersion)
            put("content_version", manifest.contentVersion)
            put("updated_at", manifest.updatedAt)
            put("songs", songsArray)
        }.toString(2)
    }
}
