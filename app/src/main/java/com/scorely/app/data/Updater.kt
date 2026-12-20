package com.scorely.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.scorely.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val tag: String, val build: Int, val assetUrl: String, val sizeBytes: Long, val notes: String)

/** Checks GitHub Releases for a newer build, downloads the APK and hands it to the system installer. */
object Updater {
    private const val REPO = "electrafrag/Scorely"

    private fun open(url: String, token: String, accept: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.connectTimeout = 10_000
        c.readTimeout = 30_000
        c.setRequestProperty("Accept", accept)
        c.setRequestProperty("User-Agent", "Scorely-App")
        if (token.isNotBlank()) c.setRequestProperty("Authorization", "Bearer ${token.trim()}")
        return c
    }

    /** Returns the newer release, or null when this build is up to date. */
    suspend fun check(token: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val c = open("https://api.github.com/repos/$REPO/releases/latest", token, "application/vnd.github+json")
        try {
            when (c.responseCode) {
                200 -> {}
                401 -> throw IOException("GitHub rejected the token. Check it in Profile → App updates.")
                403, 404 -> throw IOException(
                    if (token.isBlank()) "Can't see the releases because the repository is private. Add a GitHub token in Profile → App updates, or make the repository public."
                    else "The token can't read the releases. It needs read access to Contents on $REPO.",
                )
                else -> throw IOException("GitHub error ${c.responseCode}")
            }
            val o = JSONObject(c.inputStream.bufferedReader().readText())
            val tag = o.optString("tag_name")
            val build = tag.substringAfterLast('.').toIntOrNull() ?: return@withContext null
            if (build <= BuildConfig.BUILD_NUMBER) return@withContext null
            val assets = o.optJSONArray("assets") ?: return@withContext null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) {
                    return@withContext UpdateInfo(tag, build, a.optString("url"), a.optLong("size"), o.optString("body"))
                }
            }
            null
        } finally {
            c.disconnect()
        }
    }

    suspend fun download(ctx: Context, info: UpdateInfo, token: String, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "Scorely-${info.tag}.apk")
        // First hop goes to the GitHub API (with the token); it answers with a redirect to the file host.
        var c = open(info.assetUrl, token, "application/octet-stream")
        var hops = 0
        while (c.responseCode in 300..399 && hops < 5) {
            val next = c.getHeaderField("Location") ?: throw IOException("Bad redirect")
            c.disconnect()
            c = open(next, "", "application/octet-stream") // never send the token to the file host
            hops++
        }
        try {
            if (c.responseCode != 200) throw IOException("Download failed (${c.responseCode})")
            val total = c.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
            c.inputStream.use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        out
    }

    /** True when Android lets this app launch the installer; otherwise opens the permission screen. */
    fun install(ctx: Context, apk: File): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return false
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }
}
