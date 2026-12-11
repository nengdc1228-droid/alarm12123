package com.example.alarm12123

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject

class NotifyService : NotificationListenerService() {

    companion object {
        // 未做任何选择时的兜底目标（交管12123 包名候选）
        val TARGET_PACKAGES = setOf("com.gov.itsvsg.android.gj12123")

        // 默认关键词（主界面可改）
        val DEFAULT_WORDS = listOf("违停", "违法停车", "停车告知", "挪车", "拖移", "立即驶离")

        const val CHANNEL_ALARM = "alarm_12123"
        const val ACTION_STOP = "com.example.alarm12123.STOP_ALARM"
        const val PREFS = "monitor"
        const val KEY_LAST = "last_notify"
        const val KEY_APPS = "target_apps"       // 用户勾选的监控App包名集合
        const val KEY_WORDS = "keywords"         // 全局默认关键词，逗号分隔
        const val KEY_OVERRIDES = "app_keywords" // 每个App的专属关键词 JSON：{包名: "kw1,kw2"}
        const val KEY_TRIGGER = "last_trigger"   // 最近一次报警的来源信息（App名/关键词/通知内容）

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALARM, "挪车报警", NotificationManager.IMPORTANCE_HIGH).apply {
                    // 声音由 AlarmController 用 MediaPlayer 循环播放，通道本身不发声，避免重叠
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)

        // 记录最近一条通知
        prefs.edit()
            .putString(KEY_LAST, "包名: $pkg\n标题: $title\n内容: $text\n$bigText")
            .apply()

        // 监控目标：用户勾选的App；没勾选过则默认按 12123 兜底
        val chosen = prefs.getStringSet(KEY_APPS, null)
        val isTarget = if (chosen.isNullOrEmpty()) {
            pkg in TARGET_PACKAGES || pkg.contains("12123")
        } else {
            pkg in chosen
        }
        if (!isTarget) return

        // 触发关键词（并集模式）：设置过专属关键词的App = 专属+全局都生效；没设置专属的 = 只用全局
        val globalWords = prefs.getString(KEY_WORDS, null)
            ?.split(",", "，", "、")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_WORDS
        val ownWords = try {
            JSONObject(prefs.getString(KEY_OVERRIDES, "{}") ?: "{}")
                .optString(pkg).takeIf { it.isNotBlank() }
                ?.split(",", "，", "、")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        } ?: emptyList()
        val words = (ownWords + globalWords).distinct()

        val fullText = "$title $text $bigText"
        val hit = words.firstOrNull { fullText.contains(it) }
        if (hit != null) {
            // 未付费到期后：不再触发报警
            if (License.isLocked(this)) return
            // 记录报警来源信息，供全屏报警页显示"来自哪个App、命中什么关键词"
            val appLabel = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Exception) {
                pkg
            }
            prefs.edit()
                .putString(KEY_TRIGGER, "$appLabel\n$hit\n$title\n${if (bigText.isNotBlank()) bigText else text}")
                .apply()
            AlarmController.start(this)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) AlarmController.stop(this)
        return super.onStartCommand(intent, flags, startId)
    }
}
