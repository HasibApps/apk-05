package com.hasib.guide.ui.fragments

import android.app.Activity
import android.content.Context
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
import com.hasib.guide.data.DriveBackupManager
import com.hasib.guide.data.ThemeMode
import com.hasib.guide.databinding.FragmentSettingsBinding
import com.hasib.guide.ui.DialogHelper
import com.hasib.guide.ui.MainViewModel
import com.google.android.gms.auth.GoogleAuthException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.IOException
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


    private val signInLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val appCtx = requireContext().applicationContext
            try {
                val acc = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                    .getResult(ApiException::class.java)
                val email = acc.email
                if (email != null) {
                    DriveBackupManager.saveEmail(appCtx, email)
                    Toast.makeText(
                        appCtx,
                        getString(R.string.drive_connected_toast, email),
                        Toast.LENGTH_SHORT
                    ).show()
                    updateDriveStatus()
                }
            } catch (e: ApiException) {
                // 12501 = user cancelled the account chooser
                if (result.resultCode != Activity.RESULT_CANCELED && e.statusCode != 12501) {
                    Toast.makeText(
                        appCtx,
                        getString(R.string.drive_err_signin, e.statusCode),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

    private val consentLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            Toast.makeText(
                requireContext().applicationContext,
                R.string.drive_need_permission,
                Toast.LENGTH_LONG
            ).show()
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

        binding.btnDriveConnect.setOnClickListener { connectDrive() }
        binding.btnDriveBackup.setOnClickListener { backupToDrive() }
        binding.btnDriveRestore.setOnClickListener { restoreFromDrive() }
        updateDriveStatus()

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

    // ---------------- Google Drive ----------------

    private fun updateDriveStatus() {
        val b = _binding ?: return
        val email = DriveBackupManager.savedEmail(requireContext())
        b.driveStatusText.text =
            if (email == null) getString(R.string.drive_status_off)
            else getString(R.string.drive_status_on, email)
    }

    private fun setDriveBusy(busy: Boolean) {
        val b = _binding ?: return
        b.driveProgress.visibility = if (busy) View.VISIBLE else View.GONE
        b.btnDriveConnect.isEnabled = !busy
        b.btnDriveBackup.isEnabled = !busy
        b.btnDriveRestore.isEnabled = !busy
    }

    private fun connectDrive() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DriveBackupManager.SCOPE_DRIVE_FILE))
            .build()
        val client = GoogleSignIn.getClient(requireActivity(), gso)
        // signOut first so the chooser always lists every Google account on the device
        client.signOut().addOnCompleteListener {
            if (isAdded) signInLauncher.launch(client.signInIntent)
        }
    }

    private fun requireDriveEmail(): String? {
        val email = DriveBackupManager.savedEmail(requireContext())
        if (email == null) {
            Toast.makeText(requireContext(), R.string.drive_connect_first, Toast.LENGTH_SHORT).show()
        }
        return email
    }

    private fun backupToDrive() {
        val email = requireDriveEmail() ?: return
        val appCtx = requireContext().applicationContext
        setDriveBusy(true)
        requireActivity().lifecycleScope.launch {
            try {
                val json = viewModel.exportJson()
                val name = DriveBackupManager.backup(appCtx, email, json)
                Toast.makeText(
                    appCtx,
                    appCtx.getString(R.string.drive_backup_success, name),
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: DriveBackupManager.NeedsConsentException) {
                if (isAdded) consentLauncher.launch(e.intent)
            } catch (e: Exception) {
                Toast.makeText(appCtx, driveErrorMessage(appCtx, e), Toast.LENGTH_LONG).show()
            } finally {
                setDriveBusy(false)
            }
        }
    }

    private fun restoreFromDrive() {
        val email = requireDriveEmail() ?: return
        val appCtx = requireContext().applicationContext
        setDriveBusy(true)
        requireActivity().lifecycleScope.launch {
            try {
                val latest = DriveBackupManager.fetchLatest(appCtx, email)
                setDriveBusy(false)
                if (!isAdded) return@launch
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.drive_restore_confirm_title)
                    .setMessage(getString(R.string.drive_restore_confirm_msg, latest.name))
                    .setNegativeButton(R.string.drive_cancel, null)
                    .setPositiveButton(R.string.drive_restore_confirm_yes) { _, _ ->
                        viewModel.importJson(latest.content)
                    }
                    .show()
            } catch (e: DriveBackupManager.NeedsConsentException) {
                if (isAdded) consentLauncher.launch(e.intent)
            } catch (e: Exception) {
                Toast.makeText(appCtx, driveErrorMessage(appCtx, e), Toast.LENGTH_LONG).show()
            } finally {
                setDriveBusy(false)
            }
        }
    }

    private fun driveErrorMessage(ctx: Context, e: Exception): String = when {
        e is DriveBackupManager.NoBackupException -> ctx.getString(R.string.drive_no_backup)
        e is IOException -> ctx.getString(R.string.drive_err_network)
        e is DriveBackupManager.DriveException &&
            e.code == 403 &&
            (e.message.orEmpty().contains("accessNotConfigured") ||
                e.message.orEmpty().contains("has not been used")) ->
            ctx.getString(R.string.drive_err_api_disabled)
        e is GoogleAuthException || e is DriveBackupManager.DriveException ->
            ctx.getString(R.string.drive_err_generic, e.message?.take(160) ?: e.javaClass.simpleName)
        else -> ctx.getString(R.string.drive_err_generic, e.message ?: e.javaClass.simpleName)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
