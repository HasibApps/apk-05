package com.hasib.guide.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hasib.guide.BuildConfig
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.data.ThemeMode
import com.hasib.guide.databinding.FragmentSettingsBinding
import com.hasib.guide.ui.DialogHelper
import com.hasib.guide.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()
    private var suppressThemeToggle = false

    private val exporter =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri ?: return@registerForActivityResult
            viewLifecycleOwner.lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        val json = viewModel.exportJson()
                        requireContext().contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray())
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                Toast.makeText(
                    requireContext(),
                    if (ok) R.string.toast_json_exported else R.string.toast_json_export_failed,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    private val importer =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri ?: return@registerForActivityResult
            viewLifecycleOwner.lifecycleScope.launch {
                val text = withContext(Dispatchers.IO) {
                    try {
                        requireContext().contentResolver.openInputStream(uri)?.bufferedReader()
                            ?.use { it.readText() }
                    } catch (_: Exception) {
                        null
                    }
                }
                if (text != null) {
                    viewModel.importJson(text)
                } else {
                    Toast.makeText(
                        requireContext(),
                        R.string.toast_json_import_failed,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.aboutVersionText.text =
            getString(R.string.settings_version_format, BuildConfig.VERSION_NAME)

        binding.themeToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressThemeToggle) return@addOnButtonCheckedListener
            val mode = when (checkedId) {
                R.id.btnThemeLight -> ThemeMode.LIGHT
                R.id.btnThemeDark -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
            if (mode != viewModel.uiState.value.themeMode) {
                viewModel.setThemeMode(mode)
                AppCompatDelegate.setDefaultNightMode(mode.nightMode)
            }
        }

        binding.rowAdmin.setOnClickListener {
            if (viewModel.uiState.value.adminMode) {
                viewModel.disableAdmin()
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
                        Toast.makeText(
                            requireContext(),
                            R.string.admin_enabled,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }

        binding.rowExportJson.setOnClickListener {
            exporter.launch("hsc_guide_data.json")
        }

        binding.rowImportJson.setOnClickListener {
            importer.launch(arrayOf("application/json", "*/*"))
        }

        binding.rowClearCache.setOnClickListener {
            viewModel.clearThumbnailCache()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    suppressThemeToggle = true
                    val btnId = when (state.themeMode) {
                        ThemeMode.SYSTEM -> R.id.btnThemeSystem
                        ThemeMode.LIGHT -> R.id.btnThemeLight
                        ThemeMode.DARK -> R.id.btnThemeDark
                    }
                    if (binding.themeToggleGroup.checkedButtonId != btnId) {
                        binding.themeToggleGroup.check(btnId)
                    }
                    suppressThemeToggle = false

                    binding.iconAdminLock.setImageResource(
                        if (state.adminMode) R.drawable.ic_lock_open else R.drawable.ic_lock
                    )
                    binding.adminStatusDesc.setText(
                        if (state.adminMode) R.string.settings_admin_on else R.string.settings_admin_off
                    )

                    val sizeMb = String.format(
                        Locale.US,
                        "%.2f",
                        viewModel.totalOfflineBytes() / 1_048_576.0
                    )
                    val summary = getString(
                        R.string.offline_storage_summary,
                        BengaliFormatter.digits(state.offlineEntries.size),
                        sizeMb
                    )
                    binding.storageSummaryText.text =
                        "$summary • ${getString(R.string.settings_clear_cache_desc)}"
                }
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
