package com.tonokira.voromahery.admin

import android.util.Base64
import com.tonokira.voromahery.BuildConfig
import com.tonokira.voromahery.data.SongEntity
import com.tonokira.voromahery.sync.ContentManifest
import com.tonokira.voromahery.sync.ManifestParser
import com.tonokira.voromahery.sync.ManifestSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

data class PublishResult(
    val songId: String,
    val newContentVersion: Int
)

class AdminUploader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    private val apiBase = BuildConfig.GITHUB_API_BASE.trimEnd('/')
    private val repo = BuildConfig.GITHUB_REPO.trim('/')
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun publishSong(
        pat: String,
        title: String,
        artist: String,
        lyricsBytes: ByteArray,
        instBytes: ByteArray,
        onStep: (String) -> Unit
    ): Result<PublishResult> = withContext(Dispatchers.IO) {
        runCatching {
            val songId = "hira_" + UUID.randomUUID().toString().replace("-", "").take(10)
            val lyricsPath = "songs/$songId.txt"
            val instPath = "instrumentals/${songId}_inst.mp3"

            onStep("Computing SHA-256 checksums...")
            val lyricsSha = AdminAuth.sha256Hex(lyricsBytes)
            val instSha = AdminAuth.sha256Hex(instBytes)

            onStep("Uploading lyrics (.txt)...")
            putFile(
                pat = pat,
                repoPath = lyricsPath,
                bytes = lyricsBytes,
                message = "Add lyrics for $title ($songId)",
                existingSha = fetchExistingSha(pat, lyricsPath)
            )

            onStep("Uploading instrumental (.mp3)...")
            putFile(
                pat = pat,
                repoPath = instPath,
                bytes = instBytes,
                message = "Add instrumental for $title ($songId)",
                existingSha = fetchExistingSha(pat, instPath)
            )

            onStep("Fetching current manifest.json...")
            val (manifestSha, currentManifest) = fetchManifest(pat)

            val newVersion = currentManifest.contentVersion + 1
            val updatedSongs = currentManifest.songs + ManifestSong(
                id = songId,
                title = title.trim(),
                artist = artist.trim().ifEmpty { "Tanora TEV" },
                lyricsFile = lyricsPath,
                instFile = instPath,
                lyricsSha256 = lyricsSha,
                instSha256 = instSha,
                sizeBytes = (lyricsBytes.size + instBytes.size).toLong()
            )
            val updatedManifest = ContentManifest(
                schemaVersion = 1,
                contentVersion = newVersion,
                updatedAt = isoNow(),
                songs = updatedSongs
            )

            onStep("Publishing manifest v$newVersion...")
            putFile(
                pat = pat,
                repoPath = "manifest.json",
                bytes = ManifestParser.toJson(updatedManifest).toByteArray(Charsets.UTF_8),
                message = "Bump content_version to $newVersion ($title)",
                existingSha = manifestSha
            )

            PublishResult(songId = songId, newContentVersion = newVersion)
        }
    }

    suspend fun deleteSong(
        pat: String,
        song: SongEntity,
        onStep: (String) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val lyricsPath = "songs/${song.id}.txt"
            val instPath = "instrumentals/${song.id}_inst.mp3"

            onStep("Removing lyrics from GitHub...")
            fetchExistingSha(pat, lyricsPath)?.let { sha ->
                deleteFile(pat, lyricsPath, sha, "Delete lyrics for ${song.title} (${song.id})")
            }

            onStep("Removing instrumental from GitHub...")
            fetchExistingSha(pat, instPath)?.let { sha ->
                deleteFile(pat, instPath, sha, "Delete instrumental for ${song.title} (${song.id})")
            }

            onStep("Updating manifest.json...")
            val (manifestSha, currentManifest) = fetchManifest(pat)
            val newVersion = currentManifest.contentVersion + 1
            val remainingSongs = currentManifest.songs.filterNot { it.id == song.id }
            val updatedManifest = ContentManifest(
                schemaVersion = 1,
                contentVersion = newVersion,
                updatedAt = isoNow(),
                songs = remainingSongs
            )

            putFile(
                pat = pat,
                repoPath = "manifest.json",
                bytes = ManifestParser.toJson(updatedManifest).toByteArray(Charsets.UTF_8),
                message = "Delete ${song.title} and bump content_version to $newVersion",
                existingSha = manifestSha
            )
            newVersion
        }
    }

    private fun fetchExistingSha(pat: String, repoPath: String): String? {
        val request = Request.Builder()
            .url("$apiBase/repos/$repo/contents/$repoPath")
            .header("Authorization", "Bearer $pat")
            .header("Accept", "application/vnd.github+json")
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body?.string() ?: return@use null
            JSONObject(body).optString("sha").takeIf { it.isNotBlank() }
        }
    }

    private fun fetchManifest(pat: String): Pair<String?, ContentManifest> {
        val request = Request.Builder()
            .url("$apiBase/repos/$repo/contents/manifest.json")
            .header("Authorization", "Bearer $pat")
            .header("Accept", "application/vnd.github+json")
            .build()
        return client.newCall(request).execute().use { response ->
            if (response.code == 404) {
                return@use null to ContentManifest(1, 0, isoNow(), emptyList())
            }
            if (!response.isSuccessful) {
                error("Failed to fetch manifest.json (HTTP ${response.code})")
            }
            val json = JSONObject(response.body?.string() ?: error("Empty manifest response"))
            val sha = json.getString("sha")
            val encoded = json.getString("content").replace("\n", "")
            val decoded = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
            sha to ManifestParser.parse(decoded)
        }
    }

    private fun putFile(
        pat: String,
        repoPath: String,
        bytes: ByteArray,
        message: String,
        existingSha: String?
    ) {
        val payload = JSONObject().apply {
            put("message", message)
            put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
            if (!existingSha.isNullOrBlank()) {
                put("sha", existingSha)
            }
        }
        val request = Request.Builder()
            .url("$apiBase/repos/$repo/contents/$repoPath")
            .header("Authorization", "Bearer $pat")
            .header("Accept", "application/vnd.github+json")
            .put(payload.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val detail = response.body?.string().orEmpty().take(200)
                error("GitHub PUT $repoPath failed (${response.code}): $detail")
            }
        }
    }

    private fun deleteFile(
        pat: String,
        repoPath: String,
        sha: String,
        message: String
    ) {
        val payload = JSONObject().apply {
            put("message", message)
            put("sha", sha)
        }
        val request = Request.Builder()
            .url("$apiBase/repos/$repo/contents/$repoPath")
            .header("Authorization", "Bearer $pat")
            .header("Accept", "application/vnd.github+json")
            .delete(payload.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 404) {
                val detail = response.body?.string().orEmpty().take(200)
                error("GitHub DELETE $repoPath failed (${response.code}): $detail")
            }
        }
    }

    private fun isoNow(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }
}
