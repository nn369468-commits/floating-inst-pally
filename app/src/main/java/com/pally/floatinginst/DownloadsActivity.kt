package com.pally.floatinginst

import android.app.Activity
import android.app.DownloadManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView

class DownloadsActivity : Activity() {

    private lateinit var list: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 800)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Ui.BG)

        val title = TextView(this)
        title.text = getString(R.string.menu_downloads)
        title.setTextColor(Ui.TEXT)
        title.textSize = 18f
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 8))
        root.addView(title)

        val scroll = ScrollView(this)
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        scroll.addView(list)
        val scrollParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0)
        scrollParams.weight = 1f
        root.addView(scroll, scrollParams)

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun render() {
        Downloads.refresh(this)
        list.removeAllViews()
        val items = Downloads.list()
        if (items.isEmpty()) {
            val empty = TextView(this)
            empty.text = getString(R.string.empty_downloads)
            empty.setTextColor(Ui.MUTED)
            empty.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16))
            list.addView(empty)
            return
        }
        for (item in items) {
            list.addView(buildRow(item))
        }
    }

    private fun buildRow(item: Downloads.Item): View {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10))

        val name = TextView(this)
        name.text = item.name
        name.setTextColor(Ui.TEXT)
        name.textSize = 14f
        name.maxLines = 2
        box.addView(name)

        val failed = item.state == DownloadManager.STATUS_FAILED || item.state == Downloads.STATE_CANCELLED

        val status = TextView(this)
        status.text = statusText(item)
        status.setTextColor(if (failed) 0xFFFF6B6B.toInt() else Ui.MUTED)
        status.textSize = 12f
        box.addView(status)

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = 100
        bar.progress = item.progress
        val barParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        barParams.topMargin = Ui.dp(this, 6)
        box.addView(bar, barParams)

        val buttons = LinearLayout(this)
        buttons.orientation = LinearLayout.HORIZONTAL
        buttons.gravity = Gravity.START
        val buttonsParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        buttonsParams.topMargin = Ui.dp(this, 6)
        box.addView(buttons, buttonsParams)

        if (item.state == DownloadManager.STATUS_RUNNING || item.state == DownloadManager.STATUS_PENDING) {
            addButton(buttons, getString(R.string.pause)) {
                Downloads.pause(this, item)
                render()
            }
            addButton(buttons, getString(R.string.cancel)) {
                Downloads.cancel(this, item)
                render()
            }
        } else if (item.state == DownloadManager.STATUS_PAUSED) {
            addButton(buttons, getString(R.string.resume)) {
                Downloads.resume(this, item)
                render()
            }
            addButton(buttons, getString(R.string.cancel)) {
                Downloads.cancel(this, item)
                render()
            }
        } else if (failed) {
            addButton(buttons, getString(R.string.retry)) {
                Downloads.resume(this, item)
                render()
            }
        }

        return box
    }

    private fun addButton(parent: LinearLayout, label: String, click: () -> Unit) {
        val b = Button(this)
        b.text = label
        b.textSize = 12f
        b.setOnClickListener { click() }
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.rightMargin = Ui.dp(this, 4)
        parent.addView(b, params)
    }

    private fun statusText(item: Downloads.Item): String {
        return when (item.state) {
            DownloadManager.STATUS_PENDING -> getString(R.string.dl_queued)
            DownloadManager.STATUS_RUNNING -> getString(R.string.dl_running) + " " + item.progress + "%"
            DownloadManager.STATUS_PAUSED -> getString(R.string.dl_paused) + " " + item.progress + "%"
            DownloadManager.STATUS_SUCCESSFUL -> getString(R.string.dl_done)
            DownloadManager.STATUS_FAILED -> getString(R.string.dl_failed) + " (" + item.reason + ")"
            Downloads.STATE_CANCELLED -> getString(R.string.dl_cancelled)
            else -> getString(R.string.dl_queued)
        }
    }
}
