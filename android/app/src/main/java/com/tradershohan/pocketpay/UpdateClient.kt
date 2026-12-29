package com.tradershohan.pocketpay
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class Release(val version: String, val url: String)
/** Reads the public GitHub release and downloads its APK. Never touches Binance or account data. */
class UpdateClient(private val context: Context) {
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private fun open(start: String, accept: String): okhttp3.Response {
        var url = start
        repeat(4) {
            require(Updates.allowedDownload(url)) { "Update address is not a trusted GitHub address." }
            val response = http.newCall(Request.Builder().url(url).header("Accept", accept)
                .header("User-Agent", "PocketPay-Android").build()).execute()
            if (response.code !in 300..399) return response
            val next = response.header("Location"); response.close()
            url = next ?: error("Update redirect had no address.")
        }
        error("Too many update redirects.")
    }
    /** Returns the newer release, or null when this app is already the latest. */
    suspend fun newer(): Release? = withContext(Dispatchers.IO) {
        open(Updates.LATEST_URL, "application/vnd.github+json").use { r ->
            if (r.code == 404) return@withContext null
            require(r.isSuccessful) { "Update check failed (HTTP ${r.code})." }
            val d = JSONObject(r.body?.string().orEmpty())
            val version = d.optString("tag_name").removePrefix("v")
            if (!Updates.isNewer(version, BuildConfig.VERSION_NAME)) return@withContext null
            val assets = d.optJSONArray("assets")
            val wanted = Updates.assetName(version)
            for (i in 0 until (assets?.length() ?: 0)) {
                val a = assets!!.getJSONObject(i)
                if (a.optString("name") == wanted) return@withContext Release(version, a.getString("browser_download_url"))
            }
            error("Release v$version has no $wanted file yet.")
        }
    }
    suspend fun download(release: Release, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, Updates.assetName(release.version))
        open(release.url, "application/octet-stream").use { r ->
            require(r.isSuccessful) { "Update download failed (HTTP ${r.code})." }
            val body = r.body ?: error("Update download was empty.")
            val total = body.contentLength()
            body.byteStream().use { input -> file.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024); var done = 0L
                while (true) {
                    val count = input.read(buffer); if (count < 0) break
                    done += count
                    require(done <= 200L * 1024 * 1024) { "Update file is too large." }
                    output.write(buffer, 0, count)
                    if (total > 0) progress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            } }
        }
        val info = context.packageManager.getPackageArchiveInfo(file.path, 0)
        if (info?.packageName != context.packageName || info?.versionName != release.version) {
            file.delete(); error("Downloaded file is not PocketPay v${release.version}.")
        }
        file
    }
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()
    fun permissionIntent(): Intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    fun installIntent(file: File): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(FileProvider.getUriForFile(context, "${context.packageName}.files", file), "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
}
