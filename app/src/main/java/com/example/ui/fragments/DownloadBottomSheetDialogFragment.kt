package com.hasib.guide.ui.fragments

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.databinding.BottomSheetDownloadBinding
import com.hasib.guide.ui.MainViewModel
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class DownloadBottomSheetDialogFragment : BottomSheetDialogFragment() {

    companion object {
        const val TAG = "DownloadBottomSheet"
        private const val ARG_LINK = "arg_link"
        private const val ARG_TITLE = "arg_title"

        fun newInstance(link: String, title: String): DownloadBottomSheetDialogFragment =
            DownloadBottomSheetDialogFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_LINK, link)
                    putString(ARG_TITLE, title)
                }
            }
    }

    private var _binding: BottomSheetDownloadBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetDownloadBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isCancelable = true

        val link = requireArguments().getString(ARG_LINK).orEmpty()
        val title = requireArguments().getString(ARG_TITLE).orEmpty()
        binding.sheetTitle.text = title
        binding.sheetBytesText.text = getString(R.string.download_saving_subtitle)
        binding.sheetPercentText.text = getString(R.string.percent_unknown)
        binding.sheetProgressBar.isIndeterminate = true

        // Preload / ensure 1st-page thumbnail is visible during download
        viewModel.ensureThumbnail(link)

        binding.btnSheetCancel.setOnClickListener {
            viewModel.cancelDownload(link)
            dismissAllowingStateLoss()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    combine(viewModel.uiState, viewModel.thumbnails) { state, thumbs ->
                        state to thumbs
                    }.collect { (state, thumbs) ->
                        val bitmap = thumbs[link]?.bitmap
                        if (bitmap != null) {
                            ImageViewCompat.setImageTintList(binding.sheetCover, null)
                            binding.sheetCover.clearColorFilter()
                            binding.sheetCover.setPadding(0, 0, 0, 0)
                            binding.sheetCover.scaleType = ImageView.ScaleType.CENTER_CROP
                            binding.sheetCover.setImageBitmap(bitmap)
                        } else {
                            val pad = (12 * resources.displayMetrics.density).toInt()
                            binding.sheetCover.setPadding(pad, pad, pad, pad)
                            binding.sheetCover.scaleType = ImageView.ScaleType.CENTER_INSIDE
                            binding.sheetCover.setImageResource(R.drawable.ic_doc)
                            ImageViewCompat.setImageTintList(
                                binding.sheetCover,
                                ColorStateList.valueOf(
                                    ContextCompat.getColor(requireContext(), R.color.pdf_thumb_tint)
                                )
                            )
                        }

                        val info = state.downloadProgress[link]
                        if (info != null) {
                            if (info.totalBytes > 0L && info.percent >= 0) {
                                binding.sheetProgressBar.isIndeterminate = false
                                binding.sheetProgressBar.setProgressCompat(info.percent, true)
                                binding.sheetBytesText.text = getString(
                                    R.string.download_progress_mb,
                                    BengaliFormatter.formatMb(info.downloadedBytes),
                                    BengaliFormatter.formatMb(info.totalBytes)
                                )
                                binding.sheetPercentText.text = getString(
                                    R.string.percent_format,
                                    BengaliFormatter.digits(info.percent)
                                )
                            } else {
                                binding.sheetProgressBar.isIndeterminate = true
                                binding.sheetBytesText.text = getString(
                                    R.string.download_progress_unknown_mb,
                                    BengaliFormatter.formatMb(info.downloadedBytes)
                                )
                                binding.sheetPercentText.text = getString(R.string.percent_unknown)
                            }
                        } else if (viewModel.repository.pdfManager.isOffline(link)) {
                            dismissAllowingStateLoss()
                        }
                    }
                }
                launch {
                    viewModel.repository.downloadEvents.collect { event ->
                        if (event.link == link) {
                            dismissAllowingStateLoss()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
