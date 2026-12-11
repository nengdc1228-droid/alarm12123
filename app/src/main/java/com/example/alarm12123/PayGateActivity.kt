package com.example.alarm12123

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 付费页：试用到期后显示。展示收款码、设备码（发给作者换激活码）、激活码输入。
 */
class PayGateActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pay_gate)

        val df = SimpleDateFormat("yyyy年M月d日", Locale.CHINA)

        findViewById<TextView>(R.id.tvExpiry).text = if (License.expiry(this) > 0) {
            "授权已于 ${df.format(Date(License.expiry(this)))} 到期，续费后可继续使用"
        } else {
            "免费试用期（90天）已结束，续费后可继续使用"
        }

        val code = License.deviceCode(this)
        findViewById<TextView>(R.id.tvDevice).text = code
        findViewById<Button>(R.id.btnCopyDevice).setOnClickListener {
            val cm = getSystemService(ClipboardManager::class.java)
            cm.setPrimaryClip(ClipData.newPlainText("device_code", code))
            Toast.makeText(this, "设备码已复制，可粘贴发给作者", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnActivate).setOnClickListener {
            val input = findViewById<EditText>(R.id.etCode).text.toString()
            if (License.tryActivate(this, input)) {
                Toast.makeText(this, "激活成功！已解锁一年", Toast.LENGTH_LONG).show()
                finish()
            } else {
                Toast.makeText(this, "激活码不正确，请核对后重试", Toast.LENGTH_LONG).show()
            }
        }
    }
}
