package com.aniket.smsongupload

import android.Manifest
import android.app.Dialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.Window
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private var isDesktopMode = true
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private lateinit var mainWebView: WebView

    // Floating Keyboard se aane wali asli keys (Space, Enter, Arrows) ko WebView mein bhejne ke liye
    private val keyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val keyCode = intent?.getIntExtra("keyCode", -1) ?: -1
            if (keyCode != -1 && ::mainWebView.isInitialized) {
                mainWebView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                mainWebView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            }
        }
    }

    // Web page par Select File / Music / Photo tap karne par phone ka file manager khulega
    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback ?: return@registerForActivityResult
        var results: Array<Uri>? = null
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            if (data != null) {
                val clipData = data.clipData
                val dataString = data.dataString
                if (clipData != null) {
                    results = Array(clipData.itemCount) { i ->
                        clipData.getItemAt(i).uri
                    }
                } else if (dataString != null) {
                    results = arrayOf(Uri.parse(dataString))
                }
            }
        }
        callback.onReceiveValue(results)
        filePathCallback = null
    }

    // Menu ke "Open Files / Music" button ke liye
    private val openFilesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data?.data != null) {
            Toast.makeText(
                this,
                "File selected! Ab Upload page par Select File dabao.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Storage / Audio permission request
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchSystemFilePicker()
        } else {
            Toast.makeText(this, "Files permission allow karo", Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkAndOpenFiles() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED) {
            launchSystemFilePicker()
        } else {
            permissionLauncher.launch(perm)
        }
    }

    private fun launchSystemFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        try {
            openFilesLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "File manager open nahi ho paya", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val webView = findViewById<WebView>(R.id.webView)
        mainWebView = webView

        val filter = IntentFilter("com.aniket.smsongupload.KEY_PRESS")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(keyReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(keyReceiver, filter)
        }

        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnUpload = findViewById<Button>(R.id.btnUpload)
        val btnPcKeys = findViewById<Button>(R.id.btnPcKeys)
        val btnRefresh = findViewById<Button>(R.id.btnRefresh)
        val btnMenu = findViewById<Button>(R.id.btnMenu)
        val tvFooterSupport = findViewById<TextView>(R.id.tvFooterSupport)

        val desktopUA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        val mobileUA =
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

        fun applyWebMode() {
            val ws = webView.settings
            ws.javaScriptEnabled = true
            ws.domStorageEnabled = true
            ws.databaseEnabled = true
            ws.allowFileAccess = true
            ws.allowContentAccess = true
            ws.useWideViewPort = true
            ws.loadWithOverviewMode = true
            // Zoom IN / Zoom OUT
            ws.setSupportZoom(true)
            ws.builtInZoomControls = true
            ws.displayZoomControls = false
            ws.javaScriptCanOpenWindowsAutomatically = true
            ws.setSupportMultipleWindows(true)
            ws.userAgentString = if (isDesktopMode) desktopUA else mobileUA
            // Desktop mode mein page ko phone screen par full fit karne ke liye
            webView.setInitialScale(if (isDesktopMode) 30 else 0)
        }

        applyWebMode()

        // Cookies enable taaki login save rahe
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (isDesktopMode) {
                    // Viewport ko auto-fit karega taaki left/right ka hissa na kate
                    view?.evaluateJavascript(
                        """
                        (function() {
                            var meta = document.querySelector('meta[name="viewport"]');
                            if (!meta) {
                                meta = document.createElement('meta');
                                meta.name = 'viewport';
                                document.getElementsByTagName('head')[0].appendChild(meta);
                            }
                            meta.setAttribute('content', 'width=1280, initial-scale=0.32, maximum-scale=3.0, user-scalable=yes');
                            window.scrollTo(0, 0);
                        })();
                        """.trimIndent(),
                        null
                    )
                }
            }
        }

        // WebView se Select File / Cover Photo dabane par phone ka file manager khulega
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                return try {
                    fileChooserLauncher.launch(intent)
                    true
                } catch (e: Exception) {
                    this@MainActivity.filePathCallback = null
                    Toast.makeText(
                        this@MainActivity,
                        "File manager open nahi ho paya",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            }
        }

        fun openWhatsAppSupport() {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://wa.me/916201252559")
            )
            startActivity(intent)
        }

        fun showCustomMenu() {
            val dialog = Dialog(this)
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
            dialog.setContentView(R.layout.dialog_menu)
            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            dialog.window?.setLayout(
                (resources.displayMetrics.widthPixels * 0.90).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            val btnMenuDesktop = dialog.findViewById<AppCompatButton>(R.id.btnMenuDesktop)
            val btnMenuFiles = dialog.findViewById<AppCompatButton>(R.id.btnMenuFiles)
            val btnMenuWhatsApp = dialog.findViewById<AppCompatButton>(R.id.btnMenuWhatsApp)
            val btnMenuReload = dialog.findViewById<AppCompatButton>(R.id.btnMenuReload)
            val btnMenuClose = dialog.findViewById<AppCompatButton>(R.id.btnMenuClose)

            btnMenuDesktop.text = if (isDesktopMode) {
                "🖥️ Desktop Mode: ON (Tap to OFF)"
            } else {
                "📱 Desktop Mode: OFF (Tap to ON)"
            }

            btnMenuDesktop.setOnClickListener {
                isDesktopMode = !isDesktopMode
                applyWebMode()
                webView.reload()
                dialog.dismiss()
                Toast.makeText(
                    this,
                    if (isDesktopMode) "Desktop Mode ON" else "Desktop Mode OFF",
                    Toast.LENGTH_SHORT
                ).show()
            }

            btnMenuFiles.setOnClickListener {
                dialog.dismiss()
                checkAndOpenFiles()
            }

            btnMenuWhatsApp.setOnClickListener {
                dialog.dismiss()
                openWhatsAppSupport()
            }

            btnMenuReload.setOnClickListener {
                webView.reload()
                dialog.dismiss()
            }

            btnMenuClose.setOnClickListener {
                dialog.dismiss()
            }

            dialog.show()
        }

        // Default page load (Desktop Mode ON)
        webView.loadUrl("https://www.starmakerstudios.com/en")

        btnLogin.setOnClickListener {
            webView.loadUrl("https://www.starmakerstudios.com/en")
        }

        btnUpload.setOnClickListener {
            webView.loadUrl("https://www.starmakerstudios.com/tune/upload")
        }

        btnRefresh.setOnClickListener {
            webView.reload()
        }

        // Floating PC Keys (Overlay Permission check + Service Start)
        btnPcKeys.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                !Settings.canDrawOverlays(this)
            ) {
                val overlayIntent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(overlayIntent)
                Toast.makeText(
                    this,
                    "Pehle 'Display over other apps' permission allow karo",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                val serviceIntent = Intent(this, FloatingKeyboardService::class.java)
                startService(serviceIntent)
                Toast.makeText(this, "SM PC Keys ON", Toast.LENGTH_SHORT).show()
            }
        }

        tvFooterSupport.setOnClickListener {
            openWhatsAppSupport()
        }

        btnMenu.setOnClickListener {
            showCustomMenu()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(keyReceiver)
        } catch (e: Exception) {
        }
    }
}
