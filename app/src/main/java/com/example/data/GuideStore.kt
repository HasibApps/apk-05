package com.hasib.guide.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Thread-safe JSON store (v5: dynamic customizable main-page categories x customizable subjects per category
 * with flat PDF list per subject), supporting automatic migration from v1, v2, v3, and v4 backups.
 */
class GuideStore(private val dir: File) {

    data class DefaultCategoryDef(
        val key: String,
        val tag: String,
        val title: String,
        val subtitle: String,
        val iconKey: String,
        val paletteIndex: Int
    )

    data class DefaultSubjectDef(
        val key: String,
        val subtitle: String,
        val iconKey: String,
        val paletteIndex: Int
    )

    companion object {
        const val ADMIN_EMAIL = "hasib@gmail.com"
        const val ADMIN_HASH =
            "1626fb4b324c14859bc0bd6a55ce3fd09a59e7f463828548e7c1c82c7d09adbc"

        fun verifyAdmin(email: String, password: String): Boolean =
            email.trim().equals(ADMIN_EMAIL, ignoreCase = true) &&
                sha256(password) == ADMIN_HASH

        const val DEFAULT_CATEGORY = "acs_compact_2027"

        val DEFAULT_CATEGORIES = listOf(
            DefaultCategoryDef("hsc_qb_2027", "HSC", "HSC QB 2027", "উচ্চ মাধ্যমিক", "book", 0),
            DefaultCategoryDef("acs_compact_2027", "HSC", "ACS Compact 2027", "উচ্চ মাধ্যমিক", "doc_check", 1),
            DefaultCategoryDef("science_books", "HSC", "বিজ্ঞান বিভাগের বই", "উচ্চ মাধ্যমিক", "books_stack", 2),
            DefaultCategoryDef("panjeree_2027", "HSC_GUIDE", "পাঞ্জেরী গাইড ২০২৭", "উচ্চ মাধ্যমিক", "book", 3),
            DefaultCategoryDef("royal_2027", "HSC_GUIDE", "রয়েল গাইড ২০২৭", "উচ্চ মাধ্যমিক", "crown_doc", 4),
            DefaultCategoryDef("parallel_text_2027", "HSC_GUIDE", "Parallel Text 2027", "উচ্চ মাধ্যমিক", "edit_note", 5),
            DefaultCategoryDef("lecture_2027", "HSC_GUIDE", "লেকচার গাইড ২০২৭", "উচ্চ মাধ্যমিক", "presentation", 6),
            DefaultCategoryDef("science_group_guide", "HSC_GUIDE", "বিজ্ঞান Group গাইড", "উচ্চ মাধ্যমিক", "group", 7),
            DefaultCategoryDef("acs_cycle_2027", "HSC", "ACS Cycle 2027", "উচ্চ মাধ্যমিক", "refresh", 8)
        )

        val DEFAULT_SUBJECTS = listOf(
            DefaultSubjectDef("বাংলা ১ম পত্র", "প্রথম পত্র", "book", 0),
            DefaultSubjectDef("বাংলা ২য় পত্র", "দ্বিতীয় পত্র", "book", 0),
            DefaultSubjectDef("ইংরেজি ১ম পত্র", "প্রথম পত্র", "globe", 1),
            DefaultSubjectDef("ইংরেজি ২য় পত্র", "দ্বিতীয় পত্র", "globe", 1),
            DefaultSubjectDef("আইসিটি", "প্রথম পত্র", "edit_note", 2),
            DefaultSubjectDef("পদার্থবিজ্ঞান ১ম পত্র", "প্রথম পত্র", "chart", 3),
            DefaultSubjectDef("পদার্থবিজ্ঞান ২য় পত্র", "দ্বিতীয় পত্র", "chart", 3),
            DefaultSubjectDef("রসায়ন ১ম পত্র", "প্রথম পত্র", "flask", 4),
            DefaultSubjectDef("রসায়ন ২য় পত্র", "দ্বিতীয় পত্র", "flask", 4),
            DefaultSubjectDef("জীববিজ্ঞান ১ম পত্র", "প্রথম পত্র", "dna", 5),
            DefaultSubjectDef("জীববিজ্ঞান ২য় পত্র", "দ্বিতীয় পত্র", "dna", 5),
            DefaultSubjectDef("উচ্চতর গণিত ১ম পত্র", "প্রথম পত্র", "math", 6),
            DefaultSubjectDef("উচ্চতর গণিত ২য় পত্র", "দ্বিতীয় পত্র", "math", 6)
        )

        val CATEGORIES: List<String> = DEFAULT_CATEGORIES.map { it.key }
        val SUBJECTS: List<String> = DEFAULT_SUBJECTS.map { it.key }

        private val LEGACY_SUBJECT_ROOTS = listOf(
            "বাংলা",
            "ইংরেজি",
            "আইসিটি",
            "পদার্থবিজ্ঞান",
            "রসায়ন",
            "জীববিজ্ঞান",
            "উচ্চতর গণিত"
        )

        fun sha256(value: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray())
                .joinToString("") { "%02x".format(it) }
    }

