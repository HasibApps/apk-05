package com.hasib.guide.ui.pdf

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hasib.guide.HscGuideApp
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.databinding.ActivityOnlinePdfBinding
import kotlinx.coroutines.launch

class OnlinePdfActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_LINK = "link"
        const val EXTRA_TITLE = "title"
    }

    private lateinit var binding: ActivityOnlinePdfBinding
    private lateinit var link: String
    private lateinit var title: String
    private val repository by lazy { (application as HscGuideApp).repository }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        link = intent.getStringExtra(EXTRA_LINK) ?: run {
            finish()
            return
        }
        title = intent.getStringExtra(EXTRA_TITLE).orEmpty()

        binding = ActivityOnlinePdfBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyInsets()
        setupToolbar()
        setupWebView()
        observeDownloads()

        if (savedInstanceState != null) {
            binding.onlineWebView.restoreState(savedInstanceState)
        } else {
            loadPreview()
        }
    }

    private fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.onlinePdfRoot) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.onlinePdfRoot.updatePadding(
                top = sysBars.top,
                bottom = sysBars.bottom,
                left = sysBars.left,
                right = sysBars.right
            )
            insets
        }
    }

    private fun setupToolbar() {
        binding.onlineTitle.text = title
        binding.btnOnlineBack.setOnClickListener { finish() }
        binding.btnOnlineRefresh.setOnClickListener { loadPreview() }
        binding.btnOnlineOpenBrowser.setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
            } catch (_: Exception) {
                Toast.makeText(this, R.string.link_not_set, Toast.LENGTH_SHORT).show()
            }
        }
        binding.btnOnlineDownload.setOnClickListener { triggerDownload() }
        binding.btnOnlineDownloadRetry.setOnClickListener { triggerDownload() }
        binding.btnOnlineRetry.setOnClickListener { loadPreview() }
    }

    private fun triggerDownload() {
        if (repository.pdfManager.isOffline(link)) {
            openOfflineViewer()
            return
        }
        Toast.makeText(this, R.string.toast_download_started, Toast.LENGTH_SHORT).show()
        repository.pdfManager.download(link, title)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        with(binding.onlineWebView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        binding.onlineWebView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress in 1..99) {
                    binding.onlineProgress.visibility = View.VISIBLE
                    binding.onlineProgress.progress = newProgress
                } else {
                    binding.onlineProgress.visibility = View.GONE
                }
            }
        }
        binding.onlineWebView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                !repository.pdfManager.isLink(request.url.toString())

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    showErrorState(isNoInternet = !repository.pdfManager.isNetworkAvailable())
                }
            }
        }
    }

    private fun loadPreview() {
        if (!repository.pdfManager.isNetworkAvailable()) {
            showErrorState(isNoInternet = true)
            return
        }
        binding.onlineErrorView.visibility = View.GONE
        binding.onlineWebView.visibility = View.VISIBLE
        binding.onlineWebView.loadUrl(repository.pdfManager.previewUrl(link))
    }

    private fun showErrorState(isNoInternet: Boolean) {
        binding.onlineProgress.visibility = View.GONE
        binding.onlineErrorView.visibility = View.VISIBLE
        binding.onlineErrorMessage.setText(
            if (isNoInternet) R.string.toast_no_internet else R.string.online_pdf_error
        )
    }

    private fun observeDownloads() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    repository.downloadProgress.collect { progressMap ->
                        val info = progressMap[link]
                        when {
                            info != null -> {
                                binding.btnOnlineDownload.visibility = View.GONE
                                binding.onlineDownloadPct.visibility = View.VISIBLE
                                binding.onlineDownloadPct.text = if (info.percent < 0) {
                                    getString(R.string.percent_unknown)
                                } else {
                                    getString(
                                        R.string.percent_format,
                                        BengaliFormatter.digits(info.percent)
                                    )
                                }
                            }
                            repository.pdfManager.isOffline(link) -> {
                                binding.onlineDownloadPct.visibility = View.GONE
                                binding.btnOnlineDownload.visibility = View.VISIBLE
                                binding.btnOnlineDownload.setImageResource(R.drawable.ic_check_circle)
                            }
                            else -> {
                                binding.onlineDownloadPct.visibility = View.GONE
                                binding.btnOnlineDownload.visibility = View.VISIBLE
                                binding.btnOnlineDownload.setImageResource(R.drawable.ic_download)
                            }
                        }
                    }
                }
                launch {
                    repository.downloadEvents.collect { event ->
                        if (event.link != link) return@collect
                        when {
                            event.noInternet -> Toast.makeText(
                                this@OnlinePdfActivity,
                                R.string.toast_no_internet,
                                Toast.LENGTH_SHORT
                            ).show()
                            event.cancelled -> Toast.makeText(
                                this@OnlinePdfActivity,
                                R.string.toast_download_cancelled,
                                Toast.LENGTH_SHORT
                            ).show()
                            event.success -> {
                                Toast.makeText(
                                    this@OnlinePdfActivity,
                                    R.string.toast_download_success,
                                    Toast.LENGTH_SHORT
                                ).show()
                                binding.btnOnlineDownload.setImageResource(R.drawable.ic_check_circle)
                            }
                            else -> Toast.makeText(
                                this@OnlinePdfActivity,
                                R.string.toast_download_failed,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }
    }

    private fun openOfflineViewer() {
        val file = repository.pdfManager.fileFor(link)
        startActivity(
            Intent(this, PdfActivity::class.java)
                .putExtra(PdfActivity.EXTRA_PATH, file.path)
                .putExtra(PdfActivity.EXTRA_TITLE, title)
        )
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        binding.onlineWebView.saveState(outState)
    }

    override fun onDestroy() {
        binding.onlineWebView.destroy()
        super.onDestroy()
    }
}
