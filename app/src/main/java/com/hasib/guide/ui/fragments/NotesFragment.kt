package com.hasib.guide.ui.fragments

import android.os.Bundle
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
import com.hasib.guide.databinding.FragmentNotesBinding
import com.hasib.guide.ui.DialogHelper
import com.hasib.guide.ui.MainViewModel
import com.hasib.guide.ui.adapters.NoteSubjectUi
import com.hasib.guide.ui.adapters.NotesSubjectAdapter
import kotlinx.coroutines.launch

class NotesFragment : Fragment() {

    private var _binding: FragmentNotesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNotesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val adapter = NotesSubjectAdapter { item ->
            DialogHelper.showBulkInput(
                context = requireContext(),
                title = getString(R.string.notes_dialog_title, item.meta.name),
                hint = getString(R.string.notes_hint),
                initialValue = item.notes,
                allowEmptySave = true
            ) { updated ->
                viewModel.updateNotes(item.meta.key, updated)
            }
        }
        binding.notesRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.notesRecycler.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    val items = state.activeSubjectMetas.map { meta ->
                        NoteSubjectUi(
                            meta = meta,
                            notes = state.subjects[meta.key]?.notes.orEmpty()
                        )
                    }
                    adapter.submitList(items)
                }
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
