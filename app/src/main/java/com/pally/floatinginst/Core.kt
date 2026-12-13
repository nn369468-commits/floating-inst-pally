package com.pally.floatinginst

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.util.TypedValue
import android.view.View
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import java.net.URLEncoder

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        CookieManager.getInstance().setAcceptCookie(true)
    }
}

object Prefs {
    private const val NAME = "floating_inst_prefs"
    const val HOME_URL = "https://www.google.com/"
    const val DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
    const val MOBILE_UA = "Mozilla/5.0 (Linux; Android 13; Pixel 6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun isDesktop(ctx: Context): Boolean = sp(ctx).getBoolean("desktop", false)

    fun setDesktop(ctx: Context, on: Boolean) {
        sp(ctx).edit().putBoolean("desktop", on).apply()
    }

    fun mobileUa(ctx: Context): String = sp(ctx).getString("mobile_ua", MOBILE_UA) ?: MOBILE_UA

    fun ua(ctx: Context): String = if (isDesktop(ctx)) DESKTOP_UA else mobileUa(ctx)
}

object Ui {
    val BG = 0xFF15181E.toInt()
    val BAR = 0xFF1F2430.toInt()
    val CHIP = 0xFF2A3040.toInt()
    val ACCENT = 0xFF1B6EF3.toInt()
    val TEXT = 0xFFEDEFF3.toInt()
    val MUTED = 0xFF9AA3B2.toInt()

    fun dp(ctx: Context, v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    fun rounded(color: Int, radiusDp: Int, ctx: Context): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.setColor(color)
        d.cornerRadius = dp(ctx, radiusDp).toFloat()
        return d
    }

    fun panel(ctx: Context): GradientDrawable {
        val d = rounded(BG, 12, ctx)
        d.setStroke(dp(ctx, 1), 0xFF39414F.toInt())
        return d
    }

    fun icon(ctx: Context, res: Int, sizeDp: Int, onClick: (View) -> Unit): ImageButton {
        val b = ImageButton(ctx)
        b.setImageResource(res)
        b.setColorFilter(TEXT)
        b.scaleType = ImageView.ScaleType.FIT_CENTER
        b.background = rounded(0x00000000, 8, ctx)
        val pad = dp(ctx, 6)
        b.setPadding(pad, pad, pad, pad)
        b.layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
        b.setOnClickListener { v -> onClick(v) }
        return b
    }
}

object Web {
    fun applySettings(ctx: Context, wv: WebView) {
        val s = wv.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.setSupportMultipleWindows(true)
        s.javaScriptCanOpenWindowsAutomatically = true
        s.loadWithOverviewMode = true
        s.useWideViewPort = true
        s.setSupportZoom(true)
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.userAgentString = Prefs.ua(ctx)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
    }

    fun normalize(input: String): String {
        val t = input.trim()
        if (t.isEmpty()) return Prefs.HOME_URL
        if (t.startsWith("http://") || t.startsWith("https://")) return t
        val looksLikeUrl = !t.contains(" ") && t.contains(".")
        if (!looksLikeUrl) {
            return "https://www.google.com/search?q=" + URLEncoder.encode(t, "UTF-8")
        }
        return "https://" + t
    }

    fun firstUrl(text: String?): String? {
        if (text == null) return null
        val parts = text.split(' ')
        for (p in parts) {
            if (p.startsWith("http://") || p.startsWith("https://")) return p
        }
        return null
    }
}

object FileChooserBridge {
    private var callback: ValueCallback<Array<Uri>>? = null

    fun request(cb: ValueCallback<Array<Uri>>) {
        val old = callback
        callback = cb
        if (old != null) old.onReceiveValue(null)
    }

    fun deliver(uris: Array<Uri>) {
        val cb = callback
        callback = null
        if (cb != null) cb.onReceiveValue(uris)
    }

    fun cancel() {
        val cb = callback
        callback = null
        if (cb != null) cb.onReceiveValue(null)
    }
}
