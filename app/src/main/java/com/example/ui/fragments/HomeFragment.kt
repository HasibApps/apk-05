package com.hasib.guide.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.hasib.guide.R
import com.hasib.guide.data.CategoryMeta
import com.hasib.guide.databinding.FragmentHomeBinding
import com.hasib.guide.ui.DialogHelper
import com.hasib.guide.ui.MainViewModel
import com.hasib.guide.ui.adapters.CategoryGridAdapter
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val spanCount = if (resources.configuration.screenWidthDp >= 600) 3 else 2
        val adapter = CategoryGridAdapter(
            onCategoryClick = { catMeta -> viewModel.openCategory(catMeta.key) },
            onCategoryLongClick = { catMeta ->
                protectAdmin { openSingleCategoryEditor(catMeta) }
            }
        )
        binding.categoriesRecycler.layoutManager = GridLayoutManager(requireContext(), spanCount)
        binding.categoriesRecycler.adapter = adapter

        binding.btnEditCategories.setOnClickListener {
            protectAdmin { openCategoryManager() }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    adapter.submitList(state.categoryMetas)
                    binding.homeLoading.visibility = if (state.isLoading) View.VISIBLE else View.GONE
                    binding.homeAdminBadge.visibility =
                        if (state.adminMode) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun openCategoryManager() {
        DialogHelper.showCategoryManagerDialog(
            context = requireContext(),
            itemsProvider = { viewModel.uiState.value.categoryMetas },
            onAdd = { tag, title, subtitle -> viewModel.addCategory(tag, title, subtitle) },
            onUpdate = { key, tag, title, subtitle ->
                viewModel.updateCategory(key, tag, title, subtitle)
            },
            onDelete = { key -> viewModel.deleteCategory(key) }
        )
    }

    private fun openSingleCategoryEditor(catMeta: CategoryMeta) {
        DialogHelper.showEditCategoryDialog(requireContext(), catMeta) { tag, title, subtitle ->
            viewModel.updateCategory(catMeta.key, tag, title, subtitle)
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
