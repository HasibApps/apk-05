package com.hasib.guide.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import com.hasib.guide.service.PdfDownloadService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class PdfDownloadManager(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _progress = MutableStateFlow<Map<String, DownloadProgressInfo>>(emptyMap())
    val progress: StateFlow<Map<String, DownloadProgressInfo>> = _progress.asStateFlow()

    private val _events = MutableSharedFlow<DownloadEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<DownloadEvent> = _events.asSharedFlow()

    var onFileSizeDiscovered: ((link: String, sizeBytes: Long) -> Unit)? = null

    private val pdfDir: File
        get() = File(appContext.filesDir, "pdfs").apply { if (!exists()) mkdirs() }

    private val thumbDir: File
        get() = File(appContext.filesDir, "thumbs").apply { if (!exists()) mkdirs() }

    fun isLink(link: String): Boolean =
        link.startsWith("http://", ignoreCase = true) ||
            link.startsWith("https://", ignoreCase = true)

    fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun fileFor(link: String): File =
        File(pdfDir, GuideStore.sha256(link).take(16) + ".pdf")

    fun isOffline(link: String): Boolean =
        link.isNotBlank() && fileFor(link).let { it.exists() && it.length() > 4 }

    fun cachedPageCount(link: String): Int? {
        if (link.isBlank()) return null
        val file = fileFor(link)
        val countFile = File(thumbDir, "${file.name}.pages")
        return countFile.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull()
    }

    fun driveId(link: String): String? {
        if (!link.contains("drive.google.com", ignoreCase = true) &&
            !link.contains("drive.usercontent.google.com", ignoreCase = true) &&
            !link.contains("docs.google.com", ignoreCase = true)
        ) return null
        val match = Regex("/d/([\\w-]+)").find(link)
            ?: Regex("[?&]id=([\\w-]+)").find(link)
        return match?.groupValues?.getOrNull(1)
    }

    fun isDriveLink(link: String): Boolean = driveId(link) != null

    fun directDownloadUrl(link: String): String =
        driveId(link)?.let {
            "https://drive.usercontent.google.com/download?id=$it&export=download&confirm=t"
        } ?: link

    fun previewUrl(link: String): String =
        driveId(link)?.let { "https://drive.google.com/file/d/$it/preview" }
            ?: if (Uri.parse(link).path?.endsWith(".pdf", ignoreCase = true) == true) {
                "https://docs.google.com/gview?embedded=true&url=" + Uri.encode(link)
            } else {
                link
            }

    /**
     * Fetches title and file size from Google Drive (or direct PDF headers) without downloading the full PDF.
     */
    suspend fun fetchRemoteMeta(link: String): RemotePdfMeta? = withContext(Dispatchers.IO) {
        if (!isLink(link) || !isNetworkAvailable()) return@withContext null
        var discoveredTitle: String? = null
        var discoveredSize = 0L

        var conn: HttpURLConnection? = null
        try {
            conn = openHttpConnection(directDownloadUrl(link), readTimeoutMs = 15_000)
            if (conn.responseCode in 200..299) {
                val disposition = conn.getHeaderField("Content-Disposition")
                discoveredTitle = parseContentDispositionTitle(disposition)
                val cType = conn.contentType.orEmpty().lowercase(Locale.US)
                if (!cType.startsWith("text/html")) {
                    val len = conn.contentLengthLong
                    if (len > 0L) discoveredSize = len
                } else {
                    val html = readLimitedText(conn.inputStream, 64 * 1024)
                    if (discoveredTitle == null) {
                        discoveredTitle = parseDriveConfirmTitle(html)
                    }
                    if (discoveredSize == 0L) {
                        discoveredSize = parseDriveConfirmSize(html)
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            conn?.disconnect()
        }

        val id = driveId(link)
        if (discoveredTitle == null && id != null) {
            var viewConn: HttpURLConnection? = null
            try {
                viewConn = openHttpConnection(
                    "https://drive.google.com/file/d/$id/view",
                    readTimeoutMs = 15_000
                )
                if (viewConn.responseCode in 200..299) {
                    val html = readLimitedText(viewConn.inputStream, 128 * 1024)
                    discoveredTitle = parseDriveViewTitle(html)
                }
            } catch (_: Exception) {
            } finally {
                viewConn?.disconnect()
            }
        }

        if (discoveredTitle == null && id == null) {
            val seg = Uri.parse(link).lastPathSegment
            if (!seg.isNullOrBlank() && seg.endsWith(".pdf", ignoreCase = true)) {
                discoveredTitle = cleanPdfTitle(seg)
            }
        }

        if (discoveredSize > 0L) {
            onFileSizeDiscovered?.invoke(link, discoveredSize)
        }

        if (discoveredTitle == null && discoveredSize <= 0L) {
            null
        } else {
            RemotePdfMeta(title = discoveredTitle, sizeBytes = discoveredSize)
        }
    }

    /**
     * Enqueues a background download via Foreground Service so it persists even if the
     * bottom sheet is hidden or the user leaves the app.
     */
    fun download(link: String, title: String) {
        if (!isLink(link)) return
        if (_progress.value.containsKey(link)) return
        if (!isNetworkAvailable()) {
            _events.tryEmit(
                DownloadEvent(link = link, title = title, success = false, noInternet = true)
            )
            return
        }
        val intent = Intent(appContext, PdfDownloadService::class.java).apply {
            action = PdfDownloadService.ACTION_START
            putExtra(PdfDownloadService.EXTRA_LINK, link)
            putExtra(PdfDownloadService.EXTRA_TITLE, title)
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    fun cancelDownload(link: String) {
        activeJobs[link]?.cancel()
        val intent = Intent(appContext, PdfDownloadService::class.java).apply {
            action = PdfDownloadService.ACTION_CANCEL
            putExtra(PdfDownloadService.EXTRA_LINK, link)
        }
        try {
            appContext.startService(intent)
        } catch (_: Exception) {
        }
    }

    internal suspend fun performDownload(link: String, title: String): DownloadEvent {
        if (activeJobs.containsKey(link)) {
            return DownloadEvent(link = link, title = title, success = false)
        }
        _progress.update {
            it + (link to DownloadProgressInfo(link, title, -1, 0L, 0L))
        }
        val target = fileFor(link)
        val tmp = File(target.path + ".tmp")

        val job = scope.launch {
            var ok = false
            var cancelled = false
            var connection: HttpURLConnection? = null
            try {
                connection = openHttpConnection(directDownloadUrl(link), readTimeoutMs = 60_000)
                if (connection.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${connection.responseCode}")
                }
                // Handle Google Drive virus-scan HTML confirm page for large (>100MB) files
                if (connection.contentType.orEmpty().lowercase(Locale.US).startsWith("text/html") &&
                    isDriveLink(link)
                ) {
                    val html = readLimitedText(connection.inputStream, 64 * 1024)
                    connection.disconnect()
                    val confirmedUrl = parseDriveConfirmUrl(html)
                        ?: throw IllegalStateException("HTML response instead of PDF")
                    connection = openHttpConnection(confirmedUrl, readTimeoutMs = 60_000)
                    if (connection.responseCode !in 200..299) {
                        throw IllegalStateException("HTTP ${connection.responseCode}")
                    }
                }

                val total = connection.contentLengthLong.coerceAtLeast(0L)
                if (total > 0L) {
                    onFileSizeDiscovered?.invoke(link, total)
                }
                var done = 0L
                var lastUpdateMs = 0L
                var lastPct = -2
                connection.inputStream.use { input ->
                    tmp.outputStream().use { out ->
                        val buffer = ByteArray(16 * 1024)
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            done += read
                            val pct = if (total > 0L) {
                                ((done * 100) / total).toInt().coerceIn(0, 100)
                            } else {
                                -1
                            }
                            val now = System.currentTimeMillis()
                            if (pct != lastPct || now - lastUpdateMs > 250L) {
                                lastPct = pct
                                lastUpdateMs = now
                                _progress.update {
                                    it + (link to DownloadProgressInfo(link, title, pct, done, total))
                                }
                            }
                        }
                    }
                }
                if (!isActive) throw CancellationException("Cancelled")
                val head = ByteArray(4)
                val readHead = tmp.inputStream().use { it.read(head) }
                ok = readHead == 4 && String(head) == "%PDF" && tmp.renameTo(target)
                if (ok && target.length() > 0L) {
                    onFileSizeDiscovered?.invoke(link, target.length())
                }
            } catch (_: CancellationException) {
                cancelled = true
                ok = false
            } catch (_: Exception) {
                ok = false
            } finally {
                connection?.disconnect()
                if (!ok) tmp.delete()
                activeJobs.remove(link)
                _progress.update { it - link }
                _events.emit(
                    DownloadEvent(
                        link = link,
                        title = title,
                        success = ok,
                        cancelled = cancelled
                    )
                )
            }
        }

        activeJobs[link] = job
        job.join()
        val success = isOffline(link)
        return DownloadEvent(link = link, title = title, success = success)
    }

    fun deleteOffline(link: String) {
        if (link.isBlank()) return
        val f = fileFor(link)
        if (f.exists()) f.delete()
        File(thumbDir, "${f.name}.png").delete()
        File(thumbDir, "${f.name}.pages").delete()
    }

    /**
     * Loads the 1st-page PDF cover thumbnail.
     * - If downloaded offline, renders page 1 & pageCount via PdfRenderer.
     * - If not yet downloaded, returns cached cover or fetches page 1 preview from Google Drive.
     */
    suspend fun loadThumbnail(
        link: String,
        forceLocalRefresh: Boolean = false
    ): PdfThumbnailResult = withContext(Dispatchers.IO) {
        if (link.isBlank()) return@withContext PdfThumbnailResult(null, null)
        val file = fileFor(link)
        val png = File(thumbDir, "${file.name}.png")
        val countFile = File(thumbDir, "${file.name}.pages")

        if (file.exists() && file.length() > 4) {
            try {
                if (forceLocalRefresh || !png.exists() || !countFile.exists()) {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            val pageCount = renderer.pageCount
                            countFile.writeText(pageCount.toString())
                            if (pageCount > 0) {
                                renderer.openPage(0).use { page ->
                                    val width = 320
                                    val height = maxOf(1, (320f * page.height / page.width).toInt())
                                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                    bitmap.eraseColor(Color.WHITE)
                                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    png.outputStream().use { out ->
                                        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                                    }
                                }
                            }
                        }
                    }
                }
                val bitmap = BitmapFactory.decodeFile(png.path)
                val pages = countFile.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull()
                return@withContext PdfThumbnailResult(bitmap, pages)
            } catch (_: Exception) {
                return@withContext PdfThumbnailResult(null, null)
            }
        }

        // Not downloaded yet: use cached Drive thumbnail or fetch page 1 preview from Drive
        if (png.exists()) {
            val cached = BitmapFactory.decodeFile(png.path)
            if (cached != null) return@withContext PdfThumbnailResult(cached, null)
        }

        val id = driveId(link)
        if (id != null && isNetworkAvailable()) {
            val bitmap = fetchDriveThumbnailBitmap(id)
            if (bitmap != null) {
                try {
                    png.outputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                    }
                } catch (_: Exception) {
                }
                return@withContext PdfThumbnailResult(bitmap, null)
            }
        }
        PdfThumbnailResult(null, null)
    }

    private fun fetchDriveThumbnailBitmap(id: String): Bitmap? {
        val candidates = listOf(
            "https://drive.google.com/thumbnail?id=$id&sz=w600",
            "https://lh3.googleusercontent.com/d/$id=w600"
        )
        for (url in candidates) {
            var conn: HttpURLConnection? = null
            try {
                conn = openHttpConnection(url, readTimeoutMs = 12_000)
                if (conn.responseCode in 200..299 &&
                    conn.contentType.orEmpty().lowercase(Locale.US).startsWith("image/")
                ) {
                    val bytes = readLimitedBytes(conn.inputStream, 2 * 1024 * 1024)
                    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (decoded != null && decoded.width > 10 && decoded.height > 10) {
                        val canvasBitmap = Bitmap.createBitmap(
                            decoded.width,
                            decoded.height,
                            Bitmap.Config.ARGB_8888
                        )
                        val canvas = Canvas(canvasBitmap)
                        canvas.drawColor(Color.WHITE)
                        canvas.drawBitmap(decoded, 0f, 0f, null)
                        if (decoded != canvasBitmap) decoded.recycle()
                        return canvasBitmap
                    }
                }
            } catch (_: Exception) {
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }

    private fun openHttpConnection(url: String, readTimeoutMs: Int): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
        }

    private fun readLimitedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        input.use { stream ->
            while (total < maxBytes) {
                val read = stream.read(buf, 0, minOf(buf.size, maxBytes - total))
                if (read <= 0) break
                out.write(buf, 0, read)
                total += read
            }
        }
        return out.toByteArray()
    }

    private fun readLimitedText(input: InputStream, maxBytes: Int): String =
        String(readLimitedBytes(input, maxBytes), Charsets.UTF_8)

    private fun parseContentDispositionTitle(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val utf8Match = Regex("filename\\*\\s*=\\s*(?:UTF-8|utf-8)''([^;\\r\\n]+)").find(header)
        if (utf8Match != null) {
            val decoded = try {
                URLDecoder.decode(utf8Match.groupValues[1].trim('"', ' '), "UTF-8")
            } catch (_: Exception) {
                utf8Match.groupValues[1]
            }
            cleanPdfTitle(decoded)?.let { return it }
        }
        val plainMatch = Regex("filename\\s*=\\s*\"([^\"]+)\"|filename\\s*=\\s*([^;\\r\\n]+)")
            .find(header)
        val raw = plainMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            ?: plainMatch?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() }
            ?: return null
        return cleanPdfTitle(raw)
    }

    private fun parseDriveConfirmTitle(html: String): String? {
        val linkName = Regex("class=\"uc-name-size\"[^>]*>\\s*<a[^>]*>([^<]+)</a>")
            .find(html)?.groupValues?.getOrNull(1)
        if (linkName != null) {
            cleanPdfTitle(linkName)?.let { return it }
        }
        val anyPdf = Regex(">([^<>]{2,140}\\.pdf)<", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
        return anyPdf?.let { cleanPdfTitle(it) }
    }

    private fun parseDriveConfirmSize(html: String): Long {
        val match = Regex("\\(([0-9]+(?:\\.[0-9]+)?)\\s*([KMG])B?\\)", RegexOption.IGNORE_CASE)
            .find(html) ?: return 0L
        val num = match.groupValues[1].toDoubleOrNull() ?: return 0L
        val mult = when (match.groupValues[2].uppercase(Locale.US)) {
            "K" -> 1024.0
            "M" -> 1_048_576.0
            "G" -> 1_073_741_824.0
            else -> 1.0
        }
        return (num * mult).toLong()
    }

    private fun parseDriveConfirmUrl(html: String): String? {
        val actionMatch = Regex("<form[^>]*id=\"download-form\"[^>]*action=\"([^\"]+)\"")
            .find(html) ?: return null
        val actionUrl = unescapeHtml(actionMatch.groupValues[1])
        val params = Regex("<input[^>]*type=\"hidden\"[^>]*name=\"([^\"]+)\"[^>]*value=\"([^\"]*)\"")
            .findAll(html)
            .map { "${Uri.encode(it.groupValues[1])}=${Uri.encode(unescapeHtml(it.groupValues[2]))}" }
            .toList()
        if (params.isEmpty()) return null
        val sep = if (actionUrl.contains('?')) '&' else '?'
        return actionUrl + sep + params.joinToString("&")
    }

    private fun parseDriveViewTitle(html: String): String? {
        val og = Regex("<meta\\s+property=\"og:title\"\\s+content=\"([^\"]+)\"")
            .find(html)?.groupValues?.getOrNull(1)
        if (og != null) {
            cleanPdfTitle(og)?.let { return it }
        }
        val titleTag = Regex("<title>([^<]+)</title>", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
        return titleTag?.let { cleanPdfTitle(it) }
    }

    private fun cleanPdfTitle(raw: String): String? {
        var cleaned = unescapeHtml(raw).trim().trim('"')
        cleaned = cleaned.replace(Regex("\\s*-\\s*Google Drive$", RegexOption.IGNORE_CASE), "").trim()
        cleaned = cleaned.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "").trim()
        cleaned = cleaned.replace(Regex("\\s+"), " ")
        if (cleaned.isBlank() ||
            cleaned.equals("Google Drive", ignoreCase = true) ||
            cleaned.equals("download", ignoreCase = true)
        ) {
            return null
        }
        return cleaned
    }

    private fun unescapeHtml(input: String): String {
        var s = input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
        s = Regex("&#(\\d+);").replace(s) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
        return s
    }

    fun totalOfflineBytes(): Long =
        pdfDir.listFiles()?.filter { it.isFile && it.name.endsWith(".pdf") }?.sumOf { it.length() } ?: 0L

    fun clearThumbnailCache() {
        thumbDir.listFiles()?.forEach { it.delete() }
    }
}
