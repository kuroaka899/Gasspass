package com.jelan.gaspass

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val notes: String,
    val sizeBytes: Long,
    val downloadUrl: String
)

/**
 * Cek update lewat GitHub Releases (release terbaru) lalu unduh APK-nya.
 * Repo harus public supaya bisa dibaca tanpa token.
 */
object Updater {

    const val GITHUB_OWNER = "Jelan"
    const val GITHUB_REPO = "Gaspass"

    private const val USER_AGENT = "Gaspass-Updater"

    /** Mengembalikan info update kalau ada versi lebih baru, selain itu null. */
    fun check(currentVersion: String): UpdateInfo? {
        val api = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        val conn = URL(api).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", USER_AGENT)
            if (conn.responseCode != 200) return null

            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(text)

            val tag = json.optString("tag_name", "")
            if (tag.isEmpty() || !isNewer(tag, currentVersion)) return null

            val assets = json.optJSONArray("assets") ?: return null
            var apk: JSONObject? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val name = a.optString("name", "")
                // Hanya APK release (ditandatangani key tetap, bisa dipakai untuk update)
                if (name.endsWith(".apk", ignoreCase = true) && name.contains("release", ignoreCase = true)) {
                    apk = a
                    break
                }
            }
            val asset = apk ?: return null
            val url = asset.optString("browser_download_url", "")
            if (url.isEmpty()) return null

            return UpdateInfo(
                version = tag.removePrefix("v").removePrefix("V"),
                notes = cleanNotes(json.optString("body", "")),
                sizeBytes = asset.optLong("size", 0L),
                downloadUrl = url
            )
        } finally {
            conn.disconnect()
        }
    }

    /** Unduh APK ke [dest]. onProgress dipanggil dengan persen 0..100, atau -1 jika ukuran tidak diketahui. */
    fun download(url: String, dest: File, onProgress: (Int) -> Unit) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 20000
            conn.readTimeout = 30000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", USER_AGENT)
            if (conn.responseCode !in 200..299) {
                throw java.io.IOException("HTTP ${conn.responseCode}")
            }

            val total = conn.contentLengthLong
            var done = 0L
            var lastPercent = -2
            val tmp = File(dest.parentFile, dest.name + ".part")

            conn.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val percent = if (total > 0) ((done * 100) / total).toInt() else -1
                        if (percent != lastPercent) {
                            lastPercent = percent
                            onProgress(percent)
                        }
                    }
                }
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) throw java.io.IOException("Gagal menyimpan file")
        } finally {
            conn.disconnect()
        }
    }

    // ------------------------------------------------------------------

    private fun isNewer(remote: String, local: String): Boolean {
        val r = parts(remote)
        val l = parts(local)
        val size = maxOf(r.size, l.size)
        for (i in 0 until size) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun parts(v: String): List<Int> =
        v.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }

    private fun cleanNotes(body: String): String {
        val cleaned = body
            .replace("\r", "")
            .lines()
            .joinToString("\n") { line ->
                line.trimEnd()
                    .replace(Regex("^#{1,6}\\s*"), "")
                    .replace(Regex("^[*-]\\s+"), "• ")
            }
            .replace("**", "")
            .replace("`", "")
            .trim()
        return if (cleaned.isEmpty()) "Perbaikan bug dan peningkatan performa." else cleaned
    }
}
