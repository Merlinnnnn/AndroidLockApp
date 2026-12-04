package com.tri.applocker

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.Collator
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var adapter: AppListAdapter
    private lateinit var bannerServiceStatus: LinearLayout
    private lateinit var layoutPermissionActions: LinearLayout
    private lateinit var tvServiceTitle: TextView
    private lateinit var tvServiceDesc: TextView
    private lateinit var btnGrantPermission: Button
    private lateinit var btnUnlockRestricted: Button
    private lateinit var tvLockedCount: TextView
    private lateinit var switchMasterLock: SwitchCompat
    private lateinit var progressBar: ProgressBar

    private var isSessionVerified = false
    private val bgExecutor = Executors.newSingleThreadExecutor()

    private val verifyPinLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == LockActivity.RESULT_VERIFIED) {
            isSessionVerified = true
            loadInstalledApps()
        } else {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bannerServiceStatus = findViewById(R.id.bannerServiceStatus)
        layoutPermissionActions = findViewById(R.id.layoutPermissionActions)
        tvServiceTitle = findViewById(R.id.tvServiceTitle)
        tvServiceDesc = findViewById(R.id.tvServiceDesc)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
        btnUnlockRestricted = findViewById(R.id.btnUnlockRestricted)
        tvLockedCount = findViewById(R.id.tvLockedCount)
        switchMasterLock = findViewById(R.id.switchMasterLock)
        progressBar = findViewById(R.id.progressBar)

        val rvApps = findViewById<RecyclerView>(R.id.rvApps)
        rvApps.layoutManager = LinearLayoutManager(this)
        adapter = AppListAdapter { appItem, isLocked ->
            AppPreferences.setPackageLocked(this, appItem.packageName, isLocked)
            updateLockedCountText()
            AppLockMonitorService.syncServiceState(this)
            updatePermissionBanner()
        }
        rvApps.adapter = adapter

        findViewById<Button>(R.id.btnChangePin).setOnClickListener {
            showPinSetupDialog(isFirstTime = false)
        }

        findViewById<Button>(R.id.btnWipeAndUninstall).setOnClickListener {
            showWipeAndUninstallDialog()
        }

        btnGrantPermission.setOnClickListener {
            requestMissingPermission()
        }

        btnUnlockRestricted.setOnClickListener {
            showRestrictedSettingsHelperDialog()
        }

        switchMasterLock.isChecked = AppPreferences.isLockEnabled(this)
        switchMasterLock.setOnCheckedChangeListener { _, isChecked ->
            AppPreferences.setLockEnabled(this, isChecked)
            AppLockMonitorService.syncServiceState(this)
            updatePermissionBanner()
        }

        findViewById<EditText>(R.id.etSearch).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                adapter.filter(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        if (!AppPreferences.hasPin(this)) {
            isSessionVerified = true
            showPinSetupDialog(isFirstTime = true)
            loadInstalledApps()
        } else {
            val verifyIntent = Intent(this, LockActivity::class.java).apply {
                putExtra(LockActivity.EXTRA_VERIFY_SELF, true)
            }
            verifyPinLauncher.launch(verifyIntent)
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionBanner()
        updateLockedCountText()
        AppLockMonitorService.syncServiceState(this)
    }

    private fun updateLockedCountText() {
        val count = AppPreferences.getLockedPackages(this).size
        tvLockedCount.text = "Đang bảo vệ: $count ứng dụng"
    }

    private fun updatePermissionBanner() {
        val hasUsage = PermissionHelper.hasUsageStatsPermission(this)
        val hasOverlay = PermissionHelper.hasOverlayPermission(this)
        val showRestrictedBtn = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        when {
            !hasUsage -> {
                bannerServiceStatus.visibility = View.VISIBLE
                layoutPermissionActions.visibility = View.VISIBLE
                tvServiceTitle.text = "⚠️ Bước 1/2: Cấp quyền Truy cập dữ liệu sử dụng"
                tvServiceTitle.setTextColor(Color.parseColor("#D97706"))
                tvServiceDesc.text = if (showRestrictedBtn) {
                    "Nếu máy báo 'Từ chối / Cài đặt bị hạn chế': hãy bấm 'Bật Bước 1' 1 lần trước, sau đó bấm nút 'Bị báo từ chối? Mở khóa' bên dưới."
                } else {
                    "Dùng thay Trợ Năng để KHÔNG bị chặn bởi App Ngân Hàng."
                }
                btnUnlockRestricted.visibility = if (showRestrictedBtn) View.VISIBLE else View.GONE
                btnGrantPermission.text = "Bật Bước 1"
            }
            !hasOverlay -> {
                bannerServiceStatus.visibility = View.VISIBLE
                layoutPermissionActions.visibility = View.VISIBLE
                tvServiceTitle.text = "⚠️ Bước 2/2: Cấp quyền Hiển thị trên ứng dụng khác"
                tvServiceTitle.setTextColor(Color.parseColor("#D97706"))
                tvServiceDesc.text = if (showRestrictedBtn) {
                    "Cho phép bung màn hình nhập PIN. Nếu công tắc bị làm mờ/từ chối, bấm 'Bị báo từ chối? Mở khóa'."
                } else {
                    "Cho phép bung màn hình nhập mã PIN ngay khi mở ứng dụng bị khóa."
                }
                btnUnlockRestricted.visibility = if (showRestrictedBtn) View.VISIBLE else View.GONE
                btnGrantPermission.text = "Bật Bước 2"
            }
            else -> {
                bannerServiceStatus.visibility = View.VISIBLE
                layoutPermissionActions.visibility = View.GONE
                val lockedCount = AppPreferences.getLockedPackages(this).size
                val masterOn = AppPreferences.isLockEnabled(this)
                if (!masterOn) {
                    tvServiceTitle.text = "⏸ Đang tạm tắt khóa ứng dụng"
                    tvServiceTitle.setTextColor(Color.parseColor("#64748B"))
                    tvServiceDesc.text = "Tiến trình nền đã dừng hoàn toàn (0% RAM & 0% CPU)"
                } else if (lockedCount == 0) {
                    tvServiceTitle.text = "✅ Đã đủ quyền (Tương thích 100% Ngân Hàng)"
                    tvServiceTitle.setTextColor(Color.parseColor("#059669"))
                    tvServiceDesc.text = "Hãy gạt công tắc chọn ít nhất 1 ứng dụng bên dưới để bắt đầu khóa"
                } else {
                    tvServiceTitle.text = "🛡️ Đang bảo vệ an toàn ($lockedCount ứng dụng)"
                    tvServiceTitle.setTextColor(Color.parseColor("#059669"))
                    tvServiceDesc.text = "Tự động ngủ 0% CPU khi tắt màn hình • Vào Ngân Hàng bình thường"
                }
            }
        }
    }

    private fun requestMissingPermission() {
        if (!PermissionHelper.hasUsageStatsPermission(this)) {
            // Note: Passing package URI to ACTION_USAGE_ACCESS_SETTINGS is rejected on several OEM ROMs when not in Dev mode.
            // Opening the standard Usage Access list works reliably across Samsung, Xiaomi, OPPO, Vivo, Pixel.
            val openedSpecific = try {
                val specificIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                }
                if (specificIntent.resolveActivity(packageManager) != null) {
                    startActivity(specificIntent)
                    true
                } else {
                    false
                }
            } catch (_: Exception) {
                false
            }

            if (!openedSpecific) {
                try {
                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                } catch (_: Exception) {
                    openAppDetailsPage()
                }
            }

            Toast.makeText(
                this,
                "Chọn 'Khóa Ứng Dụng' -> Gạt bật quyền (Nếu bị báo hạn chế, quay lại bấm nút Mở khóa)",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (!PermissionHelper.hasOverlayPermission(this)) {
            val openedSpecific = try {
                val specificIntent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(specificIntent)
                true
            } catch (_: Exception) {
                false
            }

            if (!openedSpecific) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                } catch (_: Exception) {
                    openAppDetailsPage()
                }
            }

            Toast.makeText(
                this,
                "Chọn 'Khóa Ứng Dụng' -> Cho phép hiển thị trên ứng dụng khác",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun showRestrictedSettingsHelperDialog() {
        AlertDialog.Builder(this)
            .setTitle("Mở khóa hạn chế nhanh (5 giây)")
            .setMessage(
                "Trên Android 13+, file APK cài ngoài CH Play sẽ bị chặn gạt quyền lần đầu. Cách mở chỉ riêng cho ứng dụng này (các app khác vẫn được bảo vệ 100%):\n\n" +
                    "1️⃣ Đảm bảo bạn đã bấm 'Bật Bước 1' và thấy thông báo từ chối ít nhất 1 lần.\n" +
                    "2️⃣ Bấm nút 'Mở Thông Tin App' ngay bên dưới.\n" +
                    "3️⃣ Chạm dấu 3 chấm dọc (⋮) ở góc trên bên phải màn hình (hoặc kéo xuống cuối trang trên máy Xiaomi) -> Chọn 'Cho phép cài đặt bị hạn chế'.\n" +
                    "4️⃣ Quay lại đây bấm 'Bật Bước 1' là gạt được ngay!"
            )
            .setPositiveButton("Mở Thông Tin App ngay") { _, _ ->
                openAppDetailsPage()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun openAppDetailsPage() {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(intent)
            Toast.makeText(
                this,
                "Bấm dấu ⋮ (góc trên bên phải) -> Cho phép cài đặt bị hạn chế",
                Toast.LENGTH_LONG
            ).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Không thể mở trang Thông tin ứng dụng", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showWipeAndUninstallDialog() {
        AlertDialog.Builder(this)
            .setTitle("Xóa sạch dữ liệu / Gỡ cài đặt")
            .setMessage(
                "Ứng dụng lưu 100% dữ liệu trong vùng nhớ nội bộ riêng và đã chặn sao lưu đám mây (allowBackup=false).\n\n" +
                    "• Nếu bạn gỡ cài đặt bình thường từ màn hình chính, Android cũng tự động xóa sạch 100% dữ liệu.\n" +
                    "• Hoặc chọn bên dưới để hủy ngay toàn bộ mật khẩu PIN, danh sách khóa, bộ nhớ đệm và gỡ app luôn:"
            )
            .setPositiveButton("Xóa sạch & Gỡ App") { _, _ ->
                performCompleteWipe(alsoUninstall = true)
            }
            .setNeutralButton("Chỉ xóa sạch Data") { _, _ ->
                performCompleteWipe(alsoUninstall = false)
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun performCompleteWipe(alsoUninstall: Boolean) {
        stopService(Intent(this, AppLockMonitorService::class.java))
        AppLockMonitorService.resetSession()
        AppPreferences.wipeAllData(this)

        if (alsoUninstall) {
            Toast.makeText(
                this,
                "Đã xóa sạch 100% dữ liệu! Bấm OK để gỡ ứng dụng.",
                Toast.LENGTH_LONG
            ).show()
            val uninstallIntent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:$packageName")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(uninstallIntent)
            finishAndRemoveTask()
        } else {
            val clearedByOs = AppPreferences.clearApplicationUserDataViaOs(this)
            if (!clearedByOs) {
                Toast.makeText(this, "Đã xóa sạch toàn bộ dữ liệu!", Toast.LENGTH_SHORT).show()
                recreate()
            }
        }
    }

    private fun showPinSetupDialog(isFirstTime: Boolean) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
        }

        val etPin = EditText(this).apply {
            hint = "Nhập mã PIN mới (4 - 6 chữ số)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(6))
        }

        val etConfirm = EditText(this).apply {
            hint = "Nhập lại mã PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(6))
        }

        container.addView(etPin)
        container.addView(etConfirm)

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (isFirstTime) "Tạo mã PIN bảo vệ" else "Đổi mã PIN")
            .setMessage("Mã PIN được băm SHA-256 và lưu cục bộ trên máy (tự xóa sạch 100% khi gỡ app).")
            .setView(container)
            .setCancelable(!isFirstTime)
            .setPositiveButton("Lưu mã PIN", null)
            .apply {
                if (!isFirstTime) {
                    setNegativeButton("Hủy", null)
                }
            }
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val pin = etPin.text?.toString()?.trim() ?: ""
                val confirm = etConfirm.text?.toString()?.trim() ?: ""

                if (pin.length !in 4..6 || !pin.all { it.isDigit() }) {
                    etPin.error = "Mã PIN phải gồm từ 4 đến 6 chữ số"
                    return@setOnClickListener
                }
                if (pin != confirm) {
                    etConfirm.error = "Mã PIN nhập lại không khớp"
                    return@setOnClickListener
                }

                AppPreferences.setPin(this, pin)
                AppLockMonitorService.syncServiceState(this)
                Toast.makeText(this, "Đã lưu mã PIN thành công!", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
        }

        dialog.show()
    }

    private fun loadInstalledApps() {
        progressBar.visibility = View.VISIBLE
        bgExecutor.execute {
            val pm = packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            val lockedSet = AppPreferences.getLockedPackages(this)
            val seenPackages = HashSet<String>()
            val items = ArrayList<AppItem>()

            val homePackages = HashSet<String>()
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val homeResolve = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(homeIntent, 0)
            }
            for (h in homeResolve) {
                h.activityInfo?.packageName?.let { homePackages.add(it) }
            }

            for (info in resolveInfos) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == packageName || homePackages.contains(pkg) || !seenPackages.add(pkg)) {
                    continue
                }
                val label = info.loadLabel(pm)?.toString() ?: pkg
                val icon = info.loadIcon(pm)
                items.add(
                    AppItem(
                        appName = label,
                        packageName = pkg,
                        icon = icon,
                        isLocked = lockedSet.contains(pkg)
                    )
                )
            }

            val collator = Collator.getInstance(Locale("vi", "VN"))
            items.sortWith { a, b ->
                if (a.isLocked != b.isLocked) {
                    if (a.isLocked) -1 else 1
                } else {
                    collator.compare(a.appName, b.appName)
                }
            }

            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    progressBar.visibility = View.GONE
                    adapter.submitList(items)
                    updateLockedCountText()
                }
            }
        }
    }

    override fun onDestroy() {
        bgExecutor.shutdownNow()
        super.onDestroy()
    }
}
