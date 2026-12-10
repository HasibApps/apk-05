package com.hasib.guide.ui

import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.hasib.guide.R
import com.hasib.guide.data.CategoryMeta
import com.hasib.guide.data.RemotePdfMeta
import com.hasib.guide.data.SubjectCardMeta
import com.hasib.guide.databinding.DialogBulkInputBinding
import com.hasib.guide.databinding.DialogEditCardBinding
import com.hasib.guide.databinding.DialogEditPdfBinding
import com.hasib.guide.databinding.DialogManageCardsBinding
import com.hasib.guide.databinding.DialogSingleInputBinding
import com.hasib.guide.databinding.ItemManageCardRowBinding
import com.hasib.guide.ui.views.CategoryCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object DialogHelper {

    fun showConfirm(
        context: Context,
        message: String,
        onConfirm: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context)
            .setMessage(message)
            .setPositiveButton(R.string.dialog_yes) { _, _ -> onConfirm() }
            .setNegativeButton(R.string.dialog_no, null)
            .show()
    }

    fun showSingleInput(
        context: Context,
        title: String,
        hint: String = "",
        helperText: String? = null,
        initialValue: String = "",
        isPassword: Boolean = false,
        positiveTextRes: Int = R.string.dialog_save,
        onSubmit: (String) -> Unit
    ) {
        val binding = DialogSingleInputBinding.inflate(LayoutInflater.from(context))
        binding.dialogInputLayout.hint = hint
        if (!helperText.isNullOrBlank()) {
            binding.dialogInputLayout.helperText = helperText
        }
        binding.dialogInputEdit.setText(initialValue)
        if (isPassword) {
            binding.dialogInputEdit.inputType =
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(binding.root)
            .setPositiveButton(positiveTextRes) { _, _ ->
                val text = binding.dialogInputEdit.text?.toString()?.trim().orEmpty()
                if (text.isNotEmpty()) onSubmit(text)
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .show()
    }

    fun showAdminLogin(
        context: Context,
        savedEmail: String? = null,
        onVerify: (email: String, password: String) -> Boolean,
        onWrongCredentials: () -> Unit,
        onSuccess: () -> Unit
    ) {
        val binding = com.hasib.guide.databinding.DialogAdminLoginBinding.inflate(
            LayoutInflater.from(context)
        )
        if (!savedEmail.isNullOrBlank()) {
            val suggestions = listOf(savedEmail)
            val adapter = android.widget.ArrayAdapter(
                context,
                android.R.layout.simple_dropdown_item_1line,
                suggestions
            )
            binding.adminEmailInput.setAdapter(adapter)
            binding.adminEmailInput.setText(savedEmail, false)
            binding.adminEmailInput.setOnClickListener {
                binding.adminEmailInput.showDropDown()
            }
            binding.adminEmailInput.setOnItemClickListener { _, _, _, _ ->
                binding.adminPasswordInput.requestFocus()
            }
        }

        val dialog = MaterialAlertDialogBuilder(context)
            .setView(binding.root)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        fun attemptLogin() {
            val email = binding.adminEmailInput.text?.toString()?.trim().orEmpty()
            val password = binding.adminPasswordInput.text?.toString().orEmpty()
            if (onVerify(email, password)) {
                binding.adminErrorText.visibility = View.GONE
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    try {
                        context.getSystemService(android.view.autofill.AutofillManager::class.java)
                            ?.commit()
                    } catch (_: Exception) {
                    }
                }
                dialog.dismiss()
                onSuccess()
            } else {
                binding.adminErrorText.setText(R.string.admin_wrong_password)
                binding.adminErrorText.visibility = View.VISIBLE
                onWrongCredentials()
            }
        }

        binding.btnAdminSubmit.setOnClickListener { attemptLogin() }
        binding.adminPasswordInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                attemptLogin()
                true
            } else {
                false
            }
        }
        dialog.show()
    }

    fun showEditCategoryDialog(
        context: Context,
        existing: CategoryMeta? = null,
        onSave: (tag: String, title: String, subtitle: String) -> Unit
    ) {
        val binding = DialogEditCardBinding.inflate(LayoutInflater.from(context))
        binding.tagInputLayout.visibility = View.VISIBLE
        binding.editCardTag.setText(existing?.tag ?: context.getString(R.string.cat_tag_hsc))
        binding.editCardTitle.setText(existing?.title.orEmpty())
        binding.editCardSubtitle.setText(
            existing?.subtitle ?: context.getString(R.string.cat_subtitle_hsc)
        )

        val dialogTitle = if (existing == null) {
            R.string.dialog_add_category
        } else {
            R.string.dialog_edit_category
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(dialogTitle)
            .setView(binding.root)
            .setPositiveButton(R.string.dialog_save) { _, _ ->
                val tag = binding.editCardTag.text?.toString()?.trim().orEmpty()
                val title = binding.editCardTitle.text?.toString()?.trim().orEmpty()
                val subtitle = binding.editCardSubtitle.text?.toString()?.trim().orEmpty()
                if (title.isEmpty()) {
                    Toast.makeText(context, R.string.toast_enter_card_title, Toast.LENGTH_SHORT).show()
                } else {
                    onSave(
                        tag.ifBlank { context.getString(R.string.cat_tag_hsc) },
                        title,
                        subtitle.ifBlank { context.getString(R.string.cat_subtitle_hsc) }
                    )
                }
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .show()
    }

    fun showEditSubjectDialog(
        context: Context,
        existing: SubjectCardMeta? = null,
        onSave: (title: String, subtitle: String) -> Unit
    ) {
        val binding = DialogEditCardBinding.inflate(LayoutInflater.from(context))
        binding.tagInputLayout.visibility = View.GONE
        binding.titleInputLayout.hint = context.getString(R.string.hint_subject_title)
        binding.subtitleInputLayout.hint = context.getString(R.string.hint_subject_subtitle)
        binding.editCardTitle.setText(existing?.name.orEmpty())
        binding.editCardSubtitle.setText(
            existing?.subtitle ?: context.getString(R.string.paper_first)
        )

        val dialogTitle = if (existing == null) {
            R.string.dialog_add_subject
        } else {
            R.string.dialog_edit_subject
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(dialogTitle)
            .setView(binding.root)
            .setPositiveButton(R.string.dialog_save) { _, _ ->
                val title = binding.editCardTitle.text?.toString()?.trim().orEmpty()
                val subtitle = binding.editCardSubtitle.text?.toString()?.trim().orEmpty()
                if (title.isEmpty()) {
                    Toast.makeText(context, R.string.toast_enter_card_title, Toast.LENGTH_SHORT).show()
                } else {
                    onSave(
                        title,
                        subtitle.ifBlank { context.getString(R.string.paper_first) }
                    )
                }
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .show()
    }

    private data class ManageRowItem(
        val key: String,
        val title: String,
        val meta: String,
        val color: Int,
        val canDelete: Boolean
    )

    fun showCategoryManagerDialog(
        context: Context,
        itemsProvider: () -> List<CategoryMeta>,
        onAdd: (tag: String, title: String, subtitle: String) -> Unit,
        onUpdate: (key: String, tag: String, title: String, subtitle: String) -> Unit,
        onDelete: (key: String) -> Unit
    ) {
        val binding = DialogManageCardsBinding.inflate(LayoutInflater.from(context))
        var dialogRef: androidx.appcompat.app.AlertDialog? = null

        lateinit var rowAdapter: ManageRowAdapter
        fun currentRows(): List<ManageRowItem> {
            val list = itemsProvider()
            return list.map { cat ->
                ManageRowItem(
                    key = cat.key,
                    title = cat.title,
                    meta = "${cat.tag} · ${cat.subtitle}",
                    color = CategoryCardView.paletteFor(cat.paletteIndex).topColor,
                    canDelete = list.size > 1
                )
            }
        }

        rowAdapter = ManageRowAdapter(
            items = currentRows(),
            onEdit = { row ->
                val target = itemsProvider().firstOrNull { it.key == row.key } ?: return@ManageRowAdapter
                dialogRef?.dismiss()
                showEditCategoryDialog(context, target) { tag, title, subtitle ->
                    onUpdate(target.key, tag, title, subtitle)
                }
            },
            onDelete = { row ->
                dialogRef?.dismiss()
                showConfirm(
                    context = context,
                    message = context.getString(R.string.confirm_delete_card, row.title)
                ) {
                    onDelete(row.key)
                }
            }
        )

        binding.manageCardsRecycler.layoutManager = LinearLayoutManager(context)
        binding.manageCardsRecycler.adapter = rowAdapter

        binding.btnAddNewCard.setOnClickListener {
            dialogRef?.dismiss()
            showEditCategoryDialog(context, null) { tag, title, subtitle ->
                onAdd(tag, title, subtitle)
            }
        }

        dialogRef = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.manage_categories_title)
            .setView(binding.root)
            .setNegativeButton(R.string.dialog_close, null)
            .create()
        dialogRef.show()
    }

    fun showSubjectManagerDialog(
        context: Context,
        categoryTitle: String,
        itemsProvider: () -> List<SubjectCardMeta>,
        onAdd: (title: String, subtitle: String) -> Unit,
        onUpdate: (key: String, title: String, subtitle: String) -> Unit,
        onDelete: (key: String) -> Unit
    ) {
        val binding = DialogManageCardsBinding.inflate(LayoutInflater.from(context))
        var dialogRef: androidx.appcompat.app.AlertDialog? = null

        val currentList = itemsProvider()
        val rows = currentList.map { sub ->
            ManageRowItem(
                key = sub.key,
                title = sub.name,
                meta = sub.subtitle,
                color = ContextCompat.getColor(context, sub.lightColorRes),
                canDelete = currentList.size > 1
            )
        }

        val rowAdapter = ManageRowAdapter(
            items = rows,
            onEdit = { row ->
                val target = itemsProvider().firstOrNull { it.key == row.key } ?: return@ManageRowAdapter
                dialogRef?.dismiss()
                showEditSubjectDialog(context, target) { title, subtitle ->
                    onUpdate(target.key, title, subtitle)
                }
            },
            onDelete = { row ->
                dialogRef?.dismiss()
                showConfirm(
                    context = context,
                    message = context.getString(R.string.confirm_delete_card, row.title)
                ) {
                    onDelete(row.key)
                }
            }
        )

        binding.manageCardsRecycler.layoutManager = LinearLayoutManager(context)
        binding.manageCardsRecycler.adapter = rowAdapter

        binding.btnAddNewCard.setOnClickListener {
            dialogRef?.dismiss()
            showEditSubjectDialog(context, null) { title, subtitle ->
                onAdd(title, subtitle)
            }
        }

        dialogRef = MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.manage_subjects_title, categoryTitle))
            .setView(binding.root)
            .setNegativeButton(R.string.dialog_close, null)
            .create()
        dialogRef.show()
    }

    private class ManageRowAdapter(
        private val items: List<ManageRowItem>,
        private val onEdit: (ManageRowItem) -> Unit,
        private val onDelete: (ManageRowItem) -> Unit
    ) : RecyclerView.Adapter<ManageRowAdapter.Holder>() {

        class Holder(val binding: ItemManageCardRowBinding) : RecyclerView.ViewHolder(binding.root)

        override fun getItemCount(): Int = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(ItemManageCardRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            val b = holder.binding
            b.rowColorDot.setBackgroundColor(item.color)
            b.rowCardTitle.text = item.title
            b.rowCardMeta.text = item.meta
            b.btnRowEdit.setOnClickListener { onEdit(item) }
            b.btnRowDelete.visibility = if (item.canDelete) View.VISIBLE else View.GONE
            b.btnRowDelete.setOnClickListener { onDelete(item) }
        }
    }

    fun showEditPdf(
        context: Context,
        scope: LifecycleCoroutineScope,
        initialTitle: String?,
        initialLink: String?,
        onLookupMeta: suspend (String) -> RemotePdfMeta?,
        onInvalidInput: () -> Unit,
        onSave: (title: String, link: String) -> Unit
    ) {
        val binding = DialogEditPdfBinding.inflate(LayoutInflater.from(context))
        binding.editPdfTitle.setText(initialTitle.orEmpty())
        binding.editPdfLink.setText(initialLink.orEmpty())

        var lastAutoFilledTitle: String? = null
        var lookupJob: Job? = null

        fun triggerLookup(rawLink: String) {
            val link = rawLink.trim()
            lookupJob?.cancel()
            if (!link.startsWith("http://", ignoreCase = true) &&
                !link.startsWith("https://", ignoreCase = true)
            ) {
                binding.driveFetchStatusRow.visibility = View.GONE
                return
            }
            lookupJob = scope.launch {
                delay(300L)
                binding.driveFetchStatusRow.visibility = View.VISIBLE
                binding.driveFetchSpinner.visibility = View.VISIBLE
                binding.driveFetchStatusText.setText(R.string.helper_drive_fetching)

                val meta = onLookupMeta(link)
                val currentTitle = binding.editPdfTitle.text?.toString()?.trim().orEmpty()
                val fetchedTitle = meta?.title
                if (!fetchedTitle.isNullOrBlank() &&
                    (currentTitle.isEmpty() || currentTitle == lastAutoFilledTitle)
                ) {
                    binding.editPdfTitle.setText(fetchedTitle)
                    lastAutoFilledTitle = fetchedTitle
                }
                binding.driveFetchSpinner.visibility = View.GONE
                if (meta != null) {
                    binding.driveFetchStatusText.setText(R.string.helper_drive_fetched)
                } else {
                    binding.driveFetchStatusRow.visibility = View.GONE
                }
            }
        }

        binding.editPdfLink.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                triggerLookup(s?.toString().orEmpty())
            }
        })

        // Also preload if opened with an existing link and empty title
        if (!initialLink.isNullOrBlank() && initialTitle.isNullOrBlank()) {
            triggerLookup(initialLink)
        }

        val titleRes = if (initialTitle == null) R.string.dialog_new_pdf else R.string.dialog_edit_pdf
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(titleRes)
            .setView(binding.root)
            .setPositiveButton(R.string.dialog_save) { _, _ ->
                lookupJob?.cancel()
                val t = binding.editPdfTitle.text?.toString()?.trim().orEmpty()
                val l = binding.editPdfLink.text?.toString()?.trim().orEmpty()
                val hasLink = l.startsWith("http://", ignoreCase = true) ||
                    l.startsWith("https://", ignoreCase = true)
                if (t.isEmpty() && !hasLink) {
                    onInvalidInput()
                } else {
                    onSave(t, l)
                }
            }
            .setNegativeButton(R.string.dialog_cancel) { _, _ ->
                lookupJob?.cancel()
            }
            .create()
        dialog.setOnDismissListener { lookupJob?.cancel() }
        dialog.show()
    }

    fun showBulkInput(
        context: Context,
        title: String,
        hint: String,
        initialValue: String,
        allowEmptySave: Boolean = false,
        onSave: (String) -> Unit
    ) {
        val binding = DialogBulkInputBinding.inflate(LayoutInflater.from(context))
        binding.bulkInputLayout.hint = hint
        binding.bulkInputEdit.setText(initialValue)
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(binding.root)
            .setPositiveButton(R.string.dialog_save) { _, _ ->
                val raw = binding.bulkInputEdit.text?.toString().orEmpty()
                if (allowEmptySave || raw.isNotBlank()) {
                    onSave(raw)
                }
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .show()
    }
}
