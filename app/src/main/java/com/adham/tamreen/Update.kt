package com.adham.tamreen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * Optional update check against the GitHub release channel. Nothing here runs on its own: the phone
 * only reaches the network when the button in Settings is pressed, and the downloaded APK is verified
 * against the published sha256 before the installer is offered.
 */
object Update {

    private const val REPO = "adhamelzamel1-hash/tamreen"
    private const val ASSET = "Tamreen-release.json"
    private const val MANIFEST_URL = "https://github.com/$REPO/releases/latest/download/$ASSET"

    data class Release(val code: Long, val name: String, val url: String, val sha: String, val notes: String)

    fun currentCode(ctx: Context): Long {
        val i = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) i.longVersionCode else @Suppress("DEPRECATION") i.versionCode.toLong()
    }

    fun currentName(ctx: Context): String =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"

    /** @return the newest published release, or a failure with an Arabic reason the screen can show */
    fun check(ctx: Context): Result<Release> = try {
        val text = get(MANIFEST_URL)
        val o = JSONObject(text)
        val url = o.optString("url")
        val apk = o.optString("apk")
        val link = when {
            url.startsWith("http") -> url
            apk.startsWith("http") -> apk
            apk.isNotEmpty() -> "https://github.com/$REPO/releases/download/v${o.optString("versionName")}/$apk"
            else -> ""
        }
        if (link.isEmpty()) Result.failure(Exception("ملف التحديث ناقص رابط التحميل"))
        else Result.success(
            Release(
                o.optLong("versionCode", 0L),
                o.optString("versionName", "?"),
                link,
                o.optString("sha256").lowercase(),
                o.optString("notes")
            )
        )
    } catch (e: Exception) {
        Result.failure(Exception(why(e)))
    }

    /** downloads into the cache and refuses a file whose hash does not match the published one */
    fun download(ctx: Context, r: Release, onProgress: (Int) -> Unit): Result<File> {
        val dir = File(ctx.cacheDir, "update").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "tamreen-${r.name}.apk")
        return try {
            val c = open(r.url)
            val total = c.contentLengthLong
            val md = java.security.MessageDigest.getInstance("SHA-256")
            val inp: java.io.InputStream = c.getInputStream()
            val sink: java.io.FileOutputStream = out.outputStream()
            try {
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    sink.write(buf, 0, n)
                    md.update(buf, 0, n)
                    done += n
                    if (total > 0) onProgress(((done * 100L) / total).toInt().coerceIn(0, 100))
                }
            } finally {
                runCatching { inp.close() }
                runCatching { sink.close() }
                c.disconnect()
            }
            val hex = md.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            if (r.sha.isNotEmpty() && hex != r.sha) {
                out.delete()
                Result.failure(Exception("الملف اللي نزل مش مطابق للنسخة المنشورة — اتشال"))
            } else Result.success(out)
        } catch (e: Exception) {
            out.delete()
            Result.failure(Exception(why(e)))
        }
    }

    /** true when the installer is allowed to open a file from this app */
    @Suppress("DEPRECATION")
    fun canInstall(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    fun install(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, "com.adham.tamreen.fileprovider", file)
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try { ctx.startActivity(i) } catch (e: Exception) {}
    }

    fun askInstallPermission(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {}
    }

    private fun get(u: String): String {
        val c = open(u)
        try {
            val cap = 256 * 1024
            val b = ByteArray(cap)
            var n = 0
            val inp: java.io.InputStream = c.getInputStream()
            while (n < cap) {
                val r = inp.read(b, n, cap - n)
                if (r <= 0) break
                n += r
            }
            inp.close()
            return String(b, 0, n, Charsets.UTF_8)
        } finally { c.disconnect() }
    }

    private fun open(u: String): HttpURLConnection {
        val c = (URL(u).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 12000
            readTimeout = 20000
            setRequestProperty("User-Agent", "tamreen-update")
            setRequestProperty("Accept", "application/json, application/octet-stream, */*")
        }
        val code = c.responseCode
        if (code in 300..399) {
            val loc = c.getHeaderField("Location")
            c.disconnect()
            if (loc.isNullOrEmpty()) throw Exception("اتجاهل الرابط")
            return open(loc)
        }
        if (code !in 200..299) {
            c.disconnect()
            throw Exception("رد السيرفر $code")
        }
        return c
    }

    private fun why(e: Exception): String = when {
        e is java.net.UnknownHostException -> "مفيش إنترنت دلوقتي"
        e is java.net.SocketTimeoutException -> "السيرفر ما ردش — جرّب تاني"
        e is java.io.IOException -> "مش قادر أوصل السيرفر"
        else -> e.message ?: "فشل"
    }
}
