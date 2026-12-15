package com.hasib.guide.ui.fragments

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.data.PdfItem
import com.hasib.guide.databinding.FragmentSubjectDetailBinding
import com.hasib.guide.ui.DialogHelper
import com.hasib.guide.ui.MainUiState
import com.hasib.guide.ui.MainViewModel
import com.hasib.guide.ui.adapters.PdfAdapter
import com.hasib.guide.ui.adapters.PdfCardUi
import com.hasib.guide.ui.pdf.OnlinePdfActivity
import com.hasib.guide.ui.pdf.PdfActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale

class SubjectDetailFragment : Fragment() {

    private var _binding: FragmentSubjectDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    private lateinit var pdfAdapter: PdfAdapter
    private var pendingDownload: Pair<String, String>? = null

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            pendingDownload?.let { (link, title) ->
                pendingDownload = null
                startDownloadAndShowSheet(link, title)
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSubjectDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    viewModel.closeSubject()
                }
            }
        )

        pdfAdapter = PdfAdapter(
            onReadClick = { card -> handleReadClick(card) },
            onBookmarkClick = { card -> viewModel.toggleFav(card.pdf.index) },
            onMoreClick = { anchor, card -> showPdfMenu(anchor, card) },
            onNeedThumbnail = { link -> viewModel.ensureThumbnail(link) }
        )
        binding.pdfRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.pdfRecycler.adapter = pdfAdapter

        binding.btnBack.setOnClickListener { viewModel.closeSubject() }
        binding.btnSubjectMenu.setOnClickListener { showSubjectMenu(it) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(viewModel.uiState, viewModel.thumbnails) { state, thumbs ->
                    state to thumbs
                }.collect { (state, thumbs) ->
                    render(state, thumbs)
                }
            }
        }
    }

    private fun render(
        state: MainUiState,
        thumbs: Map<String, com.hasib.guide.data.PdfThumbnailResult>
    ) {
        val subjectKey = state.selectedSubject ?: return
        val subjectData = state.subjects[subjectKey] ?: return
        val pdfs = subjectData.pdfs

        binding.subjectTitle.text = viewModel.subjectTitleFor(state.activeCategoryKey, subjectKey)
        binding.pdfCountSubtitle.text =
            getString(R.string.pdf_count_format, BengaliFormatter.digits(pdfs.size))

        val pdfManager = viewModel.repository.pdfManager
        val uiCards = pdfs.map { pdf ->
            if (pdfManager.isLink(pdf.link)) {
                viewModel.ensureRemoteMetaIfNeeded(pdf)
            }
            val offline = pdfManager.isOffline(pdf.link)
            val file = if (offline) pdfManager.fileFor(pdf.link) else null
            PdfCardUi(
                pdf = pdf,
                isOffline = offline,
                isValidLink = pdfManager.isLink(pdf.link),
                downloadInfo = state.downloadProgress[pdf.link],
                fileSizeBytes = file?.length() ?: 0L,
                lastModifiedMs = file?.lastModified() ?: 0L,
                breadcrumb = null,
                thumbnail = thumbs[pdf.link],
                showMoreButton = state.adminMode
            )
        }
        pdfAdapter.submitList(uiCards)
        binding.emptyState.visibility = if (uiCards.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun handleReadClick(card: PdfCardUi) {
        val pdfManager = viewModel.repository.pdfManager
        when {
            pdfManager.isOffline(card.pdf.link) -> {
                startActivity(
                    Intent(requireContext(), PdfActivity::class.java)
                        .putExtra(PdfActivity.EXTRA_PATH, pdfManager.fileFor(card.pdf.link).path)
                        .putExtra(PdfActivity.EXTRA_TITLE, card.pdf.title)
                )
            }
            card.downloadInfo != null -> {
                showDownloadSheet(card.pdf.link, card.pdf.title)
            }
            pdfManager.isLink(card.pdf.link) -> {
                requestNotificationAndDownload(card.pdf.link, card.pdf.title)
            }
            else -> showToast(R.string.link_not_set)
        }
    }

    private fun requestNotificationAndDownload(link: String, title: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingDownload = link to title
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        startDownloadAndShowSheet(link, title)
    }

    private fun startDownloadAndShowSheet(link: String, title: String) {
        if (viewModel.downloadPdf(link, title)) {
            showDownloadSheet(link, title)
        }
    }

    private fun showDownloadSheet(link: String, title: String) {
        if (childFragmentManager.findFragmentByTag(DownloadBottomSheetDialogFragment.TAG) != null) {
            return
        }
        DownloadBottomSheetDialogFragment.newInstance(link, title)
            .show(childFragmentManager, DownloadBottomSheetDialogFragment.TAG)
    }

    private fun showSubjectMenu(anchor: View) {
        val state = viewModel.uiState.value
        val subjectKey = state.selectedSubject ?: return
        val displayTitle = viewModel.subjectTitleFor(state.activeCategoryKey, subjectKey)
        val pdfs = state.subjects[subjectKey]?.pdfs.orEmpty()
        val popup = PopupMenu(requireContext(), anchor)
        fun adminLabel(resId: Int): String {
            val base = getString(resId)
            return if (state.adminMode) base else getString(R.string.locked_suffix, base)
        }
        popup.menu.add(0, 1, 0, R.string.btn_notes)
        popup.menu.add(0, 2, 0, adminLabel(R.string.tool_add_pdf))
        popup.menu.add(0, 3, 0, adminLabel(R.string.tool_smart_links))
        popup.menu.add(0, 4, 0, adminLabel(R.string.tool_title_mapping))
        if (pdfs.isNotEmpty()) {
            popup.menu.add(0, 5, 0, adminLabel(R.string.btn_delete_all))
        }

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> {
                    val currentNotes = state.subjects[subjectKey]?.notes.orEmpty()
                    DialogHelper.showBulkInput(
                        context = requireContext(),
                        title = getString(R.string.notes_dialog_title, displayTitle),
                        hint = getString(R.string.notes_hint),
                        initialValue = currentNotes,
                        allowEmptySave = true
                    ) { updated -> viewModel.updateNotes(subjectKey, updated) }
                }
                2 -> protectAdmin { showAddPdfDialog() }
                3 -> protectAdmin { openSmartLinkMapping(pdfs) }
                4 -> protectAdmin { openTitleMapping(pdfs) }
                5 -> protectAdmin {
                    DialogHelper.showConfirm(
                        context = requireContext(),
                        message = getString(
                            R.string.confirm_delete_all_pdfs,
                            BengaliFormatter.digits(pdfs.size)
                        )
                    ) { viewModel.clearPdfs() }
                }
            }
            true
        }
        popup.show()
    }

    private fun showPdfMenu(anchor: View, card: PdfCardUi) {
        val pdf = card.pdf
        val popup = PopupMenu(requireContext(), anchor)
        if (card.isValidLink && !card.isOffline) {
            popup.menu.add(0, 6, 0, R.string.menu_open_online)
        }
        popup.menu.add(
            0, 1, 0,
            if (pdf.done) R.string.menu_mark_remaining else R.string.menu_mark_done
        )
        popup.menu.add(
            0, 2, 0,
            if (pdf.fav) R.string.menu_fav_remove else R.string.menu_fav_add
        )
        if (card.isOffline) {
            popup.menu.add(0, 3, 0, R.string.menu_delete_offline)
        }
        popup.menu.add(0, 4, 0, R.string.menu_edit_pdf)
        popup.menu.add(0, 5, 0, R.string.menu_delete_from_list)

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                6 -> startActivity(
                    Intent(requireContext(), OnlinePdfActivity::class.java)
                        .putExtra(OnlinePdfActivity.EXTRA_LINK, pdf.link)
                        .putExtra(OnlinePdfActivity.EXTRA_TITLE, pdf.title)
                )
                1 -> viewModel.toggleDone(pdf.index)
                2 -> viewModel.toggleFav(pdf.index)
                3 -> viewModel.deleteOfflinePdf(pdf.link)
                4 -> protectAdmin {
                    DialogHelper.showEditPdf(
                        context = requireContext(),
                        scope = viewLifecycleOwner.lifecycleScope,
                        initialTitle = pdf.title,
                        initialLink = pdf.link,
                        onLookupMeta = { link -> viewModel.lookupRemotePdfMeta(link) },
                        onInvalidInput = { showToast(R.string.toast_enter_title) }
                    ) { newTitle, newLink ->
                        viewModel.updatePdf(pdf.index, newTitle, newLink)
                    }
                }
                5 -> protectAdmin {
                    DialogHelper.showConfirm(
                        context = requireContext(),
                        message = getString(R.string.confirm_delete_single)
                    ) {
                        viewModel.deletePdf(pdf.index)
                    }
                }
            }
            true
        }
        popup.show()
    }

    private fun showAddPdfDialog() {
        DialogHelper.showEditPdf(
            context = requireContext(),
            scope = viewLifecycleOwner.lifecycleScope,
            initialTitle = null,
            initialLink = null,
            onLookupMeta = { link -> viewModel.lookupRemotePdfMeta(link) },
            onInvalidInput = { showToast(R.string.toast_enter_title) }
        ) { title, link ->
            viewModel.addPdf(title, link)
        }
    }

    private fun openSmartLinkMapping(list: List<PdfItem>) {
        val initial = list.mapIndexed { index, item ->
            String.format(Locale.US, "%02d#", index + 1) + item.link.ifBlank { "N/A" }
        }.joinToString("\n")
        DialogHelper.showBulkInput(
            context = requireContext(),
            title = getString(R.string.dialog_smart_link_mapping),
            hint = getString(R.string.hint_smart_link_mapping),
            initialValue = initial
        ) { raw ->
            val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isNotEmpty()) viewModel.mapLinks(lines)
        }
    }

    private fun openTitleMapping(list: List<PdfItem>) {
        val initial = list.joinToString("\n") { it.title }
        DialogHelper.showBulkInput(
            context = requireContext(),
            title = getString(R.string.dialog_title_mapping),
            hint = getString(R.string.hint_title_mapping),
            initialValue = initial
        ) { raw ->
            val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isNotEmpty()) viewModel.mapTitles(lines)
        }
    }

    private fun protectAdmin(action: () -> Unit) {
        if (viewModel.uiState.value.adminMode) {
            action()
        } else {
            DialogHelper.showAdminLogin(
                context = requireContext(),
                savedEmail = viewModel.savedAdminEmail(),
                onVerify = { email, pw -> viewModel.verifyAndEnableAdmin(email, pw) },
                onWrongCredentials = { showToast(R.string.admin_wrong_password) },
                onSuccess = {
                    showToast(R.string.admin_enabled)
                    action()
                }
            )
        }
    }

    private fun showToast(resId: Int) {
        Toast.makeText(requireContext(), resId, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
