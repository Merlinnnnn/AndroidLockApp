package com.tri.applocker

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class LockActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_VERIFY_SELF = "extra_verify_self"
        const val RESULT_VERIFIED = 1001
    }

    private var targetPackage: String? = null
    private var isVerifySelf: Boolean = false
    private var expectedPinLength: Int = 4
    private val currentInput = StringBuilder()

    private lateinit var pinDotsContainer: LinearLayout
    private lateinit var tvPrompt: TextView
    private val dotViews = ArrayList<View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lock)

        pinDotsContainer = findViewById(R.id.pinDotsContainer)
        tvPrompt = findViewById(R.id.tvPrompt)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                exitToHome()
            }
        })

        setupFromIntent(intent)
        setupKeypad()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        setupFromIntent(intent)
    }

    private fun setupFromIntent(intent: Intent?) {
        currentInput.clear()
        targetPackage = intent?.getStringExtra(EXTRA_TARGET_PACKAGE)
        isVerifySelf = intent?.getBooleanExtra(EXTRA_VERIFY_SELF, false) == true
        expectedPinLength = AppPreferences.getPinLength(this).coerceIn(4, 6)

        val ivIcon = findViewById<ImageView>(R.id.ivTargetAppIcon)
        val tvName = findViewById<TextView>(R.id.tvTargetAppName)

        val pkgToDisplay = if (isVerifySelf) packageName else targetPackage
        if (!pkgToDisplay.isNullOrEmpty()) {
            try {
                val appInfo = packageManager.getApplicationInfo(pkgToDisplay, 0)
                ivIcon.setImageDrawable(packageManager.getApplicationIcon(appInfo))
                tvName.text = packageManager.getApplicationLabel(appInfo)
            } catch (_: Exception) {
                ivIcon.setImageResource(R.drawable.ic_app_logo)
                tvName.text = "Ứng dụng riêng tư"
            }
        }

        tvPrompt.setTextColor(Color.parseColor("#94A3B8"))
        tvPrompt.text = "Nhập mã PIN ($expectedPinLength số) để mở khóa"
        rebuildDots()
    }

    private fun rebuildDots() {
        pinDotsContainer.removeAllViews()
        dotViews.clear()
        val density = resources.displayMetrics.density
        val sizePx = (16 * density).toInt()
        val marginPx = (8 * density).toInt()

        for (i in 0 until expectedPinLength) {
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                    marginStart = marginPx
                    marginEnd = marginPx
                    gravity = Gravity.CENTER_VERTICAL
                }
                setBackgroundResource(R.drawable.bg_pin_dot_empty)
            }
            pinDotsContainer.addView(dot)
            dotViews.add(dot)
        }
    }

    private fun updateDots() {
        for (i in dotViews.indices) {
            if (i < currentInput.length) {
                dotViews[i].setBackgroundResource(R.drawable.bg_pin_dot_filled)
            } else {
                dotViews[i].setBackgroundResource(R.drawable.bg_pin_dot_empty)
            }
        }
    }

    private fun setupKeypad() {
        val digitButtons = mapOf(
            R.id.btn0 to '0',
            R.id.btn1 to '1',
            R.id.btn2 to '2',
            R.id.btn3 to '3',
            R.id.btn4 to '4',
            R.id.btn5 to '5',
            R.id.btn6 to '6',
            R.id.btn7 to '7',
            R.id.btn8 to '8',
            R.id.btn9 to '9'
        )

        for ((id, digit) in digitButtons) {
            findViewById<View>(id).setOnClickListener {
                onDigitPressed(digit)
            }
        }

        findViewById<View>(R.id.btnBackspace).setOnClickListener {
            if (currentInput.isNotEmpty()) {
                currentInput.deleteCharAt(currentInput.length - 1)
                updateDots()
            }
        }

        findViewById<View>(R.id.btnExit).setOnClickListener {
            exitToHome()
        }
    }

    private fun onDigitPressed(digit: Char) {
        if (currentInput.length >= expectedPinLength) return

        currentInput.append(digit)
        updateDots()

        if (currentInput.length == expectedPinLength) {
            val entered = currentInput.toString()
            if (AppPreferences.verifyPin(this, entered)) {
                if (isVerifySelf) {
                    setResult(RESULT_VERIFIED)
                    finish()
                    overridePendingTransition(0, 0)
                } else {
                    targetPackage?.let { AppLockMonitorService.markPackageUnlocked(it) }
                    finish()
                    overridePendingTransition(0, 0)
                }
            } else {
                currentInput.clear()
                updateDots()
                tvPrompt.setTextColor(Color.parseColor("#F87171"))
                tvPrompt.text = "Sai mã PIN! Vui lòng thử lại"
            }
        }
    }

    private fun exitToHome() {
        AppLockMonitorService.clearLockScreenShowing(targetPackage)
        if (isVerifySelf) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    override fun onStop() {
        super.onStop()
        AppLockMonitorService.clearLockScreenShowing(targetPackage)
    }
}
