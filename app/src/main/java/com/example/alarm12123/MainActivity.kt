package com.example.alarm12123

import android.Manifest
import android.app.Activity
import androidx.core.app.NotificationManagerCompat
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        NotifyService.createChannels(this)

        // Android 13+ 需要通知权限（用于弹全屏报警通知）
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        findViewById<Button>(R.id.btnGrant).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(android.net.Uri.parse("package:$packageName"))
            )
        }
        findViewById<Button>(R.id.btnPickApps).setOnClickListener {
            startActivity(Intent(this, AppPickerActivity::class.java))
        }
        findViewById<Button>(R.id.btnSaveWords).setOnClickListener {
            val words = findViewById<EditText>(R.id.etKeywords).text.toString()
            getSharedPreferences(NotifyService.PREFS, MODE_PRIVATE)
                .edit().putString(NotifyService.KEY_WORDS, words).apply()
            Toast.makeText(this, "关键词已保存", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnTest).setOnClickListener { AlarmController.start(this) }
        findViewById<Button>(R.id.btnStop).setOnClickListener { AlarmController.stop(this) }

        // 关键词编辑框：已保存过就显示保存值，否则显示默认
        val saved = getSharedPreferences(NotifyService.PREFS, MODE_PRIVATE)
            .getString(NotifyService.KEY_WORDS, null)
        findViewById<EditText>(R.id.etKeywords).setText(
            saved ?: NotifyService.DEFAULT_WORDS.joinToString(",")
        )
    }

    override fun onResume() {
        super.onResume()
        // 试用到期且未激活 → 强制跳到付费页
        if (License.isLocked(this)) {
            startActivity(Intent(this, PayGateActivity::class.java))
        }

        val granted = NotificationManagerCompat.getEnabledListenerPackages(this)
            .contains(packageName)
        findViewById<TextView>(R.id.tvStatus).text =
            if (granted) "提醒服务：已开启，运行中" else "提醒服务：未开启（点下方第1个按钮去开启）"

        // 授权状态显示：已激活显示有效期，未激活显示试用截止时间（精确到分钟）
        val now = System.currentTimeMillis()
        val exp = License.expiry(this)
        val df = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA)
        findViewById<TextView>(R.id.tvLicense).text = when {
            exp > now -> "已激活，有效期至 ${df.format(Date(exp))}"
            License.isLocked(this) -> "授权状态：已到期，续费后可继续使用"
            else -> "免费试用中，试用期至 ${df.format(Date(License.trialEndsAt(this)))}"
        }

        // 显示当前监控目标
        val prefs = getSharedPreferences(NotifyService.PREFS, MODE_PRIVATE)
        val chosen = prefs.getStringSet(NotifyService.KEY_APPS, null)
        val targetText = if (chosen.isNullOrEmpty()) {
            "默认：交管12123"
        } else {
            val pm = packageManager
            chosen.mapNotNull { p ->
                runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() }
                    .getOrNull()
            }.ifEmpty { chosen.toList() }.joinToString("、")
        }
        findViewById<TextView>(R.id.tvTargets).text = "已开启提醒的App：$targetText"
    }
}
