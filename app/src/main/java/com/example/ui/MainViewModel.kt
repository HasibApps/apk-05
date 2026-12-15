package com.hasib.guide.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.hasib.guide.HscGuideApp
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.data.CategoryMeta
import com.hasib.guide.data.DownloadEvent
import com.hasib.guide.data.DownloadProgressInfo
import com.hasib.guide.data.GuideRepository
import com.hasib.guide.data.GuideStore
import com.hasib.guide.data.MainTab
import com.hasib.guide.data.OfflinePdfEntry
import com.hasib.guide.data.PdfItem
import com.hasib.guide.data.PdfThumbnailResult
import com.hasib.guide.data.RemotePdfMeta
import com.hasib.guide.data.SubjectCardMeta
import com.hasib.guide.data.SubjectData
import com.hasib.guide.data.ThemeMode
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

sealed interface UiMessage {
    data class Plain(val text: String) : UiMessage
    data class Res(val resId: Int, val args: List<Any> = emptyList()) : UiMessage
}

data class MainUiState(
    val isLoading: Boolean = true,
    val activeTab: MainTab = MainTab.HOME,
    val selectedCategory: String? = null,
    val selectedSubject: String? = null,
    val offlineSearchQuery: String = "",
    val adminMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val categoryMetas: List<CategoryMeta> = emptyList(),
    val subjectsByCategory: Map<String, List<SubjectCardMeta>> = emptyMap(),
    val categories: Map<String, Map<String, SubjectData>> = emptyMap(),
    val offlineEntries: List<OfflinePdfEntry> = emptyList(),
    val downloadProgress: Map<String, DownloadProgressInfo> = emptyMap(),
    val offlineVersion: Int = 0
) {
    val activeCategoryKey: String
        get() = selectedCategory ?: categoryMetas.firstOrNull()?.key ?: GuideStore.DEFAULT_CATEGORY

    val subjects: Map<String, SubjectData>
        get() = categories[activeCategoryKey].orEmpty()

    val activeSubjectMetas: List<SubjectCardMeta>
        get() = subjectsByCategory[activeCategoryKey].orEmpty()
}

class MainViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    val repository: GuideRepository = (application as HscGuideApp).repository

    private val _isLoading = MutableStateFlow(true)
    private val _activeTab = MutableStateFlow(
        MainTab.entries.getOrElse(savedStateHandle.get<Int>(KEY_TAB) ?: 0) { MainTab.HOME }
    )
    private val _selectedCategory = MutableStateFlow(savedStateHandle.get<String>(KEY_CATEGORY))
    private val _selectedSubject = MutableStateFlow(savedStateHandle.get<String>(KEY_SUBJECT))
    private val _offlineSearchQuery =
        MutableStateFlow(savedStateHandle.get<String>(KEY_OFFLINE_QUERY) ?: "")
    private val _adminMode = MutableStateFlow(
        repository.isAdminUnlocked() || (savedStateHandle.get<Boolean>(KEY_ADMIN) ?: false)
    )
    private val _offlineVersion = MutableStateFlow(0)

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 16)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    private val _thumbnails = MutableStateFlow<Map<String, PdfThumbnailResult>>(emptyMap())
    val thumbnails: StateFlow<Map<String, PdfThumbnailResult>> = _thumbnails.asStateFlow()

    private val thumbInFlight = ConcurrentHashMap.newKeySet<String>()
    private val metaCheckedLinks = ConcurrentHashMap.newKeySet<String>()
    private val metaCache = ConcurrentHashMap<String, RemotePdfMeta>()

    private val selectionFlow = combine(
        _activeTab,
        _selectedCategory,
        _selectedSubject
    ) { tab, category, subject ->
        Triple(tab, category, subject)
    }

    private val navFlow = combine(
        _isLoading,
        selectionFlow,
        _offlineSearchQuery,
        _adminMode
    ) { loading, selection, offlineQuery, admin ->
        NavSnapshot(
            isLoading = loading,
            tab = selection.first,
            category = selection.second,
            subject = selection.third,
            offlineQuery = offlineQuery,
            admin = admin
        )
    }

    private val metaFlow = combine(
        repository.categoryMetas,
        repository.subjectsByCategory
    ) { catMetas, subMap ->
        catMetas to subMap
    }

    private val dataFlow = combine(
        repository.categories,
        repository.downloadProgress,
        repository.themeMode,
        _offlineVersion,
        metaFlow
    ) { categories, progress, theme, offlineVer, metas ->
        DataSnapshot(categories, progress, theme, offlineVer, metas.first, metas.second)
    }

    val uiState: StateFlow<MainUiState> = combine(navFlow, dataFlow) { nav, data ->
        val offlineEntries = repository.collectOfflineEntries(
            data.categories,
            data.categoryMetas,
            data.subjectsByCategory
        )
        MainUiState(
            isLoading = nav.isLoading,
            activeTab = nav.tab,
            selectedCategory = nav.category,
            selectedSubject = nav.subject,
            offlineSearchQuery = nav.offlineQuery,
            adminMode = nav.admin,
            themeMode = data.theme,
            categoryMetas = data.categoryMetas,
            subjectsByCategory = data.subjectsByCategory,
            categories = data.categories,
            offlineEntries = offlineEntries,
            downloadProgress = data.progress,
            offlineVersion = data.offlineVersion
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            _isLoading.value = false
        }
        viewModelScope.launch {
            repository.downloadEvents.collect { event ->
                handleDownloadEvent(event)
            }
        }
    }

    fun categoryMetaFor(key: String?): CategoryMeta? {
        val list = uiState.value.categoryMetas
        return list.firstOrNull { it.key == key }
            ?: list.firstOrNull { it.key == GuideStore.DEFAULT_CATEGORY }
            ?: list.firstOrNull()
    }

    fun subjectTitleFor(categoryKey: String, subjectKey: String): String {
        val list = uiState.value.subjectsByCategory[categoryKey].orEmpty()
        return list.firstOrNull { it.key == subjectKey }?.name ?: subjectKey
    }

    private fun handleDownloadEvent(event: DownloadEvent) {
        when {
            event.noInternet -> _messages.tryEmit(UiMessage.Res(R.string.toast_no_internet))
            event.cancelled -> _messages.tryEmit(UiMessage.Res(R.string.toast_download_cancelled))
            event.success -> {
                _offlineVersion.value += 1
                _messages.tryEmit(UiMessage.Res(R.string.toast_download_success))
                ensureThumbnail(event.link, forceLocalRefresh = true)
            }
            else -> _messages.tryEmit(UiMessage.Res(R.string.toast_download_failed))
        }
    }

    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
        savedStateHandle[KEY_TAB] = tab.ordinal
        if (tab != MainTab.HOME && (_selectedSubject.value != null || _selectedCategory.value != null)) {
            setSubject(null)
            setCategory(null)
        }
    }

    fun openCategory(categoryKey: String) {
        _activeTab.value = MainTab.HOME
        savedStateHandle[KEY_TAB] = MainTab.HOME.ordinal
        setCategory(categoryKey)
        setSubject(null)
    }

    fun closeCategory() {
        setSubject(null)
        setCategory(null)
    }

    fun openSubject(subjectKey: String) {
        _activeTab.value = MainTab.HOME
        savedStateHandle[KEY_TAB] = MainTab.HOME.ordinal
        if (_selectedCategory.value == null) {
            setCategory(uiState.value.activeCategoryKey)
        }
        setSubject(subjectKey)
    }

    fun closeSubject() {
        setSubject(null)
    }

    private fun setCategory(category: String?) {
        _selectedCategory.value = category
        savedStateHandle[KEY_CATEGORY] = category
    }

    private fun setSubject(subject: String?) {
        _selectedSubject.value = subject
        savedStateHandle[KEY_SUBJECT] = subject
    }

    fun setOfflineSearchQuery(query: String) {
        _offlineSearchQuery.value = query
        savedStateHandle[KEY_OFFLINE_QUERY] = query
    }

    fun savedAdminEmail(): String? = repository.savedAdminEmail()

    fun verifyAndEnableAdmin(email: String, password: String): Boolean {
        val ok = GuideStore.verifyAdmin(email, password)
        if (ok) {
            repository.setAdminUnlocked(true, email)
            _adminMode.value = true
            savedStateHandle[KEY_ADMIN] = true
        }
        return ok
    }

    fun disableAdmin() {
        repository.setAdminUnlocked(false)
        _adminMode.value = false
        savedStateHandle[KEY_ADMIN] = false
        _messages.tryEmit(UiMessage.Res(R.string.admin_disabled))
    }

    fun setThemeMode(mode: ThemeMode) {
        repository.setThemeMode(mode)
    }

    fun addCategory(tag: String, title: String, subtitle: String) {
        viewModelScope.launch {
            repository.addCategory(tag, title, subtitle)
            _messages.tryEmit(UiMessage.Res(R.string.toast_card_added))
        }
    }

    fun updateCategory(key: String, tag: String, title: String, subtitle: String) {
        viewModelScope.launch {
            repository.updateCategory(key, tag, title, subtitle)
            _messages.tryEmit(UiMessage.Res(R.string.toast_card_updated))
        }
    }

    fun deleteCategory(key: String) {
        viewModelScope.launch {
            val deleted = repository.deleteCategory(key)
            if (deleted) {
                if (_selectedCategory.value == key) {
                    setSubject(null)
                    setCategory(null)
                }
                _offlineVersion.value += 1
                _messages.tryEmit(UiMessage.Res(R.string.toast_card_deleted))
            } else {
                _messages.tryEmit(UiMessage.Res(R.string.cannot_delete_last_category))
            }
        }
    }

    fun addSubject(categoryKey: String, title: String, subtitle: String) {
        viewModelScope.launch {
            repository.addSubject(categoryKey, title, subtitle)
            _messages.tryEmit(UiMessage.Res(R.string.toast_card_added))
        }
    }

    fun updateSubject(categoryKey: String, subjectKey: String, title: String, subtitle: String) {
        viewModelScope.launch {
            repository.updateSubject(categoryKey, subjectKey, title, subtitle)
            _messages.tryEmit(UiMessage.Res(R.string.toast_card_updated))
        }
    }

    fun deleteSubject(categoryKey: String, subjectKey: String) {
        viewModelScope.launch {
            val deleted = repository.deleteSubject(categoryKey, subjectKey)
            if (deleted) {
                if (_selectedSubject.value == subjectKey) {
                    setSubject(null)
                }
                _offlineVersion.value += 1
                _messages.tryEmit(UiMessage.Res(R.string.toast_card_deleted))
            } else {
                _messages.tryEmit(UiMessage.Res(R.string.cannot_delete_last_category))
            }
        }
    }

    fun downloadPdf(link: String, title: String): Boolean {
        if (!repository.pdfManager.isLink(link)) {
            _messages.tryEmit(UiMessage.Res(R.string.link_not_set))
            return false
        }
        if (!repository.pdfManager.isNetworkAvailable()) {
            _messages.tryEmit(UiMessage.Res(R.string.toast_no_internet))
            return false
        }
        ensureThumbnail(link)
        repository.pdfManager.download(link, title)
        return true
    }

    fun cancelDownload(link: String) {
        repository.pdfManager.cancelDownload(link)
    }

    fun deleteOfflinePdf(link: String) {
        viewModelScope.launch {
            repository.pdfManager.deleteOffline(link)
            _thumbnails.value = _thumbnails.value - link
            _offlineVersion.value += 1
        }
    }

    fun ensureThumbnail(link: String, forceLocalRefresh: Boolean = false) {
        if (link.isBlank()) return
        val pdfManager = repository.pdfManager
        val offline = pdfManager.isOffline(link)
        if (!offline && !pdfManager.isLink(link)) return

        val existing = _thumbnails.value[link]
        if (!forceLocalRefresh && existing?.bitmap != null) {
            if (!offline || existing.pageCount != null) return
        }
        val key = if (forceLocalRefresh) "$link#local" else link
        if (!thumbInFlight.add(key)) return

        viewModelScope.launch {
            try {
                val result = pdfManager.loadThumbnail(link, forceLocalRefresh)
                if (result.bitmap != null || result.pageCount != null) {
                    _thumbnails.value = _thumbnails.value + (link to result)
                }
            } finally {
                thumbInFlight.remove(key)
            }
        }
    }

    suspend fun lookupRemotePdfMeta(link: String): RemotePdfMeta? {
        if (!repository.pdfManager.isLink(link)) return null
        ensureThumbnail(link)
        metaCache[link]?.let { return it }
        val fetched = repository.pdfManager.fetchRemoteMeta(link)
        if (fetched != null) {
            metaCache[link] = fetched
        }
        return fetched
    }

    fun ensureRemoteMetaIfNeeded(pdf: PdfItem) {
        val link = pdf.link
        if (!repository.pdfManager.isLink(link)) return
        val app = getApplication<Application>()
        val fetchingLabel = app.getString(R.string.fetching_drive_title)
        val needsTitle = pdf.title.isBlank() ||
            pdf.title == fetchingLabel ||
            Regex("^পিডিএফ\\s+[০-৯0-9]+$").matches(pdf.title.trim())
        val needsSize = pdf.sizeBytes <= 0L
        if (!needsTitle && !needsSize) return
        if (!metaCheckedLinks.add(link)) return

        viewModelScope.launch {
            val meta = lookupRemotePdfMeta(link) ?: return@launch
            repository.updatePdfMetaByLink(
                link = link,
                title = meta.title,
                sizeBytes = meta.sizeBytes,
                onlyIfPlaceholderTitle = true,
                placeholderTitles = setOf(fetchingLabel)
            )
        }
    }

    fun toggleDone(pdfIndex: Int) {
        val state = uiState.value
        val s = state.selectedSubject ?: return
        val cat = state.activeCategoryKey
        viewModelScope.launch {
            repository.toggleDone(cat, s, pdfIndex)
        }
    }

    fun toggleFav(pdfIndex: Int) {
        val state = uiState.value
        val s = state.selectedSubject ?: return
        val cat = state.activeCategoryKey
        viewModelScope.launch {
            repository.toggleFav(cat, s, pdfIndex)
        }
    }

    fun addPdf(rawTitle: String, rawLink: String) {
        val state = uiState.value
        val s = state.selectedSubject ?: return
        val cat = state.activeCategoryKey
        val title = rawTitle.trim()
        val link = rawLink.trim()
        val app = getApplication<Application>()
        val fetchingLabel = app.getString(R.string.fetching_drive_title)
        val cachedMeta = metaCache[link]

        val cachedTitle = cachedMeta?.title?.takeIf { it.isNotBlank() }
        val initialTitle = when {
            title.isNotEmpty() -> title
            cachedTitle != null -> cachedTitle
            repository.pdfManager.isLink(link) -> fetchingLabel
            else -> app.getString(R.string.default_pdf_name, BengaliFormatter.digits(1))
        }
        val initialSize = cachedMeta?.sizeBytes ?: 0L

        viewModelScope.launch {
            val addedIndex = repository.addPdf(cat, s, initialTitle, link, initialSize)
            if (repository.pdfManager.isLink(link)) {
                ensureThumbnail(link)
                if (title.isEmpty() || initialSize <= 0L) {
                    val meta = lookupRemotePdfMeta(link)
                    val resolvedTitle = title.ifEmpty {
                        meta?.title ?: app.getString(
                            R.string.default_pdf_name,
                            BengaliFormatter.digits(maxOf(1, addedIndex + 1))
                        )
                    }
                    repository.updatePdfMetaByLink(
                        link = link,
                        title = resolvedTitle,
                        sizeBytes = meta?.sizeBytes ?: 0L,
                        onlyIfPlaceholderTitle = title.isNotEmpty(),
                        placeholderTitles = setOf(fetchingLabel)
                    )
                }
            }
        }
    }

    fun updatePdf(index: Int, rawTitle: String, rawLink: String) {
        val state = uiState.value
        val s = state.selectedSubject ?: return
        val cat = state.activeCategoryKey
        val title = rawTitle.trim()
        val link = rawLink.trim()
        val app = getApplication<Application>()
        val fetchingLabel = app.getString(R.string.fetching_drive_title)
        val cachedMeta = metaCache[link]
        val cachedTitle = cachedMeta?.title?.takeIf { it.isNotBlank() }
        val initialTitle = when {
            title.isNotEmpty() -> title
            cachedTitle != null -> cachedTitle
            repository.pdfManager.isLink(link) -> fetchingLabel
            else -> app.getString(R.string.default_pdf_name, BengaliFormatter.digits(index + 1))
        }

        viewModelScope.launch {
            repository.updatePdf(cat, s, index, initialTitle, link)
            _offlineVersion.value += 1
            if (repository.pdfManager.isLink(link)) {
                ensureThumbnail(link)
                val meta = lookupRemotePdfMeta(link)
                val resolvedTitle = title.ifEmpty {
                    meta?.title ?: app.getString(
                        R.string.default_pdf_name,
                        BengaliFormatter.digits(index + 1)
                    )
                }
                repository.updatePdfMetaByLink(
                    link = link,
                    title = resolvedTitle,
                    sizeBytes = meta?.sizeBytes ?: 0L,
                    onlyIfPlaceholderTitle = title.isNotEmpty(),
                    placeholderTitles = setOf(fetchingLabel)
                )
            }
        }
    }

    fun deletePdf(index: Int) {
        val state = uiState.value
        val s = state.selectedSubject ?: return
        val cat = state.activeCategoryKey
        viewModelScope.launch {
            repository.deletePdf(cat, s, index)
            _offlineVersion.value += 1
        }
    }

    fun clearPdfs() {
        val state = uiState.value
        val s = state.selectedSubject ?: return
        val cat = state.activeCategoryKey
        viewModelScope.launch {
            repository.clearPdfs(cat, s)
            _offlineVersion.value += 1
        }
    }

    fun mapLinks(lines: List<String>) {
        val state = uiState.value
        val s = state.selectedSubject ?: return
        val cat = state.activeCategoryKey
        val app = getApplication<Application>()
        viewModelScope.launch {
            repository.mapLinks(cat, s, lines) { n ->
                app.getString(R.string.default_pdf_name, BengaliFormatter.digits(n))
            }
            _offlineVersion.value += 1
            val pdfs = repository.categories.value[cat]?.get(s)?.pdfs.orEmpty()
            for (pdf in pdfs) {
                if (repository.pdfManager.isLink(pdf.link)) {
                    ensureThumbnail(pdf.link)
                    metaCheckedLinks.remove(pdf.link)
                    async { ensureRemoteMetaIfNeeded(pdf) }
                }
            }
        }
    }

    fun mapTitles(lines: List<String>) {
        val state = uiState.value
        val s = state.selectedSubject ?: return
        val cat = state.activeCategoryKey
        viewModelScope.launch {
            repository.mapTitles(cat, s, lines)
        }
    }

    fun updateNotes(subject: String, notes: String, categoryKey: String? = null) {
        val cat = categoryKey ?: uiState.value.activeCategoryKey
        viewModelScope.launch {
            repository.updateNotes(cat, subject, notes)
            _messages.tryEmit(UiMessage.Res(R.string.notes_saved))
        }
    }

    suspend fun exportJson(): String = repository.exportJson()

    fun importJson(text: String) {
        viewModelScope.launch {
            try {
                repository.importJson(text)
                _offlineVersion.value += 1
                _messages.tryEmit(UiMessage.Res(R.string.toast_json_imported))
            } catch (_: Exception) {
                _messages.tryEmit(UiMessage.Res(R.string.toast_json_import_failed))
            }
        }
    }

    fun clearThumbnailCache() {
        viewModelScope.launch {
            repository.pdfManager.clearThumbnailCache()
            _thumbnails.value = emptyMap()
            _messages.tryEmit(UiMessage.Res(R.string.settings_cache_cleared))
        }
    }

    fun totalOfflineBytes(): Long = repository.pdfManager.totalOfflineBytes()

    private data class NavSnapshot(
        val isLoading: Boolean,
        val tab: MainTab,
        val category: String?,
        val subject: String?,
        val offlineQuery: String,
        val admin: Boolean
    )

    private data class DataSnapshot(
        val categories: Map<String, Map<String, SubjectData>>,
        val progress: Map<String, DownloadProgressInfo>,
        val theme: ThemeMode,
        val offlineVersion: Int,
        val categoryMetas: List<CategoryMeta>,
        val subjectsByCategory: Map<String, List<SubjectCardMeta>>
    )

    companion object {
        private const val KEY_TAB = "tab"
        private const val KEY_CATEGORY = "category"
        private const val KEY_SUBJECT = "subject"
        private const val KEY_OFFLINE_QUERY = "offline_query"
        private const val KEY_ADMIN = "admin"
    }
}
