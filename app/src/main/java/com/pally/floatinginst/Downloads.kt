package com.pally.floatinginst

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil

object Downloads {
    const val STATE_CANCELLED = -100

    class Item {
        var id: Long = 0L
        var name: String = ""
        var url: String = ""
        var userAgent: String? = null
        var mime: String? = null
        var state: Int = DownloadManager.STATUS_PENDING
        var progress: Int = 0
        var reason: Int = 0
        var detached: Boolean = false
    }

    private val items = ArrayList<Item>()

    fun list(): List<Item> = items

    fun enqueue(ctx: Context, url: String, userAgent: String?, contentDisposition: String?, mime: String?): Item? {
        val name = URLUtil.guessFileName(url, contentDisposition, mime)
        val id = start(ctx, url, userAgent, mime, name)
        if (id <= 0L) return null
        val item = Item()
        item.id = id
        item.name = name
        item.url = url
        item.userAgent = userAgent
        item.mime = mime
        item.state = DownloadManager.STATUS_PENDING
        items.add(0, item)
        return item
    }

    private fun start(ctx: Context, url: String, userAgent: String?, mime: String?, name: String): Long {
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        return try {
            val req = DownloadManager.Request(Uri.parse(url))
            req.setTitle(name)
            req.setDescription(ctx.getString(R.string.downloading))
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            req.setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOWNLOADS, name)
            if (!userAgent.isNullOrEmpty()) req.addRequestHeader("User-Agent", userAgent)
            if (!mime.isNullOrEmpty()) req.setMimeType(mime)
            dm.enqueue(req)
        } catch (e: Exception) {
            -1L
        }
    }

    fun refresh(ctx: Context) {
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        for (item in items) {
            if (item.detached || item.id <= 0L) continue
            val cursor = try {
                dm.query(DownloadManager.Query().setFilterById(item.id))
            } catch (e: Exception) {
                null
            }
            if (cursor == null) continue
            try {
                if (cursor.moveToFirst()) {
                    item.state = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    item.reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val done = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    item.progress = if (total > 0L) ((done * 100L) / total).toInt() else 0
                }
            } catch (e: Exception) {
                // row vanished between query and read
            } finally {
                cursor.close()
            }
        }
    }

    private fun removeFromManager(ctx: Context, item: Item) {
        if (item.id <= 0L) return
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        try {
            dm.remove(item.id)
        } catch (e: Exception) {
            // already gone
        }
        item.detached = true
    }

    fun pause(ctx: Context, item: Item) {
        removeFromManager(ctx, item)
        item.state = DownloadManager.STATUS_PAUSED
    }

    fun cancel(ctx: Context, item: Item) {
        removeFromManager(ctx, item)
        item.state = STATE_CANCELLED
    }

    fun resume(ctx: Context, item: Item) {
        val id = start(ctx, item.url, item.userAgent, item.mime, item.name)
        if (id > 0L) {
            item.id = id
            item.detached = false
            item.state = DownloadManager.STATUS_PENDING
            item.progress = 0
            item.reason = 0
        }
    }
}
