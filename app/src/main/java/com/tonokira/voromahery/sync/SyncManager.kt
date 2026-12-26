package com.tonokira.voromahery.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.tonokira.voromahery.BuildConfig
import com.tonokira.voromahery.data.Prefs
import com.tonokira.voromahery.data.SongDao
import com.tonokira.voromahery.data.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed class SyncResult {
    data object AlreadyUpToDate : SyncResult()
    data class Downloaded(val count: Int) : SyncResult()
    data object NoInternet : SyncResult()
    data class Failed(val reason: String) : SyncResult()
}

class SyncManager(
    private val context: Context,
    private val songDao: SongDao,
    private val prefs: Prefs
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val baseUrl: String = BuildConfig.CONTENT_BASE_URL.trimEnd('/')

    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        if (!hasNetworkConnection()) {
            return@withContext SyncResult.NoInternet
        }

        val localVersion = prefs.contentVersion
        val manifestBody = try {
            val request = Request.Builder()
                .url("$baseUrl/manifest.json")
                .header("Cache-Control", "no-cache")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext SyncResult.Failed("HTTP ${response.code}")
                }
                response.body?.string() ?: return@withContext SyncResult.Failed("Empty manifest")
            }
        } catch (e: IOException) {
            Log.w(TAG, "Manifest download failed", e)
            return@withContext SyncResult.NoInternet
        }

        val remoteManifest = runCatching { ManifestParser.parse(manifestBody) }
            .getOrElse { return@withContext SyncResult.Failed("Invalid manifest JSON") }

        if (remoteManifest.contentVersion <= localVersion) {
            prefs.lastSyncAt = System.currentTimeMillis()
            return@withContext SyncResult.AlreadyUpToDate
        }

        val existingIds = songDao.getAllIds().toSet()
        val songsDir = File(context.filesDir, "songs").apply { mkdirs() }
        val instDir = File(context.filesDir, "instrumentals").apply { mkdirs() }

        var downloadedCount = 0
        var skippedCount = 0

        for (entry in remoteManifest.songs) {
            if (entry.id in existingIds) continue

            val lyricsTarget = File(songsDir, "${entry.id}.txt")
            val instTarget = File(instDir, "${entry.id}_inst.mp3")
            val lyricsTmp = File(songsDir, "${entry.id}.txt.tmp")
            val instTmp = File(instDir, "${entry.id}_inst.mp3.tmp")

            val lyricsOk = downloadAndVerify(
                url = "$baseUrl/${entry.lyricsFile.trimStart('/')}",
                tempFile = lyricsTmp,
                finalFile = lyricsTarget,
                expectedSha256 = entry.lyricsSha256
            )

            val instOk = if (lyricsOk) {
                downloadAndVerify(
                    url = "$baseUrl/${entry.instFile.trimStart('/')}",
                    tempFile = instTmp,
                    finalFile = instTarget,
                    expectedSha256 = entry.instSha256
                )
            } else {
                false
            }

            if (lyricsOk && instOk) {
                songDao.upsert(
                    SongEntity(
                        id = entry.id,
                        title = entry.title,
                        artist = entry.artist,
                        lyricsPath = lyricsTarget.absolutePath,
                        instPath = instTarget.absolutePath,
                        lyricsSha256 = entry.lyricsSha256,
                        instSha256 = entry.instSha256,
                        dateAdded = System.currentTimeMillis(),
                        isFavorite = false,
                        isDownloaded = true
                    )
                )
                downloadedCount += 1
            } else {
                lyricsTmp.delete()
                instTmp.delete()
                skippedCount += 1
                Log.w(TAG, "Skipped song ${entry.id} due to download or checksum failure")
            }
        }

        // Remove local songs that were deleted from the remote manifest (guard against empty accidental manifest).
        if (remoteManifest.songs.isNotEmpty()) {
            val remoteIds = remoteManifest.songs.map { it.id }.toSet()
            val deletedIds = existingIds - remoteIds
            deletedIds.forEach { id ->
                File(songsDir, "$id.txt").delete()
                File(instDir, "${id}_inst.mp3").delete()
                songDao.delete(id)
            }
        }

        // Only advance local contentVersion when all new entries succeeded so skipped songs retry later.
        if (skippedCount == 0) {
            prefs.contentVersion = remoteManifest.contentVersion
        }
        prefs.lastSyncAt = System.currentTimeMillis()
        SyncResult.Downloaded(downloadedCount)
    }

    private fun downloadAndVerify(
        url: String,
        tempFile: File,
        finalFile: File,
        expectedSha256: String
    ): Boolean {
        return try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return false
                val body = response.body ?: return false
                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }

            if (expectedSha256.isNotBlank()) {
                val actual = sha256OfFile(tempFile)
                if (!actual.equals(expectedSha256, ignoreCase = true)) {
                    Log.e(TAG, "SHA-256 mismatch for $url: expected=$expectedSha256 actual=$actual")
                    tempFile.delete()
                    return false
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Download error for $url", e)
            tempFile.delete()
            false
        }
    }

    private fun hasNetworkConnection(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        private const val TAG = "SyncManager"

        fun sha256OfFile(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                var read = input.read(buffer)
                while (read != -1) {
                    digest.update(buffer, 0, read)
                    read = input.read(buffer)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
