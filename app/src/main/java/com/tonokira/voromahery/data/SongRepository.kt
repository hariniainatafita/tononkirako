package com.tonokira.voromahery.data

import android.content.Context
import com.tonokira.voromahery.sync.ManifestParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException

class SongRepository(
    private val context: Context,
    private val songDao: SongDao,
    private val prefs: Prefs
) {
    fun observeAllSongs(): Flow<List<SongEntity>> = songDao.getAll()

    fun observeSong(id: String): Flow<SongEntity?> = songDao.observeById(id)

    fun observeFavorites(): Flow<List<SongEntity>> = songDao.getFavorites()

    fun searchSongs(query: String): Flow<List<SongEntity>> = songDao.search(query)

    suspend fun getSongById(id: String): SongEntity? = withContext(Dispatchers.IO) {
        songDao.getById(id)
    }

    suspend fun toggleFavorite(song: SongEntity) = withContext(Dispatchers.IO) {
        songDao.setFavorite(song.id, !song.isFavorite)
    }

    suspend fun readLyrics(song: SongEntity): String = withContext(Dispatchers.IO) {
        val file = File(song.lyricsPath)
        if (!file.exists()) return@withContext ""
        runCatching { file.readText(Charsets.UTF_8).trim() }.getOrDefault("")
    }

    /**
     * Copies bundled assets (manifest.json, songs/*.txt, instrumentals/*.mp3) into
     * internal storage exactly once when the Room database is empty.
     */
    suspend fun seedIfDatabaseEmpty() = withContext(Dispatchers.IO) {
        if (songDao.count() > 0) return@withContext

        val manifestJson = runCatching {
            context.assets.open("manifest.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrElse { return@withContext }

        val manifest = ManifestParser.parse(manifestJson)
        val songsDir = File(context.filesDir, "songs").apply { mkdirs() }
        val instDir = File(context.filesDir, "instrumentals").apply { mkdirs() }
        val now = System.currentTimeMillis()

        val entities = manifest.songs.mapIndexed { index, entry ->
            val targetLyrics = File(songsDir, "${entry.id}.txt")
            val targetInst = File(instDir, "${entry.id}_inst.mp3")

            copyAssetIfPresent(entry.lyricsFile, targetLyrics)
            copyAssetIfPresent(entry.instFile, targetInst)

            SongEntity(
                id = entry.id,
                title = entry.title,
                artist = entry.artist,
                lyricsPath = targetLyrics.absolutePath,
                instPath = targetInst.absolutePath,
                lyricsSha256 = entry.lyricsSha256,
                instSha256 = entry.instSha256,
                dateAdded = now - index * 1000L,
                isFavorite = false,
                isDownloaded = targetInst.exists()
            )
        }

        if (entities.isNotEmpty()) {
            songDao.upsertAll(entities)
            prefs.contentVersion = manifest.contentVersion
        }
    }

    fun clearTemporaryCache(): Long {
        val cacheDir = context.cacheDir
        val freedBytes = folderSize(cacheDir)
        cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        return freedBytes
    }

    fun getCacheSizeBytes(): Long = folderSize(context.cacheDir)

    fun getLibraryStorageBytes(): Long {
        return folderSize(File(context.filesDir, "songs")) +
            folderSize(File(context.filesDir, "instrumentals"))
    }

    private fun copyAssetIfPresent(assetPath: String, destination: File) {
        try {
            destination.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } catch (_: FileNotFoundException) {
            // Optional bundled file missing during development; continue seeding remaining items.
        }
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var size = 0L
        dir.walkTopDown().forEach { if (it.isFile) size += it.length() }
        return size
    }
}