    private val lock = Any()
    private val file = File(dir, "data.json")
    private lateinit var root: JSONObject

    fun init() {
        synchronized(lock) {
            if (!dir.exists()) dir.mkdirs()
            if (!file.exists()) {
                root = defaults()
                saveLocked()
                return
            }
            val text = file.readText()
            try {
                val parsed = JSONObject(text)
                val version = parsed.optInt("v", 1)
                root = normalize(parsed)
                if (version < 5) {
                    File(dir, "data_v${version}_backup.json").writeText(text)
                    saveLocked()
                }
            } catch (_: Exception) {
                File(dir, "data_broken.json").writeText(text)
                root = defaults()
                saveLocked()
            }
        }
    }

    fun exportJson(): String = synchronized(lock) { root.toString(2) }

    fun importJson(text: String) {
        synchronized(lock) {
            root = normalize(JSONObject(text))
            saveLocked()
        }
    }

    fun snapshotCategories(): List<CategoryMeta> = synchronized(lock) {
        val arr = root.getJSONArray("categoryOrder")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val iconKey = o.optString("iconKey", "book")
            CategoryMeta(
                key = o.getString("key"),
                tag = o.optString("tag", "HSC"),
                title = o.getString("title"),
                subtitle = o.optString("subtitle", "উচ্চ মাধ্যমিক"),
                iconRes = CardVisualCatalog.iconResFor(iconKey),
                iconKey = iconKey,
                paletteIndex = o.optInt("palette", i),
                custom = o.optBoolean("custom", false)
            )
        }
    }

    fun snapshotSubjectsByCategory(): Map<String, List<SubjectCardMeta>> = synchronized(lock) {
        val catsObj = root.getJSONObject("categories")
        val catOrder = root.getJSONArray("categoryOrder")
        val out = LinkedHashMap<String, List<SubjectCardMeta>>()
        for (i in 0 until catOrder.length()) {
            val catKey = catOrder.getJSONObject(i).getString("key")
            val catObj = catsObj.optJSONObject(catKey) ?: continue
            val subOrder = catObj.optJSONArray("subjectOrder") ?: continue
            val list = (0 until subOrder.length()).map { j ->
                val o = subOrder.getJSONObject(j)
                val iconKey = o.optString("iconKey", "book")
                val palette = o.optInt("palette", j)
                val (lightRes, darkRes) = CardVisualCatalog.subjectColorPair(palette)
                SubjectCardMeta(
                    key = o.getString("key"),
                    name = o.getString("title"),
                    subtitle = o.optString("subtitle", "প্রথম পত্র"),
                    iconRes = CardVisualCatalog.iconResFor(iconKey),
                    iconKey = iconKey,
                    lightColorRes = lightRes,
                    darkColorRes = darkRes,
                    paletteIndex = palette,
                    custom = o.optBoolean("custom", false)
                )
            }
            out[catKey] = list
        }
        out
    }

    fun snapshot(): Map<String, Map<String, SubjectData>> = synchronized(lock) {
        val catsObj = root.getJSONObject("categories")
        val catOrder = root.getJSONArray("categoryOrder")
        val out = LinkedHashMap<String, Map<String, SubjectData>>()
        for (cIdx in 0 until catOrder.length()) {
            val catKey = catOrder.getJSONObject(cIdx).getString("key")
            val catObj = catsObj.optJSONObject(catKey) ?: continue
            val subjectsObj = catObj.getJSONObject("subjects")
            val subOrder = catObj.getJSONArray("subjectOrder")
            val subjectMap = LinkedHashMap<String, SubjectData>()
            for (sIdx in 0 until subOrder.length()) {
                val subMeta = subOrder.getJSONObject(sIdx)
                val subKey = subMeta.getString("key")
                val subObj = subjectsObj.optJSONObject(subKey) ?: continue
                val notes = subObj.optString("notes", "")
                val pdfArr = subObj.getJSONArray("pdfs")
                val pdfs = (0 until pdfArr.length()).map { i ->
                    val o = pdfArr.getJSONObject(i)
                    PdfItem(
                        index = i,
                        title = o.getString("t"),
                        link = o.optString("l", ""),
                        done = o.optBoolean("done", false),
                        fav = o.optBoolean("fav", false),
                        sizeBytes = o.optLong("size", 0L)
                    )
                }
                subjectMap[subKey] = SubjectData(name = subKey, notes = notes, pdfs = pdfs)
            }
            out[catKey] = subjectMap
        }
        out
    }

    fun addCategory(tag: String, title: String, subtitle: String): String = synchronized(lock) {
        val catOrder = root.getJSONArray("categoryOrder")
        val catsObj = root.getJSONObject("categories")
        val key = "cat_${System.currentTimeMillis()}_${catOrder.length()}"
        val palette = catOrder.length()
        val iconKeys = listOf("book", "doc_check", "books_stack", "crown_doc", "edit_note", "presentation", "group", "refresh")
        val iconKey = iconKeys[catOrder.length() % iconKeys.size]

        catOrder.put(
            JSONObject()
                .put("key", key)
                .put("tag", tag.ifBlank { "HSC" })
                .put("title", title.trim())
                .put("subtitle", subtitle.ifBlank { "উচ্চ মাধ্যমিক" })
                .put("iconKey", iconKey)
                .put("palette", palette)
                .put("custom", true)
        )
        catsObj.put(
            key,
            JSONObject()
                .put("subjectOrder", defaultSubjectOrderArray())
                .put("subjects", emptySubjectsObject())
        )
        saveLocked()
        key
    }

    fun updateCategory(key: String, tag: String, title: String, subtitle: String) {
        synchronized(lock) {
            val catOrder = root.getJSONArray("categoryOrder")
            for (i in 0 until catOrder.length()) {
                val obj = catOrder.getJSONObject(i)
                if (obj.getString("key") == key) {
                    obj.put("tag", tag.ifBlank { "HSC" })
                    obj.put("title", title.trim())
                    obj.put("subtitle", subtitle.ifBlank { "উচ্চ মাধ্যমিক" })
                    saveLocked()
                    return
                }
            }
        }
    }

    fun deleteCategory(key: String): List<String> = synchronized(lock) {
        val catOrder = root.getJSONArray("categoryOrder")
        if (catOrder.length() <= 1) return@synchronized emptyList()
        var removeIdx = -1
        for (i in 0 until catOrder.length()) {
            if (catOrder.getJSONObject(i).getString("key") == key) {
                removeIdx = i
                break
            }
        }
        if (removeIdx < 0) return@synchronized emptyList()
        catOrder.remove(removeIdx)
        val catsObj = root.getJSONObject("categories")
        val removedCat = catsObj.optJSONObject(key)
        val removedLinks = ArrayList<String>()
        val subjectsObj = removedCat?.optJSONObject("subjects")
        if (subjectsObj != null) {
            val keys = subjectsObj.keys()
            while (keys.hasNext()) {
                val sKey = keys.next()
                val arr = subjectsObj.optJSONObject(sKey)?.optJSONArray("pdfs") ?: continue
                removedLinks.addAll(collectLinks(arr))
            }
        }
        catsObj.remove(key)
        saveLocked()
        removedLinks
    }

    fun addSubject(categoryKey: String, title: String, subtitle: String): String? = synchronized(lock) {
        val catObj = root.getJSONObject("categories").optJSONObject(categoryKey) ?: return@synchronized null
        val subOrder = catObj.getJSONArray("subjectOrder")
        val subjectsObj = catObj.getJSONObject("subjects")
        val key = "sub_${System.currentTimeMillis()}_${subOrder.length()}"
        val palette = subOrder.length()
        val iconKeys = listOf("book", "globe", "edit_note", "chart", "flask", "dna", "math")
        val iconKey = iconKeys[subOrder.length() % iconKeys.size]

        subOrder.put(
            JSONObject()
                .put("key", key)
                .put("title", title.trim())
                .put("subtitle", subtitle.ifBlank { "প্রথম পত্র" })
                .put("iconKey", iconKey)
                .put("palette", palette)
                .put("custom", true)
        )
        subjectsObj.put(
            key,
            JSONObject()
                .put("notes", "")
                .put("pdfs", JSONArray())
        )
        saveLocked()
        key
    }

    fun updateSubject(categoryKey: String, subjectKey: String, title: String, subtitle: String) {
        synchronized(lock) {
            val catObj = root.getJSONObject("categories").optJSONObject(categoryKey) ?: return
            val subOrder = catObj.getJSONArray("subjectOrder")
            for (i in 0 until subOrder.length()) {
                val obj = subOrder.getJSONObject(i)
                if (obj.getString("key") == subjectKey) {
                    obj.put("title", title.trim())
                    obj.put("subtitle", subtitle.ifBlank { "প্রথম পত্র" })
                    saveLocked()
                    return
                }
            }
        }
    }

    fun deleteSubject(categoryKey: String, subjectKey: String): List<String> = synchronized(lock) {
        val catObj = root.getJSONObject("categories").optJSONObject(categoryKey) ?: return@synchronized emptyList()
        val subOrder = catObj.getJSONArray("subjectOrder")
        if (subOrder.length() <= 1) return@synchronized emptyList()
        var removeIdx = -1
        for (i in 0 until subOrder.length()) {
            if (subOrder.getJSONObject(i).getString("key") == subjectKey) {
                removeIdx = i
                break
            }
        }
        if (removeIdx < 0) return@synchronized emptyList()
        subOrder.remove(removeIdx)
        val subjectsObj = catObj.getJSONObject("subjects")
        val arr = subjectsObj.optJSONObject(subjectKey)?.optJSONArray("pdfs")
        val removedLinks = if (arr != null) collectLinks(arr) else emptyList()
        subjectsObj.remove(subjectKey)
        saveLocked()
        removedLinks
    }

    fun allUsedLinks(): Set<String> = synchronized(lock) {
        val used = HashSet<String>()
        val catsObj = root.getJSONObject("categories")
        val catKeys = catsObj.keys()
        while (catKeys.hasNext()) {
            val catKey = catKeys.next()
            val subjectsObj = catsObj.optJSONObject(catKey)?.optJSONObject("subjects") ?: continue
            val subKeys = subjectsObj.keys()
            while (subKeys.hasNext()) {
                val subKey = subKeys.next()
                val arr = subjectsObj.optJSONObject(subKey)?.optJSONArray("pdfs") ?: continue
                for (i in 0 until arr.length()) {
                    val link = arr.getJSONObject(i).optString("l")
                    if (link.isNotBlank()) used.add(link)
                }
            }
        }
        used
    }

    fun toggleDone(category: String, subject: String, index: Int) {
        synchronized(lock) {
            val arr = pdfArrayLocked(category, subject) ?: return
            if (index !in 0 until arr.length()) return
            val obj = arr.getJSONObject(index)
            obj.put("done", !obj.optBoolean("done"))
            saveLocked()
        }
    }

    fun toggleFav(category: String, subject: String, index: Int) {
        synchronized(lock) {
            val arr = pdfArrayLocked(category, subject) ?: return
            if (index !in 0 until arr.length()) return
            val obj = arr.getJSONObject(index)
            obj.put("fav", !obj.optBoolean("fav"))
            saveLocked()
        }
    }

    fun addPdf(
        category: String,
        subject: String,
        title: String,
        link: String,
        sizeBytes: Long = 0L
    ): Int {
        synchronized(lock) {
            val arr = pdfArrayLocked(category, subject) ?: return -1
            arr.put(newPdf(title, link, sizeBytes = sizeBytes))
            saveLocked()
            return arr.length() - 1
        }
    }

    fun updatePdf(
        category: String,
        subject: String,
        index: Int,
        title: String,
        link: String
    ): String? = synchronized(lock) {
        val arr = pdfArrayLocked(category, subject) ?: return@synchronized null
        if (index !in 0 until arr.length()) return@synchronized null
        val obj = arr.getJSONObject(index)
        val oldLink = obj.optString("l")
        obj.put("t", title).put("l", link)
        if (oldLink != link) obj.put("size", 0L)
        saveLocked()
        oldLink.takeIf { it.isNotBlank() && it != link }
    }

    fun updatePdfSizeByLink(link: String, sizeBytes: Long) {
        updatePdfMetaByLink(link = link, title = null, sizeBytes = sizeBytes, onlyIfPlaceholderTitle = true)
    }

    fun updatePdfMetaByLink(
        link: String,
        title: String?,
        sizeBytes: Long,
        onlyIfPlaceholderTitle: Boolean = false,
        placeholderTitles: Set<String> = emptySet()
    ) {
        if (link.isBlank()) return
        val cleanTitle = title?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTitle == null && sizeBytes <= 0L) return
        synchronized(lock) {
            var changed = false
            val catsObj = root.getJSONObject("categories")
            val catKeys = catsObj.keys()
            while (catKeys.hasNext()) {
                val catKey = catKeys.next()
                val subjectsObj = catsObj.optJSONObject(catKey)?.optJSONObject("subjects") ?: continue
                val subKeys = subjectsObj.keys()
                while (subKeys.hasNext()) {
                    val sKey = subKeys.next()
                    val arr = subjectsObj.optJSONObject(sKey)?.optJSONArray("pdfs") ?: continue
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        if (obj.optString("l") == link) {
                            if (sizeBytes > 0L && obj.optLong("size", 0L) != sizeBytes) {
                                obj.put("size", sizeBytes)
                                changed = true
                            }
                            if (cleanTitle != null) {
                                val currentTitle = obj.optString("t", "").trim()
                                val isPlaceholder = currentTitle.isBlank() ||
                                    currentTitle in placeholderTitles ||
                                    Regex("^পিডিএফ\\s+[০-৯0-9]+$").matches(currentTitle)
                                if ((!onlyIfPlaceholderTitle || isPlaceholder) && currentTitle != cleanTitle) {
                                    obj.put("t", cleanTitle)
                                    changed = true
                                }
                            }
                        }
                    }
                }
            }
            if (changed) saveLocked()
        }
    }

    fun deletePdf(category: String, subject: String, index: Int): String? = synchronized(lock) {
        val arr = pdfArrayLocked(category, subject) ?: return@synchronized null
        if (index !in 0 until arr.length()) return@synchronized null
        val oldLink = arr.getJSONObject(index).optString("l")
        arr.remove(index)
        saveLocked()
        oldLink.takeIf { it.isNotBlank() }
    }

    fun clearPdfs(category: String, subject: String): List<String> = synchronized(lock) {
        val arr = pdfArrayLocked(category, subject) ?: return@synchronized emptyList()
        val removed = collectLinks(arr)
        while (arr.length() > 0) arr.remove(0)
        saveLocked()
        removed
    }

    fun mapLinks(
        category: String,
        subject: String,
        lines: List<String>,
        defaultNameProvider: (Int) -> String
    ): List<String> = synchronized(lock) {
        val arr = pdfArrayLocked(category, subject) ?: return@synchronized emptyList()
        val oldLinks = collectLinks(arr)
        var next = 1
        for (line in lines) {
            val match = Regex("^(\\d{1,3})\\s*#\\s*(.*)$").find(line)
            val n = match?.groupValues?.get(1)?.toIntOrNull() ?: next
            val value = match?.groupValues?.get(2) ?: line
            if (n < 1) continue
            next = n + 1
            val link = Regex("https?://\\S+").find(value)?.value ?: ""
            if (link.isEmpty() && !value.equals("N/A", ignoreCase = true)) continue
            while (arr.length() < n) {
                arr.put(newPdf(defaultNameProvider(arr.length() + 1), ""))
            }
            val item = arr.getJSONObject(n - 1)
            if (item.optString("l") != link) item.put("size", 0L)
            item.put("l", link)
        }
        saveLocked()
        oldLinks
    }

    fun mapTitles(category: String, subject: String, lines: List<String>) {
        synchronized(lock) {
            val arr = pdfArrayLocked(category, subject) ?: return
            lines.forEachIndexed { index, title ->
                if (index < arr.length()) {
                    arr.getJSONObject(index).put("t", title)
                } else {
                    arr.put(newPdf(title, ""))
                }
            }
            saveLocked()
        }
    }

    fun updateNotes(category: String, subject: String, notes: String) {
        synchronized(lock) {
            val catObj = root.getJSONObject("categories").optJSONObject(category) ?: return
            catObj.getJSONObject("subjects").optJSONObject(subject)?.put("notes", notes)
            saveLocked()
        }
    }

    private fun pdfArrayLocked(category: String, subject: String): JSONArray? =
        root.getJSONObject("categories")
            .optJSONObject(category)
            ?.optJSONObject("subjects")
            ?.optJSONObject(subject)
            ?.optJSONArray("pdfs")

    private fun collectLinks(arr: JSONArray): List<String> =
        (0 until arr.length())
            .map { arr.getJSONObject(it).optString("l") }
            .filter { it.isNotBlank() }

    private fun saveLocked() {
        val tmp = File(file.path + ".tmp")
        tmp.writeText(root.toString(2))
        if (!tmp.renameTo(file)) {
            file.writeText(root.toString(2))
        }
    }

    private fun newPdf(
        title: String,
        link: String,
        done: Boolean = false,
        fav: Boolean = false,
        sizeBytes: Long = 0L
    ): JSONObject =
        JSONObject()
            .put("t", title)
            .put("l", link)
            .put("done", done)
            .put("fav", fav)
            .put("size", sizeBytes)

    private fun defaultCategoryOrderArray(): JSONArray {
        val arr = JSONArray()
        for (def in DEFAULT_CATEGORIES) {
            arr.put(
                JSONObject()
                    .put("key", def.key)
                    .put("tag", def.tag)
                    .put("title", def.title)
                    .put("subtitle", def.subtitle)
                    .put("iconKey", def.iconKey)
                    .put("palette", def.paletteIndex)
                    .put("custom", false)
            )
        }
        return arr
    }

    private fun defaultSubjectOrderArray(): JSONArray {
        val arr = JSONArray()
        for (def in DEFAULT_SUBJECTS) {
            arr.put(
                JSONObject()
                    .put("key", def.key)
                    .put("title", def.key)
                    .put("subtitle", def.subtitle)
                    .put("iconKey", def.iconKey)
                    .put("palette", def.paletteIndex)
                    .put("custom", false)
            )
        }
        return arr
    }

    private fun emptySubjectsObject(): JSONObject {
        val all = JSONObject()
        for (subject in SUBJECTS) {
            all.put(
                subject,
                JSONObject()
                    .put("notes", "")
                    .put("pdfs", JSONArray())
            )
        }
        return all
    }

    private fun defaults(): JSONObject {
        val cats = JSONObject()
        for (catKey in CATEGORIES) {
            cats.put(
                catKey,
                JSONObject()
                    .put("subjectOrder", defaultSubjectOrderArray())
                    .put("subjects", emptySubjectsObject())
            )
        }
        return JSONObject()
            .put("v", 5)
            .put("categoryOrder", defaultCategoryOrderArray())
            .put("categories", cats)
    }

    private fun normalize(src: JSONObject): JSONObject {
        val version = src.optInt("v", 1)
        if (version == 1) return wrapV3IntoV5(migrateV1(src))
        if (version == 2) return wrapV3IntoV5(migrateV2(src))
        if (version == 3) return wrapV3IntoV5(normalizeSubjectsMap(src.getJSONObject("subjects"), null))

        val cats = src.optJSONObject("categories") ?: JSONObject()
        val catOrder = src.optJSONArray("categoryOrder") ?: defaultCategoryOrderArray()

        // Ensure all categories in catOrder exist in cats
        for (i in 0 until catOrder.length()) {
            val meta = catOrder.getJSONObject(i)
            val catKey = meta.getString("key")
            if (!cats.has(catKey)) {
                cats.put(
                    catKey,
                    JSONObject()
                        .put("subjectOrder", defaultSubjectOrderArray())
                        .put("subjects", emptySubjectsObject())
                )
            }
        }
        // If upgrading from v4 where categoryOrder didn't exist, also ensure defaults
        if (version < 5) {
            for (def in DEFAULT_CATEGORIES) {
                if (!cats.has(def.key)) {
                    cats.put(
                        def.key,
                        JSONObject()
                            .put("subjectOrder", defaultSubjectOrderArray())
                            .put("subjects", emptySubjectsObject())
                    )
                }
            }
        }

        val catKeys = cats.keys()
        val catKeyList = ArrayList<String>()
        while (catKeys.hasNext()) catKeyList.add(catKeys.next())

        for (catKey in catKeyList) {
            val catObj = cats.getJSONObject(catKey)
            val existingSubOrder = catObj.optJSONArray("subjectOrder")
            val subOrder = existingSubOrder ?: defaultSubjectOrderArray()
            val subjectsObj = normalizeSubjectsMap(
                catObj.optJSONObject("subjects") ?: JSONObject(),
                subOrder
            )
            catObj.put("subjectOrder", subOrder)
            catObj.put("subjects", subjectsObj)
        }

        src.put("v", 5)
        src.put("categoryOrder", catOrder)
        src.put("categories", cats)
        return src
    }

    private fun normalizeSubjectsMap(all: JSONObject, subOrder: JSONArray?): JSONObject {
        if (subOrder == null) {
            val base = emptySubjectsObject()
            for (s in SUBJECTS) {
                if (!all.has(s)) {
                    all.put(s, base.getJSONObject(s))
                } else {
                    val sub = all.getJSONObject(s)
                    val pdfs = sub.getJSONArray("pdfs")
                    for (i in 0 until pdfs.length()) {
                        pdfs.getJSONObject(i).getString("t")
                    }
                }
            }
            return all
        }
        for (i in 0 until subOrder.length()) {
            val key = subOrder.getJSONObject(i).getString("key")
            if (!all.has(key)) {
                all.put(key, JSONObject().put("notes", "").put("pdfs", JSONArray()))
            } else {
                val sub = all.getJSONObject(key)
                val pdfs = sub.getJSONArray("pdfs")
                for (j in 0 until pdfs.length()) {
                    pdfs.getJSONObject(j).getString("t")
                }
            }
        }
        return all
    }

    private fun wrapV3IntoV5(v3Subjects: JSONObject): JSONObject {
        val result = defaults()
        result.getJSONObject("categories")
            .getJSONObject(DEFAULT_CATEGORY)
            .put("subjects", v3Subjects)
        return result
    }

    private fun targetSubjectName(legacyRoot: String, paperIdx: Int): String =
        if (legacyRoot == "আইসিটি") {
            "আইসিটি"
        } else if (paperIdx == 0) {
            "$legacyRoot ১ম পত্র"
        } else {
            "$legacyRoot ২য় পত্র"
        }

    private fun migrateV2(v2: JSONObject): JSONObject {
        val outSubjects = emptySubjectsObject()
        val oldSubjects = v2.getJSONObject("subjects")

        for (legacy in LEGACY_SUBJECT_ROOTS) {
            val os = oldSubjects.optJSONObject(legacy) ?: continue
            val notes = os.optString("notes", "")
            val papers = os.optJSONArray("papers") ?: continue
            for (pIdx in 0 until papers.length()) {
                val targetName = targetSubjectName(legacy, pIdx)
                val targetObj = outSubjects.optJSONObject(targetName) ?: continue
                if (pIdx == 0 && notes.isNotBlank()) {
                    targetObj.put("notes", notes)
                }
                val outPdfs = targetObj.getJSONArray("pdfs")
                val chapters = papers.getJSONArray(pIdx)
                for (c in 0 until chapters.length()) {
                    val ch = chapters.getJSONObject(c)
                    val gArr = ch.optJSONArray("g") ?: continue
                    for (gIdx in 0 until gArr.length()) {
                        val arr = gArr.getJSONArray(gIdx)
                        for (k in 0 until arr.length()) {
                            val item = arr.getJSONObject(k)
                            outPdfs.put(
                                newPdf(
                                    title = item.getString("t"),
                                    link = item.optString("l", ""),
                                    done = item.optBoolean("done", false),
                                    fav = item.optBoolean("fav", false)
                                )
                            )
                        }
                    }
                }
            }
        }
        return outSubjects
    }

    private fun migrateV1(old: JSONObject): JSONObject {
        require(LEGACY_SUBJECT_ROOTS.any { old.has(it) })
        val outSubjects = emptySubjectsObject()
        val placeholders = setOf(
            "সকল প্রকাশনির মূল বই",
            "সকল অধ্যায় MCQ",
            "বেসিক ধারনা (Royal)",
            "All tast paper"
        )

        fun flatten(a: JSONArray?, prefix: String, out: JSONArray) {
            if (a == null) return
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val t = o.getString("t")
                val l = o.optString("l")
                if (o.optBoolean("f")) {
                    flatten(o.optJSONArray("c"), "$prefix$t / ", out)
                } else if (l.isNotBlank() || t !in placeholders) {
                    out.put(newPdf(prefix + t, l))
                }
            }
        }

        for (legacy in LEGACY_SUBJECT_ROOTS) {
            val os = old.optJSONObject(legacy) ?: continue
            listOf("first", "second").forEachIndexed { idx, key ->
                val op = os.optJSONObject(key) ?: return@forEachIndexed
                val targetName = targetSubjectName(legacy, idx)
                val out = outSubjects.optJSONObject(targetName)?.getJSONArray("pdfs")
                    ?: return@forEachIndexed
                flatten(op.optJSONArray("main"), "", out)
                flatten(op.optJSONArray("test"), "", out)
            }
        }
        return outSubjects
    }
}
