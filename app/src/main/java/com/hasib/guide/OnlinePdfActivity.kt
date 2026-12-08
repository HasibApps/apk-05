package com.hasib.guide

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

/** ডাউনলোড না থাকা PDF অনলাইনে (iframe প্রিভিউ) দেখায় */
class OnlinePdfActivity : AppCompatActivity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val link = intent.getStringExtra("link") ?: return finish()
        val title = intent.getStringExtra("title") ?: ""
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(6), dp(8), dp(6)) }
        bar.addView(iconButton(R.drawable.ic_back, INK, "পিছনে") { finish() })
        bar.addView(label(title, 16f, INK, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
            LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(iconButton(R.drawable.ic_download, GREEN, "ডাউনলোড") {
            Toast.makeText(this, "ডাউনলোড শুরু হয়েছে", Toast.LENGTH_SHORT).show()
            Pdfs.download(this, link)
        })

        val error = label("পিডিএফ লোড হয়নি। ইন্টারনেট সংযোগ দেখুন।", 14f, MUTED, false).apply {
            gravity = Gravity.CENTER; setBackgroundColor(Color.WHITE); visibility = View.GONE }
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.builtInZoomControls = true
        web.settings.displayZoomControls = false
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = true
        web.webViewClient = object : WebViewClient() {
            // শুধু ওয়েব লিংক খুলবে; অন্য কোনো app-লিংক আটকে দেওয়া হয়
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = !Pdfs.isLink(r.url.toString())
            override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) {
                if (r.isForMainFrame) error.visibility = View.VISIBLE
            }
        }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE) }
        root.addView(bar)
        root.addView(FrameLayout(this).apply { addView(web, -1, -1); addView(error, -1, -1) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        web.loadUrl(Pdfs.preview(link))
    }

    override fun onResume() {
        super.onResume()
        Pdfs.onFinish = { _, ok -> Toast.makeText(this, if (ok) "ডাউনলোড সম্পন্ন ✓" else "ডাউনলোড ব্যর্থ", Toast.LENGTH_SHORT).show() }
    }

    override fun onPause() { Pdfs.onFinish = null; super.onPause() }

    override fun onDestroy() { if (::web.isInitialized) web.destroy(); super.onDestroy() }
}
