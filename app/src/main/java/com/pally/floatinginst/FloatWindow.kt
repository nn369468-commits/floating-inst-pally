package com.pally.floatinginst

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Message
import android.text.InputType
import android.text.TextUtils
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebChromeClient.FileChooserParams
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class FloatWindow(private val service: Service, private val wm: WindowManager, private val index: Int) {

    var onClose: (() -> Unit)? = null

    class Tab(var web: WebView) {
        var title: String? = null
    }

    private val ctx: Context = ContextThemeWrapper(service, R.style.AppTheme)
    private val tabs = ArrayList<Tab>()
    private var current = 0
    private val root = LinearLayout(ctx)
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var container: FrameLayout
    private lateinit var webWrap: FrameLayout
    private lateinit var tabStrip: LinearLayout
    private lateinit var addressBar: EditText
    private lateinit var grip: View
    private lateinit var stopReloadBtn: ImageButton
    private lateinit var maxBtn: ImageButton
    private var errorBox: LinearLayout? = null
    private var maximized = false
    private var savedBounds: IntArray? = null
    private var loading = false
    private var closed = false
    private val windowType: Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            WindowManager.LayoutParams.TYPE_PHONE

    init {
        build()
    }

    fun attach() {
        try {
            wm.addView(root, params)
        } catch (e: Exception) {
            Toast.makeText(service, e.message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun build() {
        val dm = service.resources.displayMetrics
        val w = (dm.widthPixels * 0.86f).toInt()
        val h = (dm.heightPixels * 0.56f).toInt()
        var x = Ui.dp(service, 12) + index * Ui.dp(service, 20)
        var y = Ui.dp(service, 60) + index * Ui.dp(service, 26)
        val maxX = dm.widthPixels - w - Ui.dp(service, 4)
        val maxY = dm.heightPixels - h - Ui.dp(service, 8)
        if (x > maxX) x = maxX
        if (y > maxY) y = maxY
        if (x < 0) x = 0
        if (y < 0) y = 0

        params = WindowManager.LayoutParams(
            w,
            h,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = x
        params.y = y

        root.orientation = LinearLayout.VERTICAL
        root.background = Ui.panel(ctx)
        root.setPadding(Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4))

        val bar = LinearLayout(ctx)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.addView(Ui.icon(ctx, R.drawable.ic_back, 30) { backOrClose() })
        bar.addView(Ui.icon(ctx, R.drawable.ic_forward, 30) { forward() })
        stopReloadBtn = Ui.icon(ctx, R.drawable.ic_reload, 30) { reloadOrStop() }
        bar.addView(stopReloadBtn)
        val spacer = View(ctx)
        val spacerParams = LinearLayout.LayoutParams(0, Ui.dp(ctx, 1))
        spacerParams.weight = 1f
        bar.addView(spacer, spacerParams)
        maxBtn = Ui.icon(ctx, R.drawable.ic_maximize, 30) { toggleMaximize() }
        bar.addView(maxBtn)
        bar.addView(Ui.icon(ctx, R.drawable.ic_close, 30) { close() })
        installDrag(bar)
        root.addView(bar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 32)))

        val scroll = HorizontalScrollView(ctx)
        scroll.isHorizontalScrollBarEnabled = false
        tabStrip = LinearLayout(ctx)
        tabStrip.orientation = LinearLayout.HORIZONTAL
        tabStrip.gravity = Gravity.CENTER_VERTICAL
        scroll.addView(tabStrip)
        val scrollParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 30))
        scrollParams.topMargin = Ui.dp(ctx, 4)
        root.addView(scroll, scrollParams)

        val urlRow = LinearLayout(ctx)
        urlRow.orientation = LinearLayout.HORIZONTAL
        urlRow.gravity = Gravity.CENTER_VERTICAL
        urlRow.addView(Ui.icon(ctx, R.drawable.ic_plus, 30) { addTab(null) })
        addressBar = EditText(ctx)
        addressBar.hint = service.getString(R.string.hint_address)
        addressBar.setTextColor(Ui.TEXT)
        addressBar.setHintTextColor(Ui.MUTED)
        addressBar.textSize = 12f
        addressBar.maxLines = 1
        addressBar.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        addressBar.imeOptions = EditorInfo.IME_ACTION_GO
        addressBar.background = Ui.rounded(Ui.CHIP, 14, ctx)
        addressBar.setPadding(Ui.dp(ctx, 10), Ui.dp(ctx, 5), Ui.dp(ctx, 10), Ui.dp(ctx, 5))
        addressBar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                loadInput(addressBar.text.toString())
                true
            } else {
                false
            }
        }
        val urlParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT)
        urlParams.weight = 1f
        urlParams.leftMargin = Ui.dp(ctx, 2)
        urlParams.rightMargin = Ui.dp(ctx, 2)
        urlRow.addView(addressBar, urlParams)
        urlRow.addView(Ui.icon(ctx, R.drawable.ic_menu, 30) { showMenu(it) })
        root.addView(urlRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        webWrap = FrameLayout(ctx)
        container = FrameLayout(ctx)
        webWrap.addView(container, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        grip = View(ctx)
        grip.background = Ui.rounded(Ui.ACCENT, 3, ctx)
        val gripParams = FrameLayout.LayoutParams(Ui.dp(ctx, 14), Ui.dp(ctx, 14))
        gripParams.gravity = Gravity.BOTTOM or Gravity.END
        gripParams.setMargins(0, 0, Ui.dp(ctx, 2), Ui.dp(ctx, 2))
        webWrap.addView(grip, gripParams)
        installResize(grip)
        val wrapParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0)
        wrapParams.weight = 1f
        wrapParams.topMargin = Ui.dp(ctx, 4)
        root.addView(webWrap, wrapParams)
    }

    fun addTab(url: String?): WebView? {
        if (closed) return null
        if (tabs.size >= MAX_TABS) {
            toast(R.string.tab_limit)
            return null
        }
        val web = newWeb()
        tabs.add(Tab(web))
        current = tabs.size - 1
        if (url != null && url.isNotEmpty()) {
            web.loadUrl(Web.normalize(url))
        } else {
            web.loadUrl(Prefs.HOME_URL)
        }
        showCurrent()
        rebuildTabs()
        return web
    }

    private fun newWeb(): WebView {
        val web = WebView(ctx)
        Web.applySettings(service, web)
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
                updateReloadIcon()
                hideError()
                if (url != null && view === currentWeb() && !addressBar.isFocused) {
                    addressBar.setText(url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                loading = false
                updateReloadIcon()
                CookieManager.getInstance().flush()
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                super.onReceivedError(view, request, error)
                if (request != null && request.isForMainFrame) {
                    val detail: String = if (error == null) "" else error.description.toString()
                    showError(detail)
                }
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(view: WebView?, title: String?) {
                val i = tabIndexOf(view)
                if (i >= 0) {
                    tabs[i].title = title
                    rebuildTabs()
                }
            }

            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
                if (tabs.size >= MAX_TABS) {
                    toast(R.string.tab_limit)
                    return false
                }
                val created = addTab(null)
                if (created == null || resultMsg == null) return false
                val transport = resultMsg.obj as? WebView.WebViewTransport
                if (transport == null) return false
                transport.webView = created
                resultMsg.sendToTarget()
                return true
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                FileChooserBridge.request(filePathCallback)
                try {
                    val i = Intent(service, FilePickerActivity::class.java)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    service.startActivity(i)
                } catch (e: Exception) {
                    FileChooserBridge.cancel()
                    return false
                }
                return true
            }
        }
        web.setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
            val item = Downloads.enqueue(service, url, userAgent, contentDisposition, mimetype)
            if (item == null) toast(R.string.download_failed) else toast(R.string.download_started)
        }
        return web
    }

    private fun showCurrent() {
        container.removeAllViews()
        val tab = tabs.getOrNull(current)
        if (tab == null) return
        val parent = tab.web.parent
        if (parent is android.view.ViewGroup) parent.removeView(tab.web)
        container.addView(
            tab.web,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        val u = tab.web.url
        if (u != null && !addressBar.isFocused) addressBar.setText(u)
        updateReloadIcon()
    }

    private fun rebuildTabs() {
        tabStrip.removeAllViews()
        for (i in 0 until tabs.size) {
            val chip = LinearLayout(ctx)
            chip.orientation = LinearLayout.HORIZONTAL
            chip.gravity = Gravity.CENTER_VERTICAL
            chip.background = Ui.rounded(if (i == current) Ui.ACCENT else Ui.CHIP, 8, ctx)
            val label = TextView(ctx)
            val t = tabs[i].title
            label.text = if (t == null || t.isEmpty()) service.getString(R.string.new_tab) else t
            label.setTextColor(Ui.TEXT)
            label.textSize = 11f
            label.maxLines = 1
            label.ellipsize = TextUtils.TruncateAt.END
            label.maxWidth = Ui.dp(ctx, 90)
            val labelParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            labelParams.leftMargin = Ui.dp(ctx, 8)
            chip.addView(label, labelParams)
            chip.addView(Ui.icon(ctx, R.drawable.ic_close, 20) { closeTab(i) })
            chip.setOnClickListener { selectTab(i) }
            val chipParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(ctx, 24))
            chipParams.rightMargin = Ui.dp(ctx, 4)
            tabStrip.addView(chip, chipParams)
        }
    }

    private fun selectTab(i: Int) {
        if (i == current || i < 0 || i >= tabs.size) return
        current = i
        showCurrent()
        rebuildTabs()
    }

    private fun closeTab(i: Int) {
        val tab = tabs.getOrNull(i)
        if (tab == null) return
        val parent = tab.web.parent
        if (parent is android.view.ViewGroup) parent.removeView(tab.web)
        if (i == current) container.removeAllViews()
        try {
            tab.web.stopLoading()
            tab.web.destroy()
        } catch (e: Exception) {
        }
        tabs.removeAt(i)
        if (tabs.isEmpty()) {
            close()
            return
        }
        if (i < current) current = current - 1
        if (current >= tabs.size) current = tabs.size - 1
        if (current < 0) current = 0
        showCurrent()
        rebuildTabs()
    }

    fun close() {
        if (closed) return
        closeSilently()
        val cb = onClose
        if (cb != null) cb()
    }

    fun closeSilently() {
        if (closed) return
        closed = true
        container.removeAllViews()
        for (t in tabs) {
            try {
                t.web.destroy()
            } catch (e: Exception) {
            }
        }
        tabs.clear()
        try {
            wm.removeView(root)
        } catch (e: Exception) {
        }
    }

    private fun currentWeb(): WebView? {
        val t = tabs.getOrNull(current)
        if (t == null) return null
        return t.web
    }

    private fun tabIndexOf(web: WebView?): Int {
        if (web == null) return -1
        for (i in tabs.indices) {
            if (tabs[i].web === web) return i
        }
        return -1
    }

    private fun backOrClose() {
        val w = currentWeb()
        if (w == null) {
            close()
            return
        }
        if (w.canGoBack()) w.goBack() else close()
    }

    private fun forward() {
        val w = currentWeb()
        if (w != null && w.canGoForward()) w.goForward()
    }

    private fun reloadOrStop() {
        val w = currentWeb()
        if (w == null) return
        if (loading) {
            w.stopLoading()
            loading = false
            updateReloadIcon()
        } else {
            w.reload()
        }
    }

    private fun updateReloadIcon() {
        stopReloadBtn.setImageResource(if (loading) R.drawable.ic_stop else R.drawable.ic_reload)
    }

    private fun loadInput(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        val w = currentWeb()
        if (w != null) w.loadUrl(Web.normalize(t))
        addressBar.clearFocus()
        hideKeyboard()
    }

    private fun hideKeyboard() {
        try {
            val imm = service.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(root.windowToken, 0)
        } catch (e: Exception) {
        }
    }

    private fun toggleMaximize() {
        if (!maximized) {
            savedBounds = intArrayOf(params.x, params.y, params.width, params.height)
            val dm = service.resources.displayMetrics
            params.x = 0
            params.y = 0
            params.width = dm.widthPixels
            params.height = dm.heightPixels
            maximized = true
            maxBtn.setImageResource(R.drawable.ic_restore)
        } else {
            val b = savedBounds
            if (b != null) {
                params.x = b[0]
                params.y = b[1]
                params.width = b[2]
                params.height = b[3]
            }
            maximized = false
            maxBtn.setImageResource(R.drawable.ic_maximize)
        }
        update()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installDrag(v: View) {
        val slop = Ui.dp(service, 6)
        var startX = 0
        var startY = 0
        var baseX = 0
        var baseY = 0
        var dragging = false
        v.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = ev.rawX.toInt()
                    startY = ev.rawY.toInt()
                    baseX = params.x
                    baseY = params.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX.toInt() - startX
                    val dy = ev.rawY.toInt() - startY
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) dragging = true
                    if (dragging) moveTo(baseX + dx, baseY + dy)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    dragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installResize(v: View) {
        var startX = 0
        var startY = 0
        var baseW = 0
        var baseH = 0
        v.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = ev.rawX.toInt()
                    startY = ev.rawY.toInt()
                    baseW = params.width
                    baseH = params.height
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!maximized) {
                        val dm = service.resources.displayMetrics
                        var w = baseW + (ev.rawX.toInt() - startX)
                        var h = baseH + (ev.rawY.toInt() - startY)
                        if (w < Ui.dp(service, 240)) w = Ui.dp(service, 240)
                        if (h < Ui.dp(service, 200)) h = Ui.dp(service, 200)
                        if (w > dm.widthPixels - params.x) w = dm.widthPixels - params.x
                        if (h > dm.heightPixels - params.y) h = dm.heightPixels - params.y
                        params.width = w
                        params.height = h
                        update()
                    }
                    true
                }
                else -> true
            }
        }
    }

    private fun moveTo(x: Int, y: Int) {
        if (maximized) return
        val dm = service.resources.displayMetrics
        var nx = x
        var ny = y
        val maxX = dm.widthPixels - params.width
        val maxY = dm.heightPixels - params.height
        if (nx < 0) nx = 0
        if (ny < 0) ny = 0
        if (nx > maxX) nx = maxX
        if (ny > maxY) ny = maxY
        params.x = nx
        params.y = ny
        update()
    }

    private fun update() {
        try {
            wm.updateViewLayout(root, params)
        } catch (e: Exception) {
        }
    }

    private fun showMenu(anchor: View) {
        val popup = PopupMenu(ctx, anchor)
        val desktopLabel = if (Prefs.isDesktop(service))
            service.getString(R.string.desktop_off) else service.getString(R.string.desktop_on)
        popup.menu.add(0, MENU_DESKTOP, 0, desktopLabel)
        popup.menu.add(0, MENU_DOWNLOADS, 1, service.getString(R.string.menu_downloads))
        popup.menu.add(0, MENU_NEW_TAB, 2, service.getString(R.string.new_tab))
        popup.menu.add(0, MENU_FULL, 3, service.getString(R.string.menu_full))
        popup.menu.add(0, MENU_CLOSE, 4, service.getString(R.string.close_window))
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_DESKTOP -> toggleDesktop()
                MENU_DOWNLOADS -> openDownloads()
                MENU_NEW_TAB -> addTab(null)
                MENU_FULL -> openInApp()
                MENU_CLOSE -> close()
            }
            true
        }
        popup.show()
    }

    private fun toggleDesktop() {
        val on = !Prefs.isDesktop(service)
        Prefs.setDesktop(service, on)
        val ua = Prefs.ua(service)
        for (t in tabs) {
            t.web.settings.userAgentString = ua
            t.web.reload()
        }
        toast(if (on) R.string.desktop_on else R.string.desktop_off)
    }

    private fun openDownloads() {
        val i = Intent(service, DownloadsActivity::class.java)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            service.startActivity(i)
        } catch (e: Exception) {
        }
    }

    private fun openInApp() {
        val u = currentWeb()?.url
        val i = Intent(service, MainActivity::class.java)
        if (u != null) i.putExtra(FloatService.EXTRA_URL, u)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            service.startActivity(i)
        } catch (e: Exception) {
        }
    }

    private fun showError(message: String) {
        hideError()
        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        box.setBackgroundColor(Ui.BG)
        box.setPadding(Ui.dp(ctx, 16), Ui.dp(ctx, 16), Ui.dp(ctx, 16), Ui.dp(ctx, 16))
        val title = TextView(ctx)
        title.text = service.getString(R.string.error_page)
        title.setTextColor(Ui.TEXT)
        title.textSize = 14f
        title.gravity = Gravity.CENTER
        box.addView(title)
        if (message.isNotEmpty()) {
            val detail = TextView(ctx)
            detail.text = message
            detail.setTextColor(Ui.MUTED)
            detail.textSize = 11f
            detail.gravity = Gravity.CENTER
            val detailParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            detailParams.topMargin = Ui.dp(ctx, 6)
            box.addView(detail, detailParams)
        }
        val retry = Button(ctx)
        retry.text = service.getString(R.string.retry)
        retry.setOnClickListener {
            hideError()
            val w = currentWeb()
            if (w != null) w.reload()
        }
        val retryParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        retryParams.topMargin = Ui.dp(ctx, 10)
        box.addView(retry, retryParams)
        webWrap.addView(
            box,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        errorBox = box
        grip.bringToFront()
    }

    private fun hideError() {
        val b = errorBox
        if (b != null) {
            webWrap.removeView(b)
            errorBox = null
        }
    }

    private fun toast(res: Int) {
        Toast.makeText(service, res, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val MAX_TABS = 10
        private const val MENU_DESKTOP = 1
        private const val MENU_DOWNLOADS = 2
        private const val MENU_NEW_TAB = 3
        private const val MENU_FULL = 4
        private const val MENU_CLOSE = 5
    }
}
