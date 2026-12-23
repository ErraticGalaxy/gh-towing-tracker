package com.ghtowing.tracker.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.ghtowing.tracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class UpdateInfo(
  val versionName: String,
  val apkUrl: String,
  val notes: String = "",
)

sealed interface UpdateUiState {
  data object Idle : UpdateUiState
  data object Checking : UpdateUiState
  data class Available(val info: UpdateInfo) : UpdateUiState
  data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateUiState
  data class UpToDate(val message: String) : UpdateUiState
  data class Error(val message: String) : UpdateUiState
}

class AppUpdater(context: Context) {
  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences("gh_tracker_prefs", Context.MODE_PRIVATE)
  private val json = Json { ignoreUnknownKeys = true }
  private val client = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .followRedirects(true)
    .build()

  fun getUpdateUrl(): String {
    val saved = prefs.getString(KEY_UPDATE_URL, "") ?: ""
    return saved.ifBlank { BuildConfig.UPDATE_URL.trim() }
  }

  fun saveUpdateUrl(url: String) {
    prefs.edit().putString(KEY_UPDATE_URL, url.trim()).apply()
  }

  /**
   * Supports either:
   * 1. GitHub Releases API URL: https://api.github.com/repos/<owner>/<repo>/releases/latest
   * 2. Custom JSON manifest: { "versionCode": 4, "versionName": "1.3", "apkUrl": "https://...", "notes": "..." }
   */
  suspend fun checkForUpdate(): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
    val url = getUpdateUrl()
    if (url.isBlank()) {
      return@withContext Result.failure(
        IllegalStateException("No Update URL configured yet. Set UPDATE_URL in local.properties or below.")
      )
    }

    runCatching {
      val req = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .header("User-Agent", "GHTowingTracker/${BuildConfig.VERSION_NAME}")
        .build()

      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) {
          error("Update server returned HTTP ${resp.code}")
        }
        val body = resp.body?.string().orEmpty()
        val obj = json.parseToJsonElement(body).jsonObject

        // Format 1: GitHub Releases API
        if (obj.containsKey("tag_name") && obj.containsKey("assets")) {
          val tag = obj["tag_name"]?.jsonPrimitive?.content.orEmpty().removePrefix("v").trim()
          val notes = obj["body"]?.jsonPrimitive?.content.orEmpty().trim()
          val apkAsset = obj["assets"]?.jsonArray
            ?.map { it.jsonObject }
            ?.firstOrNull { asset ->
              asset["name"]?.jsonPrimitive?.content.orEmpty().endsWith(".apk", ignoreCase = true)
            }
          val apkUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.content.orEmpty()
          if (apkUrl.isBlank()) error("Release found ($tag) but no .apk file is attached.")

          if (isNewerVersionName(tag, BuildConfig.VERSION_NAME)) {
            UpdateInfo(versionName = tag, apkUrl = apkUrl, notes = notes)
          } else {
            null
          }
        } else {
          // Format 2: Simple version.json manifest
          val remoteCode = obj["versionCode"]?.jsonPrimitive?.intOrNull ?: 0
          val remoteName = obj["versionName"]?.jsonPrimitive?.content.orEmpty()
          val apkUrl = obj["apkUrl"]?.jsonPrimitive?.content.orEmpty()
          val notes = obj["notes"]?.jsonPrimitive?.content.orEmpty()
          if (apkUrl.isBlank()) error("Update manifest is missing apkUrl.")

          val isNewer = if (remoteCode > 0) {
            remoteCode > BuildConfig.VERSION_CODE
          } else {
            isNewerVersionName(remoteName, BuildConfig.VERSION_NAME)
          }
          if (isNewer) {
            UpdateInfo(
              versionName = remoteName.ifBlank { "v$remoteCode" },
              apkUrl = apkUrl,
              notes = notes,
            )
          } else {
            null
          }
        }
      }
    }
  }

  suspend fun downloadAndInstall(
    info: UpdateInfo,
    onProgress: (Float) -> Unit,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
      val apkFile = File(updatesDir, "GH-Towing-Tracker-update.apk")

      val req = Request.Builder()
        .url(info.apkUrl)
        .header("User-Agent", "GHTowingTracker/${BuildConfig.VERSION_NAME}")
        .build()

      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
        val body = resp.body ?: error("Empty download response")
        val totalBytes = body.contentLength()

        body.byteStream().use { input ->
          apkFile.outputStream().use { output ->
            val buffer = ByteArray(8192)
            var downloaded = 0L
            var read = input.read(buffer)
            while (read != -1) {
              output.write(buffer, 0, read)
              downloaded += read
              if (totalBytes > 0) {
                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
              }
              read = input.read(buffer)
            }
          }
        }
      }

      onProgress(1f)
      val contentUri = FileProvider.getUriForFile(
        appContext,
        "${appContext.packageName}.fileprovider",
        apkFile,
      )
      val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      appContext.startActivity(installIntent)
    }
  }

  private fun isNewerVersionName(remote: String, current: String): Boolean {
    val rBase = remote.substringBefore("-")
    val cBase = current.substringBefore("-")
    val rParts = rBase.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    val cParts = cBase.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    val len = maxOf(rParts.size, cParts.size)
    for (i in 0 until len) {
      val r = rParts.getOrElse(i) { 0 }
      val c = cParts.getOrElse(i) { 0 }
      if (r != c) return r > c
    }
    // Same numeric version: final release (no "-alpha") is newer than pre-release
    return !remote.contains("-") && current.contains("-")
  }

  companion object {
    private const val KEY_UPDATE_URL = "ota_update_url"
  }
}
