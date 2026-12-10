package com.hasib.guide.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.data.SubjectCardMeta
import com.hasib.guide.databinding.FragmentCategorySubjectsBinding
import com.hasib.guide.ui.DialogHelper
import com.hasib.guide.ui.MainViewModel
import com.hasib.guide.ui.adapters.SubjectGridAdapter
import com.hasib.guide.ui.adapters.SubjectGridItem
import kotlinx.coroutines.launch

class CategorySubjectsFragment : Fragment() {

    private var _binding: FragmentCategorySubjectsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCategorySubjectsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    viewModel.closeCategory()
                }
            }
        )

        binding.btnCategoryBack.setOnClickListener {
            viewModel.closeCategory()
        }

        val spanCount = if (resources.configuration.screenWidthDp >= 600) 3 else 2
        val adapter = SubjectGridAdapter(
            onSubjectClick = { subMeta -> viewModel.openSubject(subMeta.key) },
            onSubjectLongClick = { subMeta ->
                protectAdmin { openSingleSubjectEditor(subMeta) }
            }
        )
        binding.subjectsRecycler.layoutManager = GridLayoutManager(requireContext(), spanCount)
        binding.subjectsRecycler.adapter = adapter

        binding.btnEditSubjects.setOnClickListener {
            protectAdmin { openSubjectManager() }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    val catMeta = viewModel.categoryMetaFor(state.selectedCategory)
                    binding.categoryTitle.text =
                        catMeta?.title ?: getString(R.string.cat_acs_compact_2027)
                    val subjectsMap = state.subjects
                    val items = state.activeSubjectMetas.map { subMeta ->
                        val count = subjectsMap[subMeta.key]?.pdfs?.size ?: 0
                        SubjectGridItem(meta = subMeta, pdfCount = count)
                    }
                    adapter.submitList(items)
                    binding.categoryLoading.visibility =
                        if (state.isLoading) View.VISIBLE else View.GONE
                    binding.adminBadge.visibility =
                        if (state.adminMode) View.VISIBLE else View.GONE

                    val pdfManager = viewModel.repository.pdfManager
                    val offlineInCategory = subjectsMap.values.sumOf { sub ->
                        sub.pdfs.count { pdfManager.isOffline(it.link) }
                    }
                    val doneInCategory = subjectsMap.values.sumOf { sub ->
                        sub.pdfs.count { it.done }
                    }
                    binding.categoryStats.text = getString(
                        R.string.home_stats_format,
                        BengaliFormatter.digits(offlineInCategory),
                        BengaliFormatter.digits(doneInCategory)
                    )
                }
            }
        }
    }

    private fun openSubjectManager() {
        val state = viewModel.uiState.value
        val catKey = state.activeCategoryKey
        val catTitle = viewModel.categoryMetaFor(catKey)?.title ?: ""
        DialogHelper.showSubjectManagerDialog(
            context = requireContext(),
            categoryTitle = catTitle,
            itemsProvider = { viewModel.uiState.value.activeSubjectMetas },
            onAdd = { title, subtitle -> viewModel.addSubject(catKey, title, subtitle) },
            onUpdate = { subKey, title, subtitle ->
                viewModel.updateSubject(catKey, subKey, title, subtitle)
            },
            onDelete = { subKey -> viewModel.deleteSubject(catKey, subKey) }
        )
    }

    private fun openSingleSubjectEditor(subMeta: SubjectCardMeta) {
        val catKey = viewModel.uiState.value.activeCategoryKey
        DialogHelper.showEditSubjectDialog(requireContext(), subMeta) { title, subtitle ->
            viewModel.updateSubject(catKey, subMeta.key, title, subtitle)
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
                onWrongCredentials = {
                    Toast.makeText(
                        requireContext(),
                        R.string.admin_wrong_password,
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onSuccess = {
                    Toast.makeText(requireContext(), R.string.admin_enabled, Toast.LENGTH_SHORT).show()
                    action()
                }
            )
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
