val webView = findViewById<android.webkit.WebView>(R.id.webView)
val btnLogin = findViewById<android.widget.Button>(R.id.btnLogin)
val btnUpload = findViewById<android.widget.Button>(R.id.btnUpload)
val btnPcKeys = findViewById<android.widget.Button>(R.id.btnPcKeys)
val btnRefresh = findViewById<android.widget.Button>(R.id.btnRefresh)
val btnMenu = findViewById<android.widget.Button>(R.id.btnMenu)
val tvFooterSupport = findViewById<android.widget.TextView>(R.id.tvFooterSupport)

val desktopUA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
val mobileUA =
    "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
var isDesktopMode = true

fun applyWebMode() {
    val ws = webView.settings
    ws.javaScriptEnabled = true
    ws.domStorageEnabled = true
    ws.databaseEnabled = true
    ws.useWideViewPort = true
    ws.loadWithOverviewMode = true
    ws.builtInZoomControls = true
    ws.displayZoomControls = false
    ws.javaScriptCanOpenWindowsAutomatically = true
    ws.setSupportMultipleWindows(true)
    ws.userAgentString = if (isDesktopMode) desktopUA else mobileUA
}

applyWebMode()

// Cookies enable taaki login save rahe
val cookieManager = android.webkit.CookieManager.getInstance()
cookieManager.setAcceptCookie(true)
cookieManager.setAcceptThirdPartyCookies(webView, true)

webView.webViewClient = object : android.webkit.WebViewClient() {
    override fun shouldOverrideUrlLoading(
        view: android.webkit.WebView?,
        request: android.webkit.WebResourceRequest?
    ): Boolean {
        return false
    }
}

// Open WhatsApp Support function
fun openWhatsAppSupport() {
    val intent = android.content.Intent(
        android.content.Intent.ACTION_VIEW,
        android.net.Uri.parse("https://wa.me/916201252559")
    )
    startActivity(intent)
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

tvFooterSupport.setOnClickListener {
    openWhatsAppSupport()
}

// 3-Dot Menu (Desktop Mode ON/OFF + WhatsApp Support + Created by Aniket)
btnMenu.setOnClickListener {
    val modeLabel = if (isDesktopMode) "🖥️ Desktop Mode: ON (Tap to OFF)" else "📱 Desktop Mode: OFF (Tap to ON)"
    val options = arrayOf(
        modeLabel,
        "💬 WhatsApp Support (6201252559)",
        "↻ Reload Page",
        "ℹ️ Created by Aniket"
    )
    android.app.AlertDialog.Builder(this)
        .setTitle("SM Song Upload")
        .setItems(options) { _, which ->
            when (which) {
                0 -> {
                    isDesktopMode = !isDesktopMode
                    applyWebMode()
                    webView.reload()
                    android.widget.Toast.makeText(
                        this,
                        if (isDesktopMode) "Desktop Mode ON" else "Desktop Mode OFF",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                1 -> openWhatsAppSupport()
                2 -> webView.reload()
                3 -> {
                    android.widget.Toast.makeText(
                        this,
                        "Created by Aniket",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        .setNegativeButton("Close", null)
        .show()
}

