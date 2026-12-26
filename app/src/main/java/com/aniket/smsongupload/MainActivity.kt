package com.aniket.smsongupload

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnUpload = findViewById<Button>(R.id.btnUpload)
        val btnFloatKb = findViewById<Button>(R.id.btnFloatKb)

        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.allowFileAccess = true
        settings.userAgentString = settings.userAgentString.replace("; wv", "")

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()

        // Default page
        webView.loadUrl("https://www.starmakerstudios.com/")

        btnLogin.setOnClickListener {
            webView.loadUrl("https://www.starmakerstudios.com/login")
        }

        btnUpload.setOnClickListener {
            webView.loadUrl("https://www.starmakerstudios.com/")
        }

        btnFloatKb.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                Toast.makeText(this, "Please allow 'Display over other apps'", Toast.LENGTH_LONG).show()
                startActivity(intent)
            } else {
                startService(Intent(this, FloatingKeyboardService::class.java))
                Toast.makeText(this, "Floating PC Keys Started!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
