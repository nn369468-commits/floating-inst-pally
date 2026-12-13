package com.pally.floatinginst

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class FilePickerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val pick = Intent(Intent.ACTION_GET_CONTENT)
            pick.addCategory(Intent.CATEGORY_OPENABLE)
            pick.type = "*/*"
            try {
                startActivityForResult(Intent.createChooser(pick, getString(R.string.choose_file)), REQ)
            } catch (e: Exception) {
                FileChooserBridge.cancel()
                finish()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ) return
        val uri = if (data == null) null else data.data
        if (resultCode == RESULT_OK && uri != null) {
            FileChooserBridge.deliver(arrayOf(uri))
        } else {
            FileChooserBridge.cancel()
        }
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        FileChooserBridge.cancel()
    }

    companion object {
        private const val REQ = 4401
    }
}
