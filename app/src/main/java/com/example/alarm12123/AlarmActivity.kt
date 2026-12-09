package com.example.alarm12123

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button

/**
 * 全屏报警界面：点亮屏幕、锁屏上也显示，点"我知道了"停止报警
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
        findViewById<Button>(R.id.btnStopAlarm).setOnClickListener { finish() }
    }

    override fun onDestroy() {
        super.onDestroy()
        AlarmController.stop(this)
    }
}
