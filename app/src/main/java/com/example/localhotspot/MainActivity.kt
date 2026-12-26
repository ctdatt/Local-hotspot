package com.example.localhotspot

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvSsid: TextView
    private lateinit var tvPassword: TextView
    private lateinit var btnToggle: Button
    private lateinit var wifiManager: WifiManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }

        tvStatus = TextView(this).apply {
            text = "Chưa bật"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
        }

        tvSsid = TextView(this).apply {
            text = "SSID: —"
            textSize = 16f
            setPadding(0, 60, 0, 0)
            setTextIsSelectable(true)
        }

        tvPassword = TextView(this).apply {
            text = "Mật khẩu: —"
            textSize = 16f
            setPadding(0, 20, 0, 0)
            setTextIsSelectable(true)
        }

        btnToggle = Button(this).apply {
            text = "Bật hotspot"
            setOnClickListener {
                if (reservation != null) {
                    stopHotspot()
                } else {
                    ensurePermissionAndStart()
                }
            }
        }

        root.addView(tvStatus)
        root.addView(tvSsid)
        root.addView(tvPassword)
        root.addView(btnToggle, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 80 })

        setContentView(root)

        reservation?.let { r ->
            updateActiveUi(r.wifiConfiguration?.SSID, r.wifiConfiguration?.preSharedKey)
        }
    }

    private fun ensurePermissionAndStart() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            Manifest.permission.ACCESS_FINE_LOCATION
        }

        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            startHotspot()
        } else {
            requestPermissions(arrayOf(permission), 1001)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startHotspot()
        } else {
            Toast.makeText(this, "Cần quyền để tạo hotspot", Toast.LENGTH_LONG).show()
        }
    }

    private fun startHotspot() {
        tvStatus.text = "Đang khởi động..."
        btnToggle.isEnabled = false

        val callback = object : WifiManager.LocalOnlyHotspotCallback() {
            override fun onStarted(r: WifiManager.LocalOnlyHotspotReservation) {
                reservation = r
                val cfg = r.wifiConfiguration
                runOnUiThread { updateActiveUi(cfg?.SSID, cfg?.preSharedKey) }
            }

            override fun onStopped() {
                reservation = null
                runOnUiThread {
                    tvStatus.text = "Đã tắt"
                    tvSsid.text = "SSID: —"
                    tvPassword.text = "Mật khẩu: —"
                    btnToggle.text = "Bật hotspot"
                    btnToggle.isEnabled = true
                }
            }

            override fun onFailed(reason: Int) {
                reservation = null
                val msg = when (reason) {
                    WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL -> "Không có kênh Wi-Fi"
                    WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE -> "Chế độ không tương thích"
                    WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED -> "Không được phép"
                    else -> "Lỗi mã $reason"
                }
                runOnUiThread {
                    tvStatus.text = "Lỗi: $msg"
                    btnToggle.isEnabled = true
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                }
            }
        }

        try {
            wifiManager.startLocalOnlyHotspot(callback, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            tvStatus.text = "Lỗi: ${e.message}"
            btnToggle.isEnabled = true
        }
    }

    private fun updateActiveUi(ssid: String?, password: String?) {
        tvStatus.text = "Đang hoạt động (không có internet)"
        tvSsid.text = "SSID: ${ssid ?: "?"}"
        tvPassword.text = "Mật khẩu: ${password ?: "?"}"
        btnToggle.text = "Tắt hotspot"
        btnToggle.isEnabled = true
    }

    private fun stopHotspot() {
        reservation?.close()
    }

    companion object {
        private var reservation: WifiManager.LocalOnlyHotspotReservation? = null
    }
}
