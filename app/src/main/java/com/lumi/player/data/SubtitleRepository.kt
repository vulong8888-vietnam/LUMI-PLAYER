package com.lumi.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream

data class SubtitleResult(
    val name: String,
    val language: String,
    val author: String,
    val downloadUrl: String
)

/**
 * Tìm và tải phụ đề từ SubDL (https://subdl.com). Cần API key miễn phí của người dùng.
 * SubDL trả về tệp .zip; ở đây giải nén, đổi về UTF-8 và lưu vào bộ nhớ đệm của app.
 */
class SubtitleRepository(private val ctx: Context) {

    suspend fun search(apiKey: String, query: String, lang: String): List<SubtitleResult> =
        withContext(Dispatchers.IO) {
            val url = "https://api.subdl.com/api/v1/subtitles" +
                "?api_key=${enc(apiKey)}" +
                "&film_name=${enc(query)}" +
                "&languages=${enc(lang.uppercase())}"
            val root = JSONObject(httpGet(url).toString(Charsets.UTF_8))
            if (root.has("status") && !root.optBoolean("status", true)) {
                throw IOException(root.optString("error").ifBlank { "Không tìm thấy phụ đề" })
            }
            val arr = root.optJSONArray("subtitles") ?: return@withContext emptyList()
            val out = ArrayList<SubtitleResult>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val path = o.optString("url")
                if (path.isBlank()) continue
                val full = if (path.startsWith("http")) path
                else "https://dl.subdl.com" + (if (path.startsWith("/")) path else "/$path")
                val name = o.optString("release_name").ifBlank { o.optString("name") }.ifBlank { "Phụ đề ${i + 1}" }
                out.add(
                    SubtitleResult(
                        name = name,
                        language = o.optString("language").ifBlank { o.optString("lang") },
                        author = o.optString("author"),
                        downloadUrl = full
                    )
                )
            }
            out
        }

    /** Tải về, giải nén và trả về tệp phụ đề (UTF-8) trong bộ nhớ đệm. */
    suspend fun download(result: SubtitleResult, lang: String): File = withContext(Dispatchers.IO) {
        val bytes = httpGet(result.downloadUrl)
        val (ext, raw) = if (bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            extractFromZip(bytes)
        } else ".srt" to bytes

        val dir = File(ctx.cacheDir, "subs").apply { mkdirs() }
        val safe = result.name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60).ifBlank { "subtitle" }
        val file = File(dir, "$safe$ext")
        file.writeBytes(toUtf8(raw, lang))
        file
    }

    private fun extractFromZip(zip: ByteArray): Pair<String, ByteArray> {
        val wanted = listOf(".srt", ".vtt", ".ass", ".ssa")
        var best: Pair<String, ByteArray>? = null
        ZipInputStream(ByteArrayInputStream(zip)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                val lower = e.name.lowercase()
                val ext = wanted.firstOrNull { lower.endsWith(it) }
                if (!e.isDirectory && ext != null) {
                    val data = zis.readBytes()
                    val rank = wanted.indexOf(ext)
                    val currentRank = best?.let { wanted.indexOf(it.first) } ?: Int.MAX_VALUE
                    if (data.size <= MAX_SUB_BYTES && rank < currentRank) best = ext to data
                }
                e = zis.nextEntry
            }
        }
        return best ?: throw IOException("Gói tải về không chứa tệp phụ đề")
    }

    /** ExoPlayer đọc phụ đề dạng UTF-8; nhiều tệp cũ dùng bảng mã Windows nên cần đổi lại. */
    private fun toUtf8(input: ByteArray, lang: String): ByteArray {
        val b = input
        if (b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()) {
            return b.copyOfRange(3, b.size)
        }
        if (b.size >= 2 && b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte()) {
            return String(b, 2, b.size - 2, Charsets.UTF_16LE).toByteArray(Charsets.UTF_8)
        }
        if (b.size >= 2 && b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte()) {
            return String(b, 2, b.size - 2, Charsets.UTF_16BE).toByteArray(Charsets.UTF_8)
        }
        val strict = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            strict.decode(ByteBuffer.wrap(b))
            b
        } catch (_: CharacterCodingException) {
            val name = if (lang.equals("vi", true)) "windows-1258" else "windows-1252"
            val cs = runCatching { Charset.forName(name) }.getOrDefault(Charsets.ISO_8859_1)
            String(b, cs).toByteArray(Charsets.UTF_8)
        }
    }

    private fun httpGet(url: String): ByteArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("User-Agent", "LumiPlayer/1.0")
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            if (code in 200..299) return conn.inputStream.use { it.readBytes() }
            throw IOException(
                when (code) {
                    401, 403 -> "API key không hợp lệ hoặc đã hết lượt dùng (mã $code)"
                    404 -> "Không tìm thấy phụ đề (mã 404)"
                    429 -> "Gửi quá nhiều yêu cầu, hãy thử lại sau"
                    else -> "Lỗi máy chủ phụ đề (mã $code)"
                }
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private companion object {
        const val MAX_SUB_BYTES = 5 * 1024 * 1024
    }
}

/**
 * Biến tên tệp như "Inception.2010.1080p.BluRay.x264" thành "Inception" để tìm phụ đề.
 */
fun cleanTitleForSearch(raw: String): String {
    var t = raw.replace(Regex("\\.[A-Za-z0-9]{2,4}$"), "")
        .replace(Regex("[._]+"), " ")
        .replace(Regex("\\[[^\\]]*\\]|\\([^)]*\\)"), " ")
    val cut = Regex(
        "\\b(19|20)\\d{2}\\b|\\b(480|576|720|1080|1440|2160)[pi]\\b|\\b4K\\b|\\bUHD\\b|" +
            "\\b(WEB-?DL|WEBRip|BluRay|BDRip|BRRip|HDRip|DVDRip|HDTV|HDCAM|CAM|REMUX)\\b|" +
            "\\b[xXhH]\\.?26[45]\\b|\\bHEVC\\b|\\bS\\d{1,2}E\\d{1,3}\\b",
        RegexOption.IGNORE_CASE
    ).find(t)
    if (cut != null && cut.range.first > 2) t = t.substring(0, cut.range.first)
    return t.replace(Regex("\\s+"), " ").trim()
}
