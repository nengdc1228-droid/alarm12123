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
        val granted = NotificationManagerCompat.getEnabledListenerPackages(this)
            .contains(packageName)
        findViewById<TextView>(R.id.tvStatus).text =
            if (granted) "通知监听权限：已开启，正在监控" else "通知监听权限：未开启（点下方第1个按钮去开启）"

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
        findViewById<TextView>(R.id.tvTargets).text = "当前监控：$targetText"

        // 显示最近一条收到的通知，用来核对包名与通知文字格式
        findViewById<TextView>(R.id.tvLast).text =
            prefs.getString(NotifyService.KEY_LAST,
                "暂未收到任何通知。\n\n收到一条通知后这里会显示它的包名和文字，\n如果没触发报警，多半是关键词没匹配上，在上方修改关键词即可。")
    }
}
