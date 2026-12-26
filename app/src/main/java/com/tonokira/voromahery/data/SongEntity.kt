package com.tonokira.voromahery.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val lyricsPath: String,
    val instPath: String,
    val lyricsSha256: String,
    val instSha256: String,
    val dateAdded: Long,
    val isFavorite: Boolean = false,
    val isDownloaded: Boolean = true
)
