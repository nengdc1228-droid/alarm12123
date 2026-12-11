package com.example.alarm12123

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView

/**
 * 全屏报警界面：点亮屏幕、锁屏上也显示，显示报警来源App和命中的关键词，点"我知道了"停止报警
 */
class AlarmActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
        setContentView(R.layout.activity_alarm)

        // 显示本次报警的来源：哪个App、命中什么关键词、通知原文
        val prefs = getSharedPreferences(NotifyService.PREFS, MODE_PRIVATE)
        val parts = prefs.getString(NotifyService.KEY_TRIGGER, null)?.split("\n")
        if (parts != null && parts.size >= 2) {
            val appLabel = parts[0]
            val word = parts[1]
            val title = parts.getOrElse(2) { "" }
            val text = parts.getOrElse(3) { "" }
            val head = findViewById<TextView>(R.id.tvAlarmHead)
            val source = findViewById<TextView>(R.id.tvAlarmSource)
            if (appLabel.contains("12123")) {
                head.text = "违停通知！"
                source.text = "来自交管12123 · 命中关键词：$word · 请立刻去挪车"
            } else {
                head.text = "收到重要通知！"
                source.text = "来自$appLabel · 命中关键词：$word"
            }
            findViewById<TextView>(R.id.tvAlarmContent).text =
                listOf(title, text).filter { it.isNotBlank() }.joinToString("\n")
        }

        findViewById<Button>(R.id.btnStopAlarm).setOnClickListener { finish() }
    }

    override fun onDestroy() {
        super.onDestroy()
        AlarmController.stop(this)
    }
}
