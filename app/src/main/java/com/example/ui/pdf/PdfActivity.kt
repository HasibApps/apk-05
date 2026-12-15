package com.hasib.guide.ui.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.util.SparseIntArray
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.databinding.ActivityPdfBinding
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

class PdfActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PATH = "path"
        const val EXTRA_TITLE = "title"
        private const val STATE_PAGE = "state_page"
        private const val STATE_ZOOM = "state_zoom"
        private const val STATE_NIGHT = "state_night"
    }

    private lateinit var binding: ActivityPdfBinding
    private var renderer: PdfRenderer? = null
    private var pfd: ParcelFileDescriptor? = null
    private val renderDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    private lateinit var pageCache: LruCache<Int, Bitmap>
    private val cachedWidths = SparseIntArray()
    private val activeRenders = ConcurrentHashMap.newKeySet<String>()
    private lateinit var layoutManager: LinearLayoutManager
    private lateinit var adapter: PageAdapter

    private var pageCount = 0
    private var currentPage = 0
    private var zoom = 1f
    private var nightReading = false
    private var screenWidthPx = 1080
    private var baseRenderWidth = 1600

    private val invertFilter: ColorMatrixColorFilter by lazy {
        val matrix = ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ColorMatrixColorFilter(matrix)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityPdfBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyInsets()

        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheKb = maxOf(16 * 1024, maxKb / 4)
        pageCache = object : LruCache<Int, Bitmap>(cacheKb) {
            override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount / 1024
        }

        screenWidthPx = resources.displayMetrics.widthPixels.coerceAtLeast(320)
        baseRenderWidth = (screenWidthPx * 1.75f).toInt().coerceIn(1080, 2000)
        binding.pTitle.text = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        binding.btnPdfBack.setOnClickListener { finish() }
        binding.btnPdfErrorClose.setOnClickListener { finish() }

        savedInstanceState?.let {
            currentPage = it.getInt(STATE_PAGE, 0)
            zoom = it.getFloat(STATE_ZOOM, 1f).coerceIn(1f, 4f)
            nightReading = it.getBoolean(STATE_NIGHT, false)
        }

        val path = intent.getStringExtra(EXTRA_PATH)
        val file = path?.let { File(it) }
        if (file == null || !file.exists() || !openRenderer(file)) {
            showErrorState()
            return
        }

        setupViewer()
    }

    private fun applyInsets() {
        val baseMargin = resources.getDimensionPixelSize(R.dimen.spacing_lg)
        val padV = resources.getDimensionPixelSize(R.dimen.spacing_sm)
        ViewCompat.setOnApplyWindowInsetsListener(binding.pdfViewerRoot) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.pdfTopBar.updatePadding(top = sysBars.top)
            binding.pages.updatePadding(bottom = padV + sysBars.bottom)
            val lp = binding.btnResetZoom.layoutParams as ViewGroup.MarginLayoutParams
            lp.bottomMargin = baseMargin + sysBars.bottom
            lp.marginEnd = baseMargin + sysBars.right
            binding.btnResetZoom.layoutParams = lp
            insets
        }
    }

    private fun openRenderer(file: File): Boolean {
        return try {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdfRenderer = PdfRenderer(descriptor)
            if (pdfRenderer.pageCount <= 0) {
                pdfRenderer.close()
                descriptor.close()
                false
            } else {
                pfd = descriptor
                renderer = pdfRenderer
                pageCount = pdfRenderer.pageCount
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun showErrorState() {
        binding.pdfZoomContainer.visibility = View.GONE
        binding.pageNo.visibility = View.GONE
        binding.go.visibility = View.GONE
        binding.btnNightReading.visibility = View.GONE
        binding.pdfErrorState.visibility = View.VISIBLE
    }

    private fun setupViewer() {
        currentPage = currentPage.coerceIn(0, pageCount - 1)
        layoutManager = LinearLayoutManager(this)
        adapter = PageAdapter()

        binding.pages.layoutManager = layoutManager
        binding.pages.adapter = adapter
        binding.pages.itemAnimator = null

        binding.pdfZoomContainer.onZoomChanged = { updatedZoom, settled ->
            zoom = updatedZoom
            updateZoomResetButton()
            if (settled) {
                upgradeVisiblePagesIfNeeded()
            }
        }

        if (zoom > 1.01f) {
            binding.pdfZoomContainer.post {
                binding.pdfZoomContainer.setZoom(zoom)
            }
        }
        if (currentPage > 0) {
            layoutManager.scrollToPositionWithOffset(currentPage, 0)
        }

        updatePageIndicator(currentPage)
        updateNightModeIcon()
        updateZoomResetButton()

        binding.pageNo.hint = getString(R.string.pdf_jump_hint, BengaliFormatter.digits(pageCount))
        binding.go.setOnClickListener { jumpToEnteredPage() }

        binding.btnNightReading.setOnClickListener {
            nightReading = !nightReading
            updateNightModeIcon()
            val filter = if (nightReading) invertFilter else null
            for (i in 0 until binding.pages.childCount) {
                (binding.pages.getChildAt(i) as? ImageView)?.colorFilter = filter
            }
        }

        binding.btnResetZoom.setOnClickListener {
            binding.pdfZoomContainer.setZoom(1f)
        }

        binding.pages.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val firstVisible = layoutManager.findFirstVisibleItemPosition()
                if (firstVisible != RecyclerView.NO_POSITION && firstVisible != currentPage) {
                    currentPage = firstVisible
                    updatePageIndicator(firstVisible)
                }
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    upgradeVisiblePagesIfNeeded()
                }
            }
        })
    }

    private fun desiredRenderWidth(): Int =
        if (zoom > 2.25f) minOf((screenWidthPx * 2.5f).toInt(), 2500) else baseRenderWidth

    private fun upgradeVisiblePagesIfNeeded() {
        val targetWidth = desiredRenderWidth()
        val first = layoutManager.findFirstVisibleItemPosition()
        val last = layoutManager.findLastVisibleItemPosition()
        if (first == RecyclerView.NO_POSITION || last == RecyclerView.NO_POSITION) return

        for (pos in first..last) {
            if (cachedWidths.get(pos, 0) < targetWidth) {
                val holder = binding.pages.findViewHolderForAdapterPosition(pos) as? PageAdapter.Holder
                if (holder != null) {
                    renderPageAsync(pos, targetWidth, holder.imageView)
                }
            }
        }
    }

    private fun renderPageAsync(position: Int, targetWidth: Int, targetView: ImageView) {
        val jobKey = "${position}_$targetWidth"
        if (!activeRenders.add(jobKey)) return

        lifecycleScope.launch {
            try {
                val bitmap = withContext(renderDispatcher) {
                    synchronized(this@PdfActivity) {
                        val r = renderer ?: return@withContext null
                        try {
                            r.openPage(position).use { page ->
                                val h = maxOf(1, (targetWidth.toFloat() * page.height / page.width).toInt())
                                val bmp = Bitmap.createBitmap(
                                    targetWidth,
                                    h,
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(Color.WHITE)
                                page.render(
                                    bmp,
                                    null,
                                    null,
                                    PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                                )
                                pageCache.put(position, bmp)
                                cachedWidths.put(position, targetWidth)
                                bmp
                            }
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                if (bitmap != null && targetView.tag == position) {
                    targetView.minimumHeight = 0
                    targetView.setImageBitmap(bitmap)
                }
            } finally {
                activeRenders.remove(jobKey)
            }
        }
    }

    private fun updateZoomResetButton() {
        if (zoom > 1.05f) {
            binding.btnResetZoom.visibility = View.VISIBLE
            binding.btnResetZoom.text = getString(R.string.pdf_reset_zoom, (zoom * 100).toInt())
        } else {
            binding.btnResetZoom.visibility = View.GONE
        }
    }

    private fun updateNightModeIcon() {
        val tintRes = if (nightReading) R.color.md_theme_secondary else R.color.pdf_viewer_on_bar
        binding.btnNightReading.setColorFilter(ContextCompat.getColor(this, tintRes))
    }

    private fun updatePageIndicator(zeroBasedIndex: Int) {
        binding.pPageIndicator.text = getString(
            R.string.pdf_page_indicator,
            BengaliFormatter.digits(zeroBasedIndex + 1),
            BengaliFormatter.digits(pageCount)
        )
    }

    private fun jumpToEnteredPage() {
        val page = binding.pageNo.text?.toString()?.trim()?.toIntOrNull()
        if (page != null && page in 1..pageCount) {
            currentPage = page - 1
            layoutManager.scrollToPositionWithOffset(currentPage, 0)
            updatePageIndicator(currentPage)
            (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.hideSoftInputFromWindow(binding.pageNo.windowToken, 0)
        } else {
            Toast.makeText(
                this,
                getString(R.string.pdf_jump_invalid, BengaliFormatter.digits(pageCount)),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_PAGE, currentPage)
        outState.putFloat(STATE_ZOOM, zoom)
        outState.putBoolean(STATE_NIGHT, nightReading)
    }

    override fun onDestroy() {
        synchronized(this) {
            renderer?.close()
            renderer = null
        }
        try {
            pfd?.close()
        } catch (_: Exception) {
        }
        pageCache.evictAll()
        renderDispatcher.close()
        super.onDestroy()
    }

    private inner class PageAdapter : RecyclerView.Adapter<PageAdapter.Holder>() {

        override fun getItemCount(): Int = pageCount

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val imageView = ImageView(parent.context).apply {
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (8 * resources.displayMetrics.density).toInt()
                }
                adjustViewBounds = true
                scaleType = ImageView.ScaleType.FIT_CENTER
                setBackgroundColor(Color.WHITE)
            }
            return Holder(imageView)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val iv = holder.imageView
            val previousPos = iv.tag as? Int
            iv.tag = position
            iv.colorFilter = if (nightReading) invertFilter else null

            val targetWidth = desiredRenderWidth()
            val cached = pageCache.get(position)
            if (cached != null && !cached.isRecycled) {
                iv.minimumHeight = 0
                iv.setImageBitmap(cached)
                if (cachedWidths.get(position, 0) < targetWidth) {
                    renderPageAsync(position, targetWidth, iv)
                }
                return
            }

            if (previousPos != position || iv.drawable == null) {
                iv.minimumHeight = (screenWidthPx * zoom * 1.41f).toInt()
                iv.setImageDrawable(null)
            }
            renderPageAsync(position, targetWidth, iv)
        }

        inner class Holder(val imageView: ImageView) : RecyclerView.ViewHolder(imageView)
    }
}
