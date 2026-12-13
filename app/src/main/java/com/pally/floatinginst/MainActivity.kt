package com.pally.floatinginst

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var address: EditText
    private lateinit var reloadBtn: ImageButton
    private var loading = false
    private var pendingUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        askNotifications()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val p = pendingUrl
        if (p != null && FloatService.canDraw(this)) {
            pendingUrl = null
            FloatService.openUrl(this, p)
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::web.isInitialized) {
            try {
                web.destroy()
            } catch (e: Exception) {
            }
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Ui.BG)

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 4))

        bar.addView(Ui.icon(this, R.drawable.ic_back, 36) {
            if (web.canGoBack()) web.goBack()
        })
        bar.addView(Ui.icon(this, R.drawable.ic_forward, 36) {
            if (web.canGoForward()) web.goForward()
        })
        reloadBtn = Ui.icon(this, R.drawable.ic_reload, 36) {
            if (loading) {
                web.stopLoading()
                loading = false
                reloadBtn.setImageResource(R.drawable.ic_reload)
            } else {
                web.reload()
            }
        }
        bar.addView(reloadBtn)

        address = EditText(this)
        address.hint = getString(R.string.hint_address)
        address.setTextColor(Ui.TEXT)
        address.setHintTextColor(Ui.MUTED)
        address.textSize = 13f
        address.maxLines = 1
        address.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        address.imeOptions = EditorInfo.IME_ACTION_GO
        address.background = Ui.rounded(Ui.CHIP, 18, this)
        address.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8))
        address.setOnEditorActionListener { _, actionId, _ -> goIfEnter(actionId) }
        val addressParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT)
        addressParams.weight = 1f
        addressParams.leftMargin = Ui.dp(this, 4)
        addressParams.rightMargin = Ui.dp(this, 4)
        bar.addView(address, addressParams)

        bar.addView(Ui.icon(this, R.drawable.ic_download, 36) {
            startActivity(Intent(this, DownloadsActivity::class.java))
        })
        bar.addView(Ui.icon(this, R.drawable.ic_menu, 36) { showMenu(it) })
        root.addView(
            bar,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        val wrap = FrameLayout(this)
        web = WebView(this)
        Web.applySettings(this, web)
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val u = request?.url?.toString()
                if (u == null) return false
                view?.loadUrl(u)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                loading = true
                reloadBtn.setImageResource(R.drawable.ic_stop)
                if (url != null && !address.isFocused) address.setText(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                loading = false
                reloadBtn.setImageResource(R.drawable.ic_reload)
                CookieManager.getInstance().flush()
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                super.onReceivedError(view, request, error)
                if (request != null && request.isForMainFrame) {
                    Toast.makeText(this@MainActivity, getString(R.string.error_page), Toast.LENGTH_SHORT).show()
                }
            }
        }
        web.webChromeClient = WebChromeClient()
        wrap.addView(
            web,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        val wrapParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0)
        wrapParams.weight = 1f
        root.addView(wrap, wrapParams)

        val footer = LinearLayout(this)
        footer.orientation = LinearLayout.HORIZONTAL
        footer.gravity = Gravity.CENTER_VERTICAL
        footer.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 14))
        val floatBtn = Button(this)
        floatBtn.text = getString(R.string.open_float)
        floatBtn.setOnClickListener { floatCurrent() }
        footer.addView(floatBtn)
        val grantBtn = Button(this)
        grantBtn.text = getString(R.string.grant_overlay)
        grantBtn.setOnClickListener { requestOverlay() }
        val grantParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        grantParams.leftMargin = Ui.dp(this, 8)
        footer.addView(grantBtn, grantParams)
        root.addView(
            footer,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        setContentView(root)
    }

    private fun handleIntent(intent: Intent?) {
        var url: String? = null
        if (intent != null) {
            val action = intent.action
            if (action == Intent.ACTION_VIEW) {
                url = intent.dataString
            } else if (action == Intent.ACTION_SEND) {
                url = Web.firstUrl(intent.getStringExtra(Intent.EXTRA_TEXT))
            } else {
                url = intent.getStringExtra(FloatService.EXTRA_URL)
            }
        }
        val u = url
        if (u == null || u.isEmpty()) {
            web.loadUrl(Prefs.HOME_URL)
            return
        }
        if (FloatService.canDraw(this)) {
            FloatService.openUrl(this, u)
            finish()
        } else {
            pendingUrl = u
            web.loadUrl(Web.normalize(u))
            Toast.makeText(this, getString(R.string.overlay_needed), Toast.LENGTH_LONG).show()
        }
    }

    private fun goIfEnter(actionId: Int): Boolean {
        if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
            loadInput(address.text.toString())
            return true
        }
        return false
    }

    private fun loadInput(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        web.loadUrl(Web.normalize(t))
        address.clearFocus()
        hideKeyboard()
    }

    private fun hideKeyboard() {
        try {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(web.windowToken, 0)
        } catch (e: Exception) {
        }
    }

    private fun floatCurrent() {
        if (!FloatService.canDraw(this)) {
            requestOverlay()
            return
        }
        val u = web.url
        FloatService.openUrl(this, if (u == null) Prefs.HOME_URL else u)
        finish()
    }

    private fun showMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        val desktopLabel = if (Prefs.isDesktop(this))
            getString(R.string.desktop_off) else getString(R.string.desktop_on)
        popup.menu.add(0, 1, 0, desktopLabel)
        popup.menu.add(0, 2, 1, getString(R.string.open_float))
        popup.menu.add(0, 3, 2, getString(R.string.menu_downloads))
        popup.menu.add(0, 4, 3, getString(R.string.grant_overlay))
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> toggleDesktop()
                2 -> floatCurrent()
                3 -> startActivity(Intent(this, DownloadsActivity::class.java))
                4 -> requestOverlay()
            }
            true
        }
        popup.show()
    }

    private fun toggleDesktop() {
        val on = !Prefs.isDesktop(this)
        Prefs.setDesktop(this, on)
        web.settings.userAgentString = Prefs.ua(this)
        web.reload()
        val label = if (on) R.string.desktop_on else R.string.desktop_off
        Toast.makeText(this, getString(label), Toast.LENGTH_SHORT).show()
    }

    private fun requestOverlay() {
        try {
            val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName))
            startActivityForResult(i, REQ_OVERLAY)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.overlay_needed), Toast.LENGTH_LONG).show()
        }
    }

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_OVERLAY) {
            if (FloatService.canDraw(this)) {
                Toast.makeText(this, getString(R.string.grant_overlay), Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        private const val REQ_OVERLAY = 501
        private const val REQ_NOTIF = 502
    }
}
