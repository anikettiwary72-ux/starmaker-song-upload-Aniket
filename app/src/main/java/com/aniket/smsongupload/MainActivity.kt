package com.aniket.smsongupload

import android.Manifest
import android.app.Dialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : AppCompatActivity() {

    private var isDesktopMode = true
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private lateinit var mainWebView: WebView

    // Passkey Authentication variables (Naya Device-Lock URL updated)
    private lateinit var authOverlay: FrameLayout
    private lateinit var authStatusText: TextView
    private val passkeyApiUrl =
        "https://script.google.com/macros/s/AKfycbz7EBCR7A4yz77ajshsA8LxMQkmvDQInKhfNixIgZ1pm0rZqlXNmhBEu1iqaIDgVIer/exec"
    private val starMakerLoginUrl = "https://www.starmakerstudios.com/en"
    private val starMakerUploadUrl = "https://www.starmakerstudios.com/tune/upload"
    private val whatsappNumber = "916201252559"

    // Check karta hai ki user StarMaker mein pehle se logged-in hai ya nahi
    private fun isStarMakerLoggedIn(): Boolean {
        val prefs = getSharedPreferences("sm_auth", Context.MODE_PRIVATE)
        if (prefs.getBoolean("sm_logged_in", false)) return true

        val cookies = CookieManager.getInstance().getCookie("https://www.starmakerstudios.com") ?: ""
        return cookies.contains("token", ignoreCase = true) ||
            cookies.contains("session", ignoreCase = true) ||
            cookies.contains("uid", ignoreCase = true) ||
            cookies.contains("user", ignoreCase = true)
    }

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

    private fun openWhatsAppSupport(customMsg: String = "") {
        try {
            val url = if (customMsg.isNotEmpty()) {
                "https://wa.me/$whatsappNumber?text=${URLEncoder.encode(customMsg, "UTF-8")}"
            } else {
                "https://wa.me/$whatsappNumber"
            }
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, "WhatsApp open nahi ho paya", Toast.LENGTH_SHORT).show()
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

        // Left side wala Login button hata diya (sirf Upload page button rahega)
        btnLogin.visibility = View.GONE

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
            ws.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            ws.setSupportZoom(true)
            ws.builtInZoomControls = true
            ws.displayZoomControls = false
            ws.javaScriptCanOpenWindowsAutomatically = true
            ws.setSupportMultipleWindows(true)
            ws.userAgentString = if (isDesktopMode) desktopUA else mobileUA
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
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("whatsapp://") || url.startsWith("https://wa.me/")) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (_: Exception) {}
                    return true
                }
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                // Agar user login karke upload page par pahunch gaya hai to login status save kar lo
                if (!url.isNullOrEmpty() && url.contains("/tune/upload")) {
                    getSharedPreferences("sm_auth", Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean("sm_logged_in", true)
                        .apply()
                }

                if (isDesktopMode) {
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

        // Login popup window aur File Picker dono handle honge
        webView.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val newWebView = WebView(this@MainActivity)
                newWebView.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        v: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString()
                        if (!url.isNullOrEmpty()) {
                            mainWebView.loadUrl(url)
                        }
                        return true
                    }
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport
                transport?.webView = newWebView
                resultMsg?.sendToTarget()
                return true
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                // Song upload karne se pehle check: login nahi hai to pehle login page bhejo
                if (!isStarMakerLoggedIn()) {
                    Toast.makeText(
                        this@MainActivity,
                        "Pehle StarMaker mein login karo, phir song upload karna!",
                        Toast.LENGTH_LONG
                    ).show()
                    mainWebView.loadUrl(starMakerLoginUrl)
                    return false
                }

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

        // Default page: login hai to Upload, warna pehle StarMaker Login page
        if (isStarMakerLoggedIn()) {
            webView.loadUrl(starMakerUploadUrl)
        } else {
            webView.loadUrl(starMakerLoginUrl)
        }

        // Upload button tap karne par pehle StarMaker login check
        btnUpload.setOnClickListener {
            if (!isStarMakerLoggedIn()) {
                Toast.makeText(
                    this,
                    "Pehle StarMaker mein login karo, phir upload khulega!",
                    Toast.LENGTH_LONG
                ).show()
                webView.loadUrl(starMakerLoginUrl)
            } else {
                webView.loadUrl(starMakerUploadUrl)
            }
        }

        btnRefresh.setOnClickListener {
            webView.reload()
        }

        // Floating PC Keys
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

        // --- Passkey Authentication Overlay ---
        authOverlay = buildAuthOverlay()
        addContentView(
            authOverlay,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val prefs = getSharedPreferences("sm_auth", Context.MODE_PRIVATE)
        val savedKey = prefs.getString("passkey", null)
        if (!savedKey.isNullOrEmpty()) {
            verifyPasskey(savedKey, isAutoCheck = true)
        }
    }

    private fun buildAuthOverlay(): FrameLayout {
        val overlay = FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor("#0B0F1A"),
                    Color.parseColor("#111C35"),
                    Color.parseColor("#1E1233")
                )
            )
        }

        // Top-right corner Swastik sign
        val swastikCorner = TextView(this).apply {
            text = "卐"
            textSize = 26f
            setTextColor(Color.parseColor("#FACC15"))
            setPadding(36, 40, 36, 20)
            setShadowLayer(12f, 0f, 0f, Color.parseColor("#F59E0B"))
        }
        val swastikParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END
        )
        overlay.addView(swastikCorner, swastikParams)

        // Center Card
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(56, 60, 56, 56)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#D9162036"))
                cornerRadius = 48f
                setStroke(3, Color.parseColor("#38BDF8"))
            }
        }

        val title = TextView(this).apply {
            text = "SM Song Upload"
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F8FAFC"))
        }

        val subtitle = TextView(this).apply {
            text = "Passkey Authentication"
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 8, 0, 36)
        }

        val inputKey = EditText(this).apply {
            hint = "Enter your passkey (e.g. ANIKET-01)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            setSingleLine(true)
            setPadding(36, 32, 36, 32)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = 28f
                setStroke(2, Color.parseColor("#475569"))
            }
        }

        authStatusText = TextView(this).apply {
            text = ""
            textSize = 13f
            setTextColor(Color.parseColor("#F87171"))
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 12)
        }

        val btnVerify = Button(this).apply {
            text = "Verify & Unlock"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#059669"))
            ).apply { cornerRadius = 28f }
            setOnClickListener {
                val key = inputKey.text.toString().trim()
                if (key.isEmpty()) {
                    authStatusText.text = "Pehle apni passkey daalo!"
                } else {
                    verifyPasskey(key, isAutoCheck = false)
                }
            }
        }

        val btnContactWa = Button(this).apply {
            text = "Contact us via WhatsApp"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#25D366"))
                cornerRadius = 28f
            }
            setOnClickListener {
                openWhatsAppSupport("Hello Aniket, mujhe SM Song Upload App ki passkey chahiye.")
            }
        }

        val credit = TextView(this).apply {
            text = "Created by Aniket"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FACC15"))
            setPadding(0, 36, 0, 0)
        }

        val fullWidth = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 24 }

        card.addView(title)
        card.addView(subtitle)
        card.addView(
            inputKey,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        card.addView(authStatusText)
        card.addView(btnVerify, fullWidth)
        card.addView(btnContactWa, fullWidth)
        card.addView(credit)

        val cardParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ).apply {
            leftMargin = 64
            rightMargin = 64
        }
        overlay.addView(card, cardParams)

        return overlay
    }

    private fun verifyPasskey(key: String, isAutoCheck: Boolean) {
        authStatusText.setTextColor(Color.parseColor("#38BDF8"))
        authStatusText.text = "Checking passkey..."

        Thread {
            try {
                // 1 Passkey = 1 Device lock ke liye phone ka unique ID
                val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
                val encoded = URLEncoder.encode(key, "UTF-8")
                val encodedDevice = URLEncoder.encode(deviceId, "UTF-8")
                val url = URL("$passkeyApiUrl?key=$encoded&device=$encodedDevice")

                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.instanceFollowRedirects = true
                conn.connectTimeout = 10000
                conn.readTimeout = 10000

                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val response = reader.readText()
                reader.close()

                val json = JSONObject(response)
                val ok = json.optBoolean("ok", false)

                runOnUiThread {
                    if (ok) {
                        val user = json.optString("user", "User")
                        getSharedPreferences("sm_auth", Context.MODE_PRIVATE)
                            .edit()
                            .putString("passkey", key)
                            .apply()

                        authStatusText.setTextColor(Color.parseColor("#10B981"))
                        authStatusText.text = "Welcome, $user!"
                        authOverlay.visibility = View.GONE
                        Toast.makeText(this, "Verified! Welcome, $user", Toast.LENGTH_SHORT).show()
                    } else {
                        val msg = json.optString("msg", "Invalid passkey!")
                        authStatusText.setTextColor(Color.parseColor("#F87171"))
                        authStatusText.text = msg
                        if (isAutoCheck) {
                            authOverlay.visibility = View.VISIBLE
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    authStatusText.setTextColor(Color.parseColor("#F87171"))
                    authStatusText.text = "Network error! Internet check karo."
                }
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(keyReceiver)
        } catch (e: Exception) {
        }
    }
}
