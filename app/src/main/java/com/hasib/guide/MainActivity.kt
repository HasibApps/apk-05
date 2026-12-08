package com.hasib.guide

import android.app.AlertDialog
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.*
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import org.json.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var page: LinearLayout
    private var subject: String? = null
    private var offline = false
    private var paper = 0
    private var chapter = 0
    private var guide = 0
    private var filter = 0 // 0 সব, 1 বাকি, 2 সম্পন্ন
    private var query = ""
    private var admin = false
    private var chapterX = 0
    private var buttonX = 0
    private var listBox: LinearLayout? = null
    private val percentViews = HashMap<String, TextView>()
    private val thumbs = Executors.newSingleThreadExecutor()

    private val exporter = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        u?.let {
            try { contentResolver.openOutputStream(it)?.use { o -> o.write(Store.root.toString(2).toByteArray()) }; toast("JSON ডাউনলোড হয়েছে") }
            catch (e: Exception) { toast("সেভ করা যায়নি") }
        } }
    private val importer = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u?.let {
            try { Store.import(contentResolver.openInputStream(it)!!.bufferedReader().readText()); chapter = 0; paper = 0; render(); toast("ইমপোর্ট হয়েছে") }
            catch (e: Exception) { toast("ভুল JSON ফাইল") }
        } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); setContentView(R.layout.activity_main)
        Store.init(filesDir)
        page = findViewById(R.id.page)
        b?.let {
            subject = it.getString("subject"); offline = it.getBoolean("offline")
            paper = it.getInt("paper"); chapter = it.getInt("chapter"); guide = it.getInt("guide")
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (offline) { offline = false; render() } else if (subject != null) { subject = null; render() } else finish() } })
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("subject", subject); out.putBoolean("offline", offline)
        out.putInt("paper", paper); out.putInt("chapter", chapter); out.putInt("guide", guide)
    }

    override fun onResume() {
        super.onResume()
        Pdfs.onProgress = { link -> percentViews[link]?.text = percent(link) }
        Pdfs.onFinish = { _, ok -> toast(if (ok) "ডাউনলোড সম্পন্ন ✓" else "ডাউনলোড ব্যর্থ। লিংকটি পাবলিক কিনা দেখুন"); refreshList() }
        render()
    }

    override fun onPause() { Pdfs.onProgress = null; Pdfs.onFinish = null; super.onPause() }
    override fun onDestroy() { thumbs.shutdown(); super.onDestroy() }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun bn(n: Int) = n.toString().map { if (it in '0'..'9') '০' + (it - '0') else it }.joinToString("")
    private fun percent(link: String) = Pdfs.running[link]?.let { if (it < 0) "…" else "${bn(it)}%" } ?: ""
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun lp(w: Int, h: Int, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply { setMargins(dp(l), dp(t), dp(r), dp(b)) }

    private fun render() {
        page.removeAllViews(); percentViews.clear(); listBox = null
        val s = subject
        if (offline) offlineView() else if (s == null) home() else subjectView(s)
    }

    private fun refreshList() {
        val box = listBox ?: return
        box.removeAllViews(); percentViews.clear()
        val s = subject
        if (offline) fillOffline(box) else if (s != null) fillList(box, s)
    }

    // ---------------- Home ----------------
    private fun home() {
        val header = row().apply { setPadding(dp(14), dp(8), dp(8), dp(8)); setBackgroundColor(Color.WHITE) }
        header.addView(icon(R.drawable.ic_chart, BLUE), lp(dp(30), dp(30)))
        header.addView(View(this).apply { setBackgroundColor(0x660B5ED7) }, lp(dp(1), dp(30), l = 10, r = 8))
        header.addView(label("বিষয়সমূহ (পছন্দের বিষয়ে ক্লিক করুন)", 14f, 0xFF0B1B4D.toInt(), true).apply { gravity = Gravity.CENTER }, lp(0, -2, 1f))
        header.addView(iconButton(R.drawable.ic_settings, BLUE, "সেটিংস") { }.apply {
            background = shape(Color.WHITE, 21, LINE); elevation = dp(3).toFloat(); setOnClickListener { settings(it) } })
        page.addView(header)

        val cards = listOf(
            Triple(R.drawable.ic_book, 0xFFFF2A3D, 0xFFC4001A),
            Triple(R.drawable.ic_globe, 0xFF1E9BFF, 0xFF0A47D1),
            Triple(R.drawable.ic_edit_note, 0xFFFFAA00, 0xFFF4511E),
            Triple(R.drawable.ic_chart, 0xFFA11BF5, 0xFF5B0DB5),
            Triple(R.drawable.ic_flask, 0xFF22D61B, 0xFF078A12),
            Triple(R.drawable.ic_dna, 0xFF12CFCB, 0xFF047C80),
            Triple(R.drawable.ic_math, 0xFF1C86F5, 0xFF0A3FBF))
        val body = column().apply { setPadding(dp(6), dp(8), dp(6), 0) }
        var line: LinearLayout? = null
        Store.subjects.forEachIndexed { i, s ->
            if (i % 2 == 0) line = row().also { body.addView(it) }
            val (res, light, dark) = cards[i]
            val card = SubjectCard(this, s, if (Store.paperCount(s) > 1) "১ম ও ২য় পত্র" else "মূল কোর্স", res, light.toInt(), dark.toInt())
            card.setOnClickListener { subject = s; paper = 0; chapter = 0; guide = 0; filter = 0; query = ""; chapterX = 0; buttonX = 0; render() }
            line!!.addView(card, lp(0, -2, 1f, l = 5, t = 5, r = 5, b = 5))
        }
        line!!.addView(BooksArt(this), lp(0, -2, 1f, l = 5, t = 5, r = 5, b = 5))
        body.addView(label("© 2026 HSC 26 · The App Create By Hasib Bro · 01831410991", 11f, MUTED, false).apply { gravity = Gravity.CENTER }, lp(-1, -2, t = 12, b = 6))
        page.addView(ScrollView(this).apply { addView(body) }, lp(-1, 0, 1f))
        page.addView(WaveFooter(this), lp(-1, dp(34)))
    }

    // ---------------- বিষয়ের পাতা ----------------
    private fun topBar(title: String, back: () -> Unit): LinearLayout {
        val bar = row().apply { setPadding(dp(6), dp(8), dp(10), dp(4)); setBackgroundColor(Color.WHITE) }
        bar.addView(iconButton(R.drawable.ic_back, INK, "পিছনে", back))
        bar.addView(label(title, 19f, INK, true), lp(0, -2, 1f, l = 6))
        return bar
    }

    private fun subjectView(s: String) {
        val papers = Store.paperCount(s)
        paper = paper.coerceIn(0, papers - 1)
        val chapters = Store.chapters(s, paper)
        chapter = chapter.coerceIn(0, maxOf(0, chapters.length() - 1))

        val bar = topBar(s) { subject = null; render() }
        bar.addView(label("📝 নোটস", 12f, GREEN, true).apply {
            background = shape(Color.WHITE, 18, GREEN); setPadding(dp(12), dp(7), dp(12), dp(7)); setOnClickListener { notes(s) } })
        page.addView(bar)

        if (papers > 1) {
            val tabs = row().apply { setBackgroundColor(Color.WHITE); setPadding(dp(14), 0, 0, 0) }
            listOf("প্রথম পত্র", "দ্বিতীয় পত্র").forEachIndexed { i, n ->
                val tab = column()
                tab.addView(label(n, 14f, GREEN, i == paper).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10)) }, lp(-1, -2))
                tab.addView(View(this).apply { setBackgroundColor(if (i == paper) GREEN else LINE) }, lp(-1, dp(3)))
                tab.setOnClickListener { paper = i; chapter = 0; chapterX = 0; render() }
                tabs.addView(tab, lp(dp(110), -2))
            }
            page.addView(tabs)
        }

        // অধ্যায় চিপ
        val chips = row().apply { setPadding(dp(12), dp(8), dp(12), dp(4)) }
        for (i in 0 until chapters.length()) {
            val on = i == chapter
            val chip = label(chapters.getJSONObject(i).getString("name"), 13f, if (on) Color.WHITE else MUTED, on).apply {
                setPadding(dp(16), dp(10), dp(16), dp(10))
                background = if (on) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF0284C7.toInt(), 0xFF0369A1.toInt())).apply { cornerRadius = dp(20).toFloat() }
                    else shape(0xFFF1F5F9.toInt(), 20, LINE)
            }
            val halo = FrameLayout(this).apply {
                setPadding(dp(3), dp(3), dp(3), dp(3))
                if (on) background = shape(0xFFE0F2FE.toInt(), 23, 0xFF7DD3FC.toInt(), 2)
                addView(chip)
                setOnClickListener { chapterX = (parent.parent as View).scrollX; chapter = i; render() }
            }
            chip.setOnClickListener { halo.performClick() }
            chips.addView(halo, lp(-2, -2, r = 6))
        }
        page.addView(scroller(chips, chapterX))

        // ৩টি গাইড বাটন + রেফারেন্স app-এর অ্যাডমিন বাটন
        val buttons = row().apply { setPadding(dp(12), dp(4), dp(12), dp(6)) }
        val names = Store.subject(s).getJSONArray("guides")
        val styles = listOf(0xFF2563EB to R.drawable.ic_link, 0xFF0284C7 to R.drawable.ic_doc, 0xFF8B5CF6 to R.drawable.ic_edit_note)
        styles.forEachIndexed { i, (color, res) ->
            val b = pill(names.getString(i), res, Color.WHITE, shape(color.toInt(), 18, if (i == guide) INK else 0, 2))
            b.alpha = if (i == guide) 1f else 0.65f
            b.setOnClickListener { buttonX = (buttons.parent as View).scrollX; guide = i; render() }
            b.setOnLongClickListener { protect { ask("বাটনের নাম পরিবর্তন", names.getString(i)) { names.put(i, it); Store.save(); render() } }; true }
            buttons.addView(b, lp(-2, dp(40), r = 8))
        }
        fun tool(text: String, color: Int, action: () -> Unit) {
            val b = pill(if (admin) text else "$text 🔒", 0, color, shape(Color.WHITE, 18, LINE))
            b.setOnClickListener { buttonX = (buttons.parent as View).scrollX; protect(action) }
            buttons.addView(b, lp(-2, dp(40), r = 8))
        }
        val current = chapters.optJSONObject(chapter)
        if (current != null) {
            tool("＋ PDF", GREEN) { editPdf(s, null) }
            tool("স্মার্ট লিংক ম্যাপিং", BLUE) { mapLinks(s) }
            tool("টাইটেল ম্যাপিং", 0xFF8B5CF6.toInt()) { mapTitles(s) }
        }
        tool("＋ নতুন অধ্যায়", GREEN) { ask("নতুন অধ্যায়ের নাম", "") { chapters.put(Store.newChapter(it)); chapter = chapters.length() - 1; Store.save(); render() } }
        if (current != null) {
            tool("নাম পরিবর্তন", INK) { ask("অধ্যায়ের নাম পরিবর্তন", current.getString("name")) { current.put("name", it); Store.save(); render() } }
            tool("অধ্যায় মুছুন", RED) { confirm("\"${current.getString("name")}\" অধ্যায় ও এর সব PDF মুছে ফেলবেন?") {
                val links = (0..2).flatMap { g -> links(current.getJSONArray("g").getJSONArray(g)) }
                chapters.remove(chapter); chapter = maxOf(0, chapter - 1); Store.save(); cleanup(links); render() } }
        }
        page.addView(scroller(buttons, buttonX))

        // সার্চ
        val search = EditText(this).apply {
            hint = "🔍 PDF খুঁজুন..."; textSize = 13f; setSingleLine(); setText(query); setTextColor(INK); setHintTextColor(MUTED)
            background = shape(Color.WHITE, 14, LINE); setPadding(dp(14), dp(10), dp(14), dp(10)) }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(t: Editable?) { query = t.toString(); refreshList() }
        })
        page.addView(search, lp(-1, -2, l = 14, r = 14))

        val box = column().apply { setPadding(dp(12), dp(4), dp(12), dp(16)) }
        listBox = box
        page.addView(ScrollView(this).apply { addView(box) }, lp(-1, 0, 1f))
        fillList(box, s)
    }

    private fun scroller(child: View, x: Int) = HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false; addView(child); post { scrollTo(x, 0) } }

    private fun pill(text: String, res: Int, color: Int, bg: GradientDrawable) = label(text, 13f, color, true).apply {
        gravity = Gravity.CENTER; background = bg; setPadding(dp(16), 0, dp(16), 0)
        if (res != 0) {
            val d = getDrawable(res)!!.mutate(); d.setTint(color); d.setBounds(0, 0, dp(18), dp(18))
            setCompoundDrawables(d, null, null, null); compoundDrawablePadding = dp(6)
        }
    }

    private fun items(s: String): JSONArray? = Store.chapters(s, paper).optJSONObject(chapter)?.getJSONArray("g")?.getJSONArray(guide)
    private fun links(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it).optString("l") }.filter { it.isNotBlank() }

    private fun fillList(box: LinearLayout, s: String) {
        val arr = items(s) ?: JSONArray()
        val all = (0 until arr.length()).map { arr.getJSONObject(it) }
        val done = all.count { it.optBoolean("done") }

        val chips = row()
        listOf("সব (${bn(all.size)})", "বাকি (${bn(all.size - done)})", "সম্পন্ন (${bn(done)})").forEachIndexed { i, t ->
            val color = if (i == 1) AMBER else GREEN
            chips.addView(label(t, 12f, if (filter == i) color else MUTED, filter == i).apply {
                background = shape(if (filter == i) (color and 0x00FFFFFF) or 0x22000000 else Color.WHITE, 10, LINE)
                setPadding(dp(12), dp(7), dp(12), dp(7)); setOnClickListener { filter = i; refreshList() } }, lp(-2, -2, r = 8))
        }
        chips.addView(View(this), lp(0, 1, 1f))
        if (all.isNotEmpty()) chips.addView(label("🗑 মুছুন", 12f, RED, true).apply {
            background = shape(Color.WHITE, 12, LINE); setPadding(dp(10), dp(7), dp(10), dp(7))
            setOnClickListener { protect { confirm("এই তালিকার সব (${bn(arr.length())}টি) PDF মুছে ফেলবেন?") {
                val old = links(arr); while (arr.length() > 0) arr.remove(0); Store.save(); cleanup(old); render() } } } })
        box.addView(chips, lp(-1, -2, t = 4, b = 6))

        val shown = all.indices.filter { i ->
            val o = all[i]
            (filter == 0 || (filter == 2) == o.optBoolean("done")) && o.getString("t").contains(query.trim(), true)
        }
        if (shown.isEmpty()) box.addView(label(if (all.isEmpty()) "এখনো কোনো PDF যোগ করা হয়নি।" else "কোনো PDF পাওয়া যায়নি।", 13f, MUTED, false)
            .apply { gravity = Gravity.CENTER; setPadding(0, dp(40), 0, 0) }, lp(-1, -2))
        for (i in shown) {
            val o = all[i]
            box.addView(pdfCard(o, null) { v -> pdfMenu(v, s, arr, i) }, lp(-1, -2, t = 5, b = 5))
        }
    }

    /** থাম্বনেইল | টাইটেল + তথ্য | ⋮ | ডাউনলোড আইকন (সবার ডানে) */
    private fun pdfCard(o: JSONObject, where: String?, menu: (View) -> Unit): View {
        val title = o.getString("t"); val link = o.optString("l")
        val saved = Pdfs.isOffline(this, link)
        val card = row().apply {
            background = shape(if (saved) 0xFFECFDF5.toInt() else Color.WHITE, 16, if (saved) 0xFFD1E7E0.toInt() else LINE)
            setPadding(dp(10), dp(10), dp(6), dp(10)) }

        val thumb = ImageView(this).apply {
            background = shape(Color.WHITE, 10, 0xFFFECACA.toInt()); setPadding(dp(2), dp(2), dp(2), dp(2))
            scaleType = ImageView.ScaleType.CENTER_INSIDE; setImageResource(R.drawable.ic_doc); setColorFilter(0xFFFCA5A5.toInt()) }
        card.addView(thumb, lp(dp(52), dp(52)))

        val texts = column()
        val prefix = (if (o.optBoolean("done")) "✓ " else "") + (if (o.optBoolean("fav")) "❤️ " else "")
        texts.addView(label(prefix + title, 15f, INK, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
        val info = label(when {
            saved -> offlineInfo(link)
            !Pdfs.isLink(link) -> "লিংক সেট করা নেই"
            else -> "অনলাইনে দেখতে ট্যাপ করুন"
        }, 12f, if (saved) 0xFF059669.toInt() else MUTED, false)
        texts.addView(info)
        if (where != null) texts.addView(label(where, 11f, MUTED, false))
        card.addView(texts, lp(0, -2, 1f, l = 12))
        if (saved) thumbnail(Pdfs.file(this, link), thumb, info)

        card.addView(label("⋮", 20f, MUTED, true).apply { gravity = Gravity.CENTER; contentDescription = "আরও"; setOnClickListener { menu(it) } }, lp(dp(28), dp(42)))

        when {
            saved -> card.addView(icon(R.drawable.ic_check_circle, GREEN).apply { contentDescription = "ডাউনলোড করা আছে"; setPadding(dp(6), dp(6), dp(6), dp(6)) }, lp(dp(42), dp(42)))
            link in Pdfs.running -> {
                val p = label(percent(link), 12f, BLUE, true).apply { gravity = Gravity.CENTER }
                percentViews[link] = p; card.addView(p, lp(dp(42), dp(42)))
            }
            else -> card.addView(iconButton(R.drawable.ic_download, if (Pdfs.isLink(link)) BLUE else LINE, "ডাউনলোড") {
                if (Pdfs.isLink(link)) { Pdfs.download(this, link); refreshList() } else toast("লিংক সেট করা নেই") })
        }
        card.setOnClickListener { open(title, link) }
        return card
    }

    // ডাউনলোড থাকলে অফলাইন ভিউয়ার, না থাকলে অনলাইন প্রিভিউ
    private fun open(title: String, link: String) {
        if (Pdfs.isOffline(this, link))
            startActivity(Intent(this, PdfActivity::class.java).putExtra("path", Pdfs.file(this, link).path).putExtra("title", title))
        else if (Pdfs.isLink(link))
            startActivity(Intent(this, OnlinePdfActivity::class.java).putExtra("link", link).putExtra("title", title))
        else toast("লিংক সেট করা নেই")
    }

    private fun offlineInfo(link: String): String {
        val f = Pdfs.file(this, link)
        val date = SimpleDateFormat("MMM dd", Locale.US).format(Date(f.lastModified()))
        return "অফলাইন রেডি • $date • " + String.format(Locale.US, "%.2f MB", f.length() / 1048576.0)
    }

    // প্রথম পৃষ্ঠার থাম্বনেইল ও পৃষ্ঠা সংখ্যা
    private fun thumbnail(f: File, iv: ImageView, info: TextView) {
        val dir = File(filesDir, "thumbs").apply { mkdirs() }
        val png = File(dir, f.name + ".png"); val count = File(dir, f.name + ".pages")
        thumbs.execute {
            try {
                if (!png.exists() || !count.exists()) ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { r ->
                        count.writeText(r.pageCount.toString())
                        r.openPage(0).use { p ->
                            val b = Bitmap.createBitmap(160, maxOf(1, (160f * p.height / p.width).toInt()), Bitmap.Config.ARGB_8888)
                            b.eraseColor(Color.WHITE); p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            png.outputStream().use { o -> b.compress(Bitmap.CompressFormat.PNG, 90, o) } } } }
                val bm = BitmapFactory.decodeFile(png.path)
                val pages = count.readText().toInt()
                runOnUiThread {
                    iv.clearColorFilter(); iv.scaleType = ImageView.ScaleType.CENTER_CROP; iv.setImageBitmap(bm)
                    info.text = "${info.text} (${bn(pages)} পৃষ্ঠা)" }
            } catch (e: Exception) { }
        }
    }

    private fun pdfMenu(v: View, s: String, arr: JSONArray, i: Int) = PopupMenu(this, v).apply {
        val o = arr.getJSONObject(i); val link = o.optString("l")
        menu.add(0, 1, 0, if (o.optBoolean("done")) "বাকি হিসেবে চিহ্নিত করুন" else "সম্পন্ন হিসেবে চিহ্নিত করুন")
        menu.add(0, 2, 0, if (o.optBoolean("fav")) "ফেভারিট থেকে সরান" else "ফেভারিটে যোগ করুন")
        if (Pdfs.isOffline(this@MainActivity, link)) menu.add(0, 3, 0, "অফলাইন ফাইল মুছুন")
        menu.add(0, 4, 0, "টাইটেল / লিংক এডিট 🔒")
        menu.add(0, 5, 0, "তালিকা থেকে মুছুন 🔒")
        setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> { o.put("done", !o.optBoolean("done")); Store.save(); refreshList() }
                2 -> { o.put("fav", !o.optBoolean("fav")); Store.save(); refreshList() }
                3 -> { Pdfs.delete(this@MainActivity, link); refreshList() }
                4 -> protect { editPdf(s, o) }
                5 -> protect { confirm("মুছে ফেলবেন?") { arr.remove(i); Store.save(); cleanup(listOf(link)); render() } }
            }; true }
        show()
    }

    // ---------------- অফলাইন PDF (সেটিংস থেকে) ----------------
    private fun offlineView() {
        page.addView(topBar("অফলাইন PDF") { offline = false; render() })
        val box = column().apply { setPadding(dp(12), dp(8), dp(12), dp(16)) }
        listBox = box
        page.addView(ScrollView(this).apply { addView(box) }, lp(-1, 0, 1f))
        fillOffline(box)
    }

    /** সব বিষয়ের সব PDF: (জায়গার নাম, pdf) */
    private fun everyPdf(): List<Pair<String, JSONObject>> {
        val out = ArrayList<Pair<String, JSONObject>>()
        for (s in Store.subjects) for (p in 0 until Store.paperCount(s)) {
            val chs = Store.chapters(s, p)
            for (c in 0 until chs.length()) {
                val ch = chs.getJSONObject(c)
                for (g in 0..2) {
                    val a = ch.getJSONArray("g").getJSONArray(g)
                    val where = "$s › ${ch.getString("name")} › ${Store.subject(s).getJSONArray("guides").getString(g)}"
                    for (i in 0 until a.length()) out.add(where to a.getJSONObject(i))
                }
            }
        }
        return out
    }

    private fun fillOffline(box: LinearLayout) {
        val saved = everyPdf().filter { Pdfs.isOffline(this, it.second.optString("l")) }.distinctBy { it.second.optString("l") }
        if (saved.isEmpty()) box.addView(label("কোনো PDF ডাউনলোড করা নেই।", 13f, MUTED, false).apply { gravity = Gravity.CENTER; setPadding(0, dp(40), 0, 0) }, lp(-1, -2))
        for ((where, o) in saved) box.addView(pdfCard(o, where) { v ->
            PopupMenu(this, v).apply {
                menu.add("অফলাইন ফাইল মুছুন")
                setOnMenuItemClickListener { Pdfs.delete(this@MainActivity, o.optString("l")); refreshList(); true }
                show() }
        }, lp(-1, -2, t = 5, b = 5))
    }

    /** মুছে ফেলা লিংক আর কোথাও না থাকলে তার অফলাইন ফাইলও মুছবে */
    private fun cleanup(removed: List<String>) {
        val used = everyPdf().map { it.second.optString("l") }.toSet()
        removed.filter { it.isNotBlank() && it !in used }.forEach { Pdfs.delete(this, it) }
    }

    // ---------------- অ্যাডমিন ও ডায়ালগ ----------------
    private fun protect(action: () -> Unit) { if (admin) action() else login(action) }

    private fun login(then: () -> Unit) {
        val e = EditText(this).apply { hint = "Password"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        AlertDialog.Builder(this).setTitle("Admin Login").setView(wrap(e)).setPositiveButton("ঢুকুন") { _, _ ->
            if (Store.sha(e.text.toString()) == Store.ADMIN_HASH) { admin = true; render(); then() } else toast("ভুল পাসওয়ার্ড") }
            .setNegativeButton("বাতিল", null).show()
    }

    private fun wrap(vararg v: View) = column().apply { setPadding(dp(20), dp(8), dp(20), 0); v.forEach { addView(it, lp(-1, -2)) } }

    private fun confirm(message: String, ok: () -> Unit) {
        AlertDialog.Builder(this).setMessage(message).setPositiveButton("হ্যাঁ") { _, _ -> ok() }.setNegativeButton("না", null).show()
    }

    private fun ask(title: String, value: String, ok: (String) -> Unit) {
        val e = EditText(this).apply { setText(value) }
        AlertDialog.Builder(this).setTitle(title).setView(wrap(e))
            .setPositiveButton("সেভ") { _, _ -> if (e.text.isNotBlank()) ok(e.text.toString().trim()) }
            .setNegativeButton("বাতিল", null).show()
    }

    private fun editPdf(s: String, o: JSONObject?) {
        val t = EditText(this).apply { hint = "টাইটেল"; setText(o?.getString("t") ?: "") }
        val l = EditText(this).apply { hint = "Google Drive / PDF লিংক"; setText(o?.optString("l") ?: "") }
        AlertDialog.Builder(this).setTitle(if (o == null) "নতুন PDF" else "এডিট").setView(wrap(t, l))
            .setPositiveButton("সেভ") { _, _ ->
                val title = t.text.toString().trim(); val link = l.text.toString().trim()
                if (title.isEmpty()) toast("টাইটেল লিখুন")
                else if (o == null) { items(s)?.put(Store.newPdf(title, link)); filter = 0; query = ""; Store.save(); render() }
                else { val old = o.optString("l"); o.put("t", title).put("l", link); Store.save(); cleanup(listOf(old)); render() }
            }.setNegativeButton("বাতিল", null).show()
    }

    private fun bulk(title: String, hintText: String, initial: String, ok: (List<String>) -> Unit) {
        val e = EditText(this).apply {
            hint = hintText; setText(initial); textSize = 13f; gravity = Gravity.TOP; minLines = 8; maxLines = 12
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }
        AlertDialog.Builder(this).setTitle(title).setView(wrap(e))
            .setPositiveButton("সেভ") { _, _ -> ok(e.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }) }
            .setNegativeButton("বাতিল", null).show()
    }

    private fun pdfName(n: Int) = "পিডিএফ ${bn(n)}"

    // প্রতি লাইনে একটি লিংক, অথবা 01#লিংক
    private fun mapLinks(s: String) {
        val arr = items(s) ?: return
        val initial = (0 until arr.length()).joinToString("\n") {
            String.format(Locale.US, "%02d#", it + 1) + arr.getJSONObject(it).optString("l").ifBlank { "N/A" } }
        bulk("স্মার্ট লিংক ম্যাপিং", "01#https://drive.google.com/...\n02#https://...", initial) { lines ->
            val old = links(arr)
            var next = 1
            for (line in lines) {
                val m = Regex("^(\\d{1,3})\\s*#\\s*(.*)$").find(line)
                val n = m?.groupValues?.get(1)?.toInt() ?: next
                val value = m?.groupValues?.get(2) ?: line
                if (n < 1) continue
                next = n + 1
                val link = Regex("https?://\\S+").find(value)?.value ?: ""
                if (link.isEmpty() && !value.equals("N/A", true)) continue
                while (arr.length() < n) arr.put(Store.newPdf(pdfName(arr.length() + 1), ""))
                arr.getJSONObject(n - 1).put("l", link)
            }
            Store.save(); cleanup(old); render()
        }
    }

    // প্রতি লাইনে একটি টাইটেল, ক্রম অনুযায়ী বসবে
    private fun mapTitles(s: String) {
        val arr = items(s) ?: return
        val initial = (0 until arr.length()).joinToString("\n") { arr.getJSONObject(it).getString("t") }
        bulk("টাইটেল ম্যাপিং", "অধ্যায় ১\nঅধ্যায় ২", initial) { lines ->
            lines.forEachIndexed { i, t ->
                if (i < arr.length()) arr.getJSONObject(i).put("t", t) else arr.put(Store.newPdf(t, "")) }
            Store.save(); render()
        }
    }

    private fun notes(s: String) {
        val e = EditText(this).apply {
            hint = "গুরুত্বপূর্ণ সূত্র, টপিক বা নোট লিখুন..."; setText(Store.subject(s).optString("notes")); gravity = Gravity.TOP; minLines = 8; maxLines = 12
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE }
        AlertDialog.Builder(this).setTitle("$s - ব্যক্তিগত নোটস").setView(wrap(e))
            .setPositiveButton("সংরক্ষণ") { _, _ -> Store.subject(s).put("notes", e.text.toString()); Store.save() }
            .setNegativeButton("বাতিল", null).show()
    }

    private fun settings(v: View) = PopupMenu(this, v).apply {
        menu.add(0, 4, 0, "📥 অফলাইন PDF")
        menu.add(0, 1, 0, if (admin) "🔒 Admin বন্ধ করুন" else "👤 Admin")
        menu.add(0, 2, 0, "⬇ ডাটা .json ডাউনলোড")
        menu.add(0, 3, 0, "⬆ ডাটা .json ইমপোর্ট")
        setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> if (admin) { admin = false; render() } else login { toast("Admin চালু হয়েছে") }
                2 -> exporter.launch("hsc_guide_data.json")
                3 -> importer.launch(arrayOf("*/*"))
                4 -> { offline = true; render() }
            }; true }
        show()
    }
}
