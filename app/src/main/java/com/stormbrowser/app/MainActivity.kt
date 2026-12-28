
package com.stormbrowser.app

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*

class MainActivity : Activity() {

    private val tabs = mutableListOf<WebView>()
    private var currentTab = 0

    private lateinit var root: LinearLayout
    private lateinit var addressBar: EditText
    private lateinit var browserArea: FrameLayout
    private lateinit var tabLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createInterface()
        addTab()
    }

    private fun createInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
            setBackgroundColor(0xFF171923.toInt())
        }

        addressBar = EditText(this).apply {
            hint = "Search or enter website"
            singleLine = true
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFFAAAAAA.toInt())
            setBackgroundColor(0xFF303544.toInt())
            imeOptions = EditorInfo.IME_ACTION_GO

            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO) {
                    loadAddress(text.toString())
                    true
                } else false
            }
        }

        root.addView(addressBar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 52
        ))

        browserArea = FrameLayout(this)
        root.addView(browserArea, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        addButton(toolbar, "←") { goBack() }
        addButton(toolbar, "→") { goForward() }
        addButton(toolbar, "↻") { currentWebView()?.reload() }
        addButton(toolbar, "+") { addTab() }
        addButton(toolbar, "Tabs") { showTabs() }
        addButton(toolbar, "× All") { closeAllTabs() }

        root.addView(toolbar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 52
        ))

        tabLabel = TextView(this).apply {
            text = "Storm Browser"
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            textSize = 12f
        }

        root.addView(tabLabel)

        setContentView(root)
    }

    private fun addButton(
        toolbar: LinearLayout,
        label: String,
        action: () -> Unit
    ) {
        val button = Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setOnClickListener { action() }
        }

        toolbar.addView(button, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.MATCH_PARENT, 1f
        ))
    }

    private fun addTab(url: String = "https://www.google.com") {
        val webView = WebView(this)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            builtInZoomControls = true
            displayZoomControls = false
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(
                view: WebView?,
                url: String?,
                favicon: android.graphics.Bitmap?
            ) {
                super.onPageStarted(view, url, favicon)
                if (view == currentWebView()) {
                    addressBar.setText(url ?: "")
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                updateTabLabel()
            }
        }

        webView.webChromeClient = WebChromeClient()

        webView.setDownloadListener { url, _, contentDisposition, mimeType, _ ->
            downloadFile(url, contentDisposition, mimeType)
        }

        tabs.add(webView)
        currentTab = tabs.lastIndex

        browserArea.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        switchTab(currentTab)
        webView.loadUrl(url)
    }

    private fun currentWebView(): WebView? =
        tabs.getOrNull(currentTab)

    private fun switchTab(index: Int) {
        if (index !in tabs.indices) return

        currentTab = index

        tabs.forEachIndexed { i, webView ->
            webView.visibility =
                if (i == currentTab) View.VISIBLE else View.GONE
        }

        addressBar.setText(currentWebView()?.url ?: "")
        updateTabLabel()
    }

    private fun showTabs() {
        if (tabs.isEmpty()) return

        val names = tabs.mapIndexed { index, webView ->
            "${index + 1}. ${webView.title ?: webView.url ?: "New tab"}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Open tabs (${tabs.size})")
            .setItems(names) { _, index ->
                switchTab(index)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun closeCurrentTab() {
        if (tabs.isEmpty()) return

        val oldTab = tabs.removeAt(currentTab)
        browserArea.removeView(oldTab)
        oldTab.stopLoading()
        oldTab.destroy()

        if (tabs.isEmpty()) {
            addTab()
        } else {
            currentTab = currentTab.coerceAtMost(tabs.lastIndex)
            switchTab(currentTab)
        }
    }

    private fun closeAllTabs() {
        val oldTabs = tabs.toList()
        tabs.clear()

        oldTabs.forEach {
            browserArea.removeView(it)
            it.stopLoading()
            it.destroy()
        }

        currentTab = 0
        addTab()
    }

    private fun loadAddress(input: String) {
        val value = input.trim()
        if (value.isEmpty()) return

        val url = when {
            value.startsWith("https://") ||
            value.startsWith("http://") -> value

            value.contains(" ") ||
            !value.contains(".") ->
                "https://www.google.com/search?q=" +
                Uri.encode(value)

            else -> "https://$value"
        }

        currentWebView()?.loadUrl(url)
    }

    private fun goBack() {
        currentWebView()?.let {
            if (it.canGoBack()) it.goBack()
        }
    }

    private fun goForward() {
        currentWebView()?.let {
            if (it.canGoForward()) it.goForward()
        }
    }

    private fun downloadFile(
        url: String,
        contentDisposition: String?,
        mimeType: String?
    ) {
        try {
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(
                    URLUtil.guessFileName(
                        url, contentDisposition, mimeType
                    )
                )
                .setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                .setDestinationInExternalFilesDir(
                    this,
                    "Downloads",
                    URLUtil.guessFileName(url, contentDisposition, mimeType)
                )

            val manager =
                getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

            manager.enqueue(request)
            Toast.makeText(this, "Download started", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(this, "Download failed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateTabLabel() {
        tabLabel.text =
            "Storm Browser • ${tabs.size} tab(s)"
    }

    override fun onBackPressed() {
        val webView = currentWebView()

        if (webView?.canGoBack() == true) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        tabs.toList().forEach {
            it.stopLoading()
            it.destroy()
        }
        tabs.clear()
        super.onDestroy()
    }
}
