package com.hasib.guide

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** PDF ডাউনলোড ও অফলাইন ফাইল */
object Pdfs {
    /** চলমান ডাউনলোড: লিংক -> শতাংশ (-1 = সাইজ অজানা) */
    val running = HashMap<String, Int>()
    var onProgress: ((link: String) -> Unit)? = null
    var onFinish: ((link: String, ok: Boolean) -> Unit)? = null
    private val pool = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())

    fun isLink(l: String) = l.startsWith("http://", true) || l.startsWith("https://", true)
    fun file(c: Context, link: String) = File(File(c.filesDir, "pdfs").apply { mkdirs() }, Store.sha(link).take(16) + ".pdf")
    fun isOffline(c: Context, link: String) = link.isNotBlank() && file(c, link).exists()

    private fun driveId(l: String): String? {
        if (!l.contains("drive.google.com")) return null
        return (Regex("/d/([\\w-]+)").find(l) ?: Regex("[?&]id=([\\w-]+)").find(l))?.groupValues?.get(1)
    }
    private fun direct(l: String) = driveId(l)?.let { "https://drive.usercontent.google.com/download?id=$it&export=download&confirm=t" } ?: l
    /** অনলাইনে দেখার (iframe প্রিভিউ) লিংক */
    fun preview(l: String): String = driveId(l)?.let { "https://drive.google.com/file/d/$it/preview" }
        ?: if (Uri.parse(l).path?.endsWith(".pdf", true) == true) "https://docs.google.com/gview?embedded=true&url=" + Uri.encode(l) else l

    /** main thread থেকে ডাকতে হবে */
    fun download(c: Context, link: String) {
        if (!isLink(link) || link in running) return
        running[link] = -1
        val target = file(c.applicationContext, link)
        pool.execute {
            val tmp = File(target.path + ".tmp")
            var ok = false
            try {
                val con = URL(direct(link)).openConnection() as HttpURLConnection
                con.connectTimeout = 15000; con.readTimeout = 60000
                if (con.responseCode !in 200..299) throw Exception("http " + con.responseCode)
                val total = con.contentLength.toLong()
                var done = 0L; var last = -1
                con.inputStream.use { input -> tmp.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); done += n
                        if (total > 0) {
                            val p = (done * 100 / total).toInt()
                            if (p != last) { last = p; main.post { running[link] = p; onProgress?.invoke(link) } }
                        }
                    }
                } }
                val head = ByteArray(4); tmp.inputStream().use { it.read(head) }
                ok = String(head) == "%PDF" && tmp.renameTo(target)
            } catch (e: Exception) {
                ok = false
            }
            if (!ok) tmp.delete()
            main.post { running.remove(link); onFinish?.invoke(link, ok) }
        }
    }

    fun delete(c: Context, link: String) {
        val f = file(c, link); f.delete()
        File(c.filesDir, "thumbs/${f.name}.png").delete()
        File(c.filesDir, "thumbs/${f.name}.pages").delete()
    }
}
