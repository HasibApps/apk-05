package com.hasib.guide

import org.json.*
import java.io.File
import java.security.MessageDigest

/*
 * data.json (v2):
 * { v:2, subjects:{ নাম:{ guides:[৩টি বাটনের নাম], notes:"", papers:[[ {name, g:[[pdf],[pdf],[pdf]]} ]] } } }
 * pdf = { t:টাইটেল, l:লিংক, done, fav }
 */
object Store {
    const val ADMIN_HASH = "1626fb4b324c14859bc0bd6a55ce3fd09a59e7f463828548e7c1c82c7d09adbc" // SHA-256 (পাসওয়ার্ড কোডে লেখা নেই)
    val subjects = listOf("বাংলা", "ইংরেজি", "আইসিটি", "পদার্থবিজ্ঞান", "রসায়ন", "জীববিজ্ঞান", "উচ্চতর গণিত")
    lateinit var root: JSONObject
    private lateinit var file: File

    fun init(dir: File) {
        file = File(dir, "data.json")
        if (!file.exists()) { root = defaults(); save(); return }
        val text = file.readText()
        try {
            val old = JSONObject(text)
            root = normalize(old)
            if (!old.has("v")) { File(dir, "data_v1_backup.json").writeText(text); save() }
        } catch (e: Exception) {
            File(dir, "data_broken.json").writeText(text); root = defaults(); save()
        }
    }

    fun save() {
        val tmp = File(file.path + ".tmp")
        tmp.writeText(root.toString(2))
        if (!tmp.renameTo(file)) file.writeText(root.toString(2))
    }

    fun import(text: String) { root = normalize(JSONObject(text)); save() }

    fun subject(s: String): JSONObject = root.getJSONObject("subjects").getJSONObject(s)
    fun chapters(s: String, paper: Int): JSONArray = subject(s).getJSONArray("papers").getJSONArray(paper)
    fun paperCount(s: String): Int = subject(s).getJSONArray("papers").length()

    fun newChapter(name: String): JSONObject = JSONObject().put("name", name)
        .put("g", JSONArray().put(JSONArray()).put(JSONArray()).put(JSONArray()))
    fun newPdf(t: String, l: String): JSONObject = JSONObject().put("t", t).put("l", l).put("done", false).put("fav", false)

    private fun guideNames(s: String) =
        if (s == "উচ্চতর গণিত") listOf("1. Compact Series", "2. সকল নিউটন গাইড", "3. পাঞ্জেরি গাইড")
        else listOf("1. Compact Series", "2. মূল বই", "3. Test Paper")

    private fun defaults(): JSONObject {
        val all = JSONObject()
        for (s in subjects) {
            val papers = JSONArray()
            DEFAULT_CHAPTERS.getValue(s).forEach { names ->
                val arr = JSONArray(); names.forEach { arr.put(newChapter(it)) }; papers.put(arr)
            }
            all.put(s, JSONObject().put("guides", JSONArray(guideNames(s))).put("notes", "").put("papers", papers))
        }
        return JSONObject().put("v", 2).put("subjects", all)
    }

    // ইমপোর্ট/লোডের সময় গঠন যাচাই; ভুল ফাইল হলে exception, তখন আগের ডাটা অক্ষত থাকে
    private fun normalize(src: JSONObject): JSONObject {
        if (!src.has("v")) return migrate(src)
        val all = src.getJSONObject("subjects")
        val base = defaults().getJSONObject("subjects")
        for (s in subjects) {
            if (!all.has(s)) { all.put(s, base.getJSONObject(s)); continue }
            val sub = all.getJSONObject(s)
            require(sub.getJSONArray("guides").length() == 3)
            val papers = sub.getJSONArray("papers")
            require(papers.length() >= 1)
            for (p in 0 until papers.length()) {
                val chs = papers.getJSONArray(p)
                for (c in 0 until chs.length()) {
                    val ch = chs.getJSONObject(c); ch.getString("name")
                    val g = ch.getJSONArray("g"); require(g.length() == 3)
                    for (i in 0 until 3) { val a = g.getJSONArray(i); for (k in 0 until a.length()) a.getJSONObject(k).getString("t") }
                }
            }
        }
        return src
    }

    // পুরনো version-এর ফাইলগুলো "আগের ফাইল" নামের অধ্যায়ে চলে আসবে
    private fun migrate(old: JSONObject): JSONObject {
        require(subjects.any { old.has(it) })
        val r = defaults()
        val placeholders = setOf("সকল প্রকাশনির মূল বই", "সকল অধ্যায় MCQ", "বেসিক ধারনা (Royal)", "All tast paper")
        fun flatten(a: JSONArray?, prefix: String, out: JSONArray) {
            if (a == null) return
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i); val t = o.getString("t"); val l = o.optString("l")
                if (o.optBoolean("f")) flatten(o.optJSONArray("c"), "$prefix$t / ", out)
                else if (l.isNotBlank() || t !in placeholders) out.put(newPdf(prefix + t, l))
            }
        }
        for (s in subjects) {
            val os = old.optJSONObject(s) ?: continue
            val sub = r.getJSONObject("subjects").getJSONObject(s)
            val papers = sub.getJSONArray("papers")
            listOf("first", "second").forEachIndexed { idx, key ->
                val op = os.optJSONObject(key) ?: return@forEachIndexed
                val main = JSONArray(); val test = JSONArray()
                flatten(op.optJSONArray("main"), "", main); flatten(op.optJSONArray("test"), "", test)
                if (main.length() + test.length() == 0) return@forEachIndexed
                val ch = newChapter(if (idx < papers.length()) "আগের ফাইল" else "আগের ফাইল (২য় পত্র)")
                ch.getJSONArray("g").put(1, main).put(2, test)
                papers.getJSONArray(minOf(idx, papers.length() - 1)).put(ch)
                sub.put("guides", JSONArray(listOf("1. Compact Series", "2. মূল বই", "3. Test Paper")))
            }
        }
        return r
    }

    fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
