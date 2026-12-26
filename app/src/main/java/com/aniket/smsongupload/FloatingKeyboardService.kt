package com.aniket.smsongupload

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.Toast

class FloatingKeyboardService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()

        floatingView = LayoutInflater.from(this).inflate(R.layout.floating_keyboard, null)

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.START
        params.x = 20
        params.y = 220

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager.addView(floatingView, params)

        floatingView.findViewById<Button>(R.id.btnCloseFloat).setOnClickListener {
            stopSelf()
        }

        val dragBar = floatingView.findViewById<View>(R.id.dragBar)
        dragBar.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager.updateViewLayout(floatingView, params)
                        return true
                    }
                }
                return false
            }
        })

        val keyMap = listOf(
            Triple(R.id.keyEsc, "Esc", KeyEvent.KEYCODE_ESCAPE),
            Triple(R.id.keyTab, "Tab", KeyEvent.KEYCODE_TAB),
            Triple(R.id.keyCtrl, "Ctrl", KeyEvent.KEYCODE_CTRL_LEFT),
            Triple(R.id.keyAlt, "Alt", KeyEvent.KEYCODE_ALT_LEFT),
            Triple(R.id.keyShift, "Shift", KeyEvent.KEYCODE_SHIFT_LEFT),
            Triple(R.id.keySpace, "Space", KeyEvent.KEYCODE_SPACE),
            Triple(R.id.keyUp, "↑", KeyEvent.KEYCODE_DPAD_UP),
            Triple(R.id.keyDown, "↓", KeyEvent.KEYCODE_DPAD_DOWN),
            Triple(R.id.keyLeft, "←", KeyEvent.KEYCODE_DPAD_LEFT),
            Triple(R.id.keyRight, "→", KeyEvent.KEYCODE_DPAD_RIGHT),
            Triple(R.id.keyEnter, "Enter", KeyEvent.KEYCODE_ENTER)
        )

        for ((id, label, keyCode) in keyMap) {
            floatingView.findViewById<Button>(id).setOnClickListener {
                // Asli key event WebView (StarMaker) ko bhejega
                val keyIntent = Intent("com.aniket.smsongupload.KEY_PRESS").apply {
                    setPackage(packageName)
                    putExtra("keyCode", keyCode)
                }
                sendBroadcast(keyIntent)
                Toast.makeText(this, "Pressed: $label", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::floatingView.isInitialized) {
            windowManager.removeView(floatingView)
        }
    }
}
