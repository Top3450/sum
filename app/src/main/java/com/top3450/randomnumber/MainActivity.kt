package com.top3450.randomnumber

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        web = WebView(this)
        setContentView(web)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true          // ให้ localStorage จำค่าที่ตั้งไว้
            databaseEnabled = true
            allowFileAccess = true
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
            setSupportZoom(false)
        }
        web.setBackgroundColor(0xFFD42B1C.toInt())
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Bridge(this), "AndroidApp")
        web.loadUrl("file:///android_asset/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else finish()
            }
        })
    }

    private class Bridge(val ctx: Context) {

        @JavascriptInterface
        fun openAccessibility() {
            val i = android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            try { ctx.startActivity(i) } catch (e: Exception) { toast("เปิดหน้าตั้งค่าไม่ได้") }
        }

        @JavascriptInterface
        fun copy(text: String) {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("code", text))
        }

        @JavascriptInterface
        fun save(name: String, text: String): Boolean {
            return try {
                val bytes = text.toByteArray(Charsets.UTF_8)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, name)
                        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    }
                    val uri = ctx.contentResolver.insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
                    ) ?: return false
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                } else {
                    val dir = Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS
                    )
                    if (!dir.exists()) dir.mkdirs()
                    File(dir, name).outputStream().use { it.write(bytes) }
                }
                toast("บันทึกไว้ในโฟลเดอร์ Download แล้ว")
                true
            } catch (e: Exception) {
                toast("บันทึกไม่สำเร็จ")
                false
            }
        }

        private fun toast(m: String) {
            android.os.Handler(ctx.mainLooper).post {
                Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
