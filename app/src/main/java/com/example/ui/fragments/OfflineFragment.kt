package com.hasib.guide.ui.fragments

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.data.PdfThumbnailResult
import com.hasib.guide.databinding.FragmentOfflineBinding
import com.hasib.guide.ui.DialogHelper
import com.hasib.guide.ui.MainUiState
import com.hasib.guide.ui.MainViewModel
import com.hasib.guide.ui.adapters.OfflineCardUi
import com.hasib.guide.ui.adapters.OfflinePdfAdapter
import com.hasib.guide.ui.pdf.PdfActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale

class OfflineFragment : Fragment() {

    private var _binding: FragmentOfflineBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()
    private lateinit var adapter: OfflinePdfAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOfflineBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = OfflinePdfAdapter(
            onOpenClick = { card ->
                val file = viewModel.repository.pdfManager.fileFor(card.entry.pdf.link)
                startActivity(
                    Intent(requireContext(), PdfActivity::class.java)
                        .putExtra(PdfActivity.EXTRA_PATH, file.path)
                        .putExtra(PdfActivity.EXTRA_TITLE, card.entry.pdf.title)
                )
            },
            onPinClick = { card ->
                findOwningSubjectAndToggleFav(card.entry.pdf.link)
            },
            onDeleteClick = { card ->
                DialogHelper.showConfirm(
                    context = requireContext(),
                    message = getString(R.string.confirm_delete_offline, card.entry.pdf.title)
                ) {
                    viewModel.deleteOfflinePdf(card.entry.pdf.link)
                }
            },
            onNeedPageCount = { link ->
                viewModel.ensureThumbnail(link, forceLocalRefresh = true)
            }
        )
        binding.offlineRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.offlineRecycler.adapter = adapter

        binding.offlineSearchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString().orEmpty()
                if (viewModel.uiState.value.offlineSearchQuery != text) {
                    viewModel.setOfflineSearchQuery(text)
                }
            }
        })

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

    private fun findOwningSubjectAndToggleFav(link: String) {
        val state = viewModel.uiState.value
        for ((catKey, subjectsMap) in state.categories) {
            for ((subjectName, subData) in subjectsMap) {
                val match = subData.pdfs.firstOrNull { it.link == link }
                if (match != null) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        viewModel.repository.toggleFav(catKey, subjectName, match.index)
                    }
                    return
                }
            }
        }
    }

    private fun render(
        state: MainUiState,
        thumbs: Map<String, PdfThumbnailResult>
    ) {
        if (binding.offlineSearchInput.text?.toString().orEmpty() != state.offlineSearchQuery) {
            binding.offlineSearchInput.setText(state.offlineSearchQuery)
        }

        val allEntries = state.offlineEntries
        val totalBytes = allEntries.sumOf { it.fileSizeBytes }
        val totalMb = String.format(Locale.US, "%.2f", totalBytes / 1_048_576.0)
        binding.offlineStorageSummary.text = getString(
            R.string.offline_storage_summary,
            BengaliFormatter.digits(allEntries.size),
            totalMb
        )

        val q = state.offlineSearchQuery.trim()
        val shown = if (q.isEmpty()) {
            allEntries
        } else {
            allEntries.filter {
                it.pdf.title.contains(q, ignoreCase = true) ||
                    it.subjectTitle.contains(q, ignoreCase = true) ||
                    it.categoryTitle.contains(q, ignoreCase = true)
            }
        }

        val cards = shown.mapIndexed { idx, entry ->
            OfflineCardUi(
                entry = entry,
                pageCount = thumbs[entry.pdf.link]?.pageCount ?: entry.pageCount,
                paletteIndex = idx
            )
        }
        adapter.submitList(cards)
        binding.offlineEmptyState.visibility = if (cards.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
