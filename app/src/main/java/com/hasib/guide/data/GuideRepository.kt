package com.hasib.guide.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class GuideRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("hsc_guide_prefs", Context.MODE_PRIVATE)
    private val store = GuideStore(appContext.filesDir)
    val pdfManager = PdfDownloadManager(appContext)

    private val _categories =
        MutableStateFlow<Map<String, Map<String, SubjectData>>>(emptyMap())
    val categories: StateFlow<Map<String, Map<String, SubjectData>>> = _categories.asStateFlow()

    private val _categoryMetas = MutableStateFlow<List<CategoryMeta>>(emptyList())
    val categoryMetas: StateFlow<List<CategoryMeta>> = _categoryMetas.asStateFlow()

    private val _subjectsByCategory =
        MutableStateFlow<Map<String, List<SubjectCardMeta>>>(emptyMap())
    val subjectsByCategory: StateFlow<Map<String, List<SubjectCardMeta>>> =
        _subjectsByCategory.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.fromKey(prefs.getString(KEY_THEME, null)))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    val downloadProgress: StateFlow<Map<String, DownloadProgressInfo>> = pdfManager.progress
    val downloadEvents: SharedFlow<DownloadEvent> = pdfManager.events

    @Volatile
    private var initialized = false

    init {
        pdfManager.onFileSizeDiscovered = { link, sizeBytes ->
            store.updatePdfSizeByLink(link, sizeBytes)
            refreshSnapshotsLocked()
        }
    }

    suspend fun ensureInitialized() {
        if (initialized) return
        withContext(Dispatchers.IO) {
            if (!initialized) {
                store.init()
                refreshSnapshotsLocked()
                initialized = true
            }
        }
    }

    private fun refreshSnapshotsLocked() {
        _categoryMetas.value = store.snapshotCategories()
        _subjectsByCategory.value = store.snapshotSubjectsByCategory()
        _categories.value = store.snapshot()
    }

    fun isAdminUnlocked(): Boolean = prefs.getBoolean(KEY_ADMIN_UNLOCKED, false)

    fun savedAdminEmail(): String? = prefs.getString(KEY_ADMIN_EMAIL, null)

    fun setAdminUnlocked(unlocked: Boolean, email: String? = null) {
        prefs.edit().apply {
            putBoolean(KEY_ADMIN_UNLOCKED, unlocked)
            if (!email.isNullOrBlank()) {
                putString(KEY_ADMIN_EMAIL, email.trim().lowercase())
            }
        }.apply()
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.key).apply()
        _themeMode.value = mode
    }

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        store.exportJson()
    }

    suspend fun importJson(jsonText: String) {
        withContext(Dispatchers.IO) {
            store.importJson(jsonText)
            refreshSnapshotsLocked()
        }
    }

    suspend fun addCategory(tag: String, title: String, subtitle: String): String =
        withContext(Dispatchers.IO) {
            val key = store.addCategory(tag, title, subtitle)
            refreshSnapshotsLocked()
            key
        }

    suspend fun updateCategory(key: String, tag: String, title: String, subtitle: String) {
        withContext(Dispatchers.IO) {
            store.updateCategory(key, tag, title, subtitle)
            refreshSnapshotsLocked()
        }
    }

    suspend fun deleteCategory(key: String): Boolean = withContext(Dispatchers.IO) {
        if (_categoryMetas.value.size <= 1) return@withContext false
        val removed = store.deleteCategory(key)
        cleanupUnusedLinks(removed)
        refreshSnapshotsLocked()
        true
    }

    suspend fun addSubject(categoryKey: String, title: String, subtitle: String): String? =
        withContext(Dispatchers.IO) {
            val key = store.addSubject(categoryKey, title, subtitle)
            refreshSnapshotsLocked()
            key
        }

    suspend fun updateSubject(categoryKey: String, subjectKey: String, title: String, subtitle: String) {
        withContext(Dispatchers.IO) {
            store.updateSubject(categoryKey, subjectKey, title, subtitle)
            refreshSnapshotsLocked()
        }
    }

    suspend fun deleteSubject(categoryKey: String, subjectKey: String): Boolean =
        withContext(Dispatchers.IO) {
            val list = _subjectsByCategory.value[categoryKey].orEmpty()
            if (list.size <= 1) return@withContext false
            val removed = store.deleteSubject(categoryKey, subjectKey)
            cleanupUnusedLinks(removed)
            refreshSnapshotsLocked()
            true
        }

    suspend fun toggleDone(category: String, subject: String, index: Int) {
        withContext(Dispatchers.IO) {
            store.toggleDone(category, subject, index)
            _categories.value = store.snapshot()
        }
    }

    suspend fun toggleFav(category: String, subject: String, index: Int) {
        withContext(Dispatchers.IO) {
            store.toggleFav(category, subject, index)
            _categories.value = store.snapshot()
        }
    }

    suspend fun addPdf(
        category: String,
        subject: String,
        title: String,
        link: String,
        sizeBytes: Long = 0L
    ): Int = withContext(Dispatchers.IO) {
        val idx = store.addPdf(category, subject, title, link, sizeBytes)
        _categories.value = store.snapshot()
        idx
    }

    suspend fun updatePdfMetaByLink(
        link: String,
        title: String?,
        sizeBytes: Long,
        onlyIfPlaceholderTitle: Boolean = false,
        placeholderTitles: Set<String> = emptySet()
    ) {
        withContext(Dispatchers.IO) {
            store.updatePdfMetaByLink(link, title, sizeBytes, onlyIfPlaceholderTitle, placeholderTitles)
            _categories.value = store.snapshot()
        }
    }

    suspend fun updatePdf(
        category: String,
        subject: String,
        index: Int,
        title: String,
        link: String
    ) {
        withContext(Dispatchers.IO) {
            val oldLink = store.updatePdf(category, subject, index, title, link)
            cleanupUnusedLinks(listOfNotNull(oldLink))
            _categories.value = store.snapshot()
        }
    }

    suspend fun deletePdf(category: String, subject: String, index: Int) {
        withContext(Dispatchers.IO) {
            val oldLink = store.deletePdf(category, subject, index)
            cleanupUnusedLinks(listOfNotNull(oldLink))
            _categories.value = store.snapshot()
        }
    }

    suspend fun clearPdfs(category: String, subject: String) {
        withContext(Dispatchers.IO) {
            val removed = store.clearPdfs(category, subject)
            cleanupUnusedLinks(removed)
            _categories.value = store.snapshot()
        }
    }

    suspend fun mapLinks(
        category: String,
        subject: String,
        lines: List<String>,
        defaultNameProvider: (Int) -> String
    ) {
        withContext(Dispatchers.IO) {
            val oldLinks = store.mapLinks(category, subject, lines, defaultNameProvider)
            cleanupUnusedLinks(oldLinks)
            _categories.value = store.snapshot()
        }
    }

    suspend fun mapTitles(category: String, subject: String, lines: List<String>) {
        withContext(Dispatchers.IO) {
            store.mapTitles(category, subject, lines)
            _categories.value = store.snapshot()
        }
    }

    suspend fun updateNotes(category: String, subject: String, notes: String) {
        withContext(Dispatchers.IO) {
            store.updateNotes(category, subject, notes)
            _categories.value = store.snapshot()
        }
    }

    fun collectOfflineEntries(
        data: Map<String, Map<String, SubjectData>>,
        categoryMetas: List<CategoryMeta>,
        subjectsByCategory: Map<String, List<SubjectCardMeta>>
    ): List<OfflinePdfEntry> {
        val entries = ArrayList<OfflinePdfEntry>()
        val seenLinks = HashSet<String>()
        for (catMeta in categoryMetas) {
            val catMap = data[catMeta.key] ?: continue
            val subMetas = subjectsByCategory[catMeta.key].orEmpty()
            for (subMeta in subMetas) {
                val sub = catMap[subMeta.key] ?: continue
                sub.pdfs.forEach { pdf ->
                    if (pdfManager.isOffline(pdf.link) && seenLinks.add(pdf.link)) {
                        val file = pdfManager.fileFor(pdf.link)
                        entries.add(
                            OfflinePdfEntry(
                                categoryKey = catMeta.key,
                                categoryTitle = catMeta.title,
                                subjectKey = subMeta.key,
                                subjectTitle = subMeta.name,
                                pdf = pdf,
                                fileSizeBytes = file.length(),
                                lastModifiedMs = file.lastModified(),
                                pageCount = pdfManager.cachedPageCount(pdf.link)
                            )
                        )
                    }
                }
            }
        }
        return entries
    }

    private fun cleanupUnusedLinks(candidates: List<String>) {
        if (candidates.isEmpty()) return
        val used = store.allUsedLinks()
        candidates.filter { it.isNotBlank() && it !in used }
            .forEach { pdfManager.deleteOffline(it) }
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_ADMIN_UNLOCKED = "admin_unlocked"
        private const val KEY_ADMIN_EMAIL = "saved_admin_email"
    }
}
