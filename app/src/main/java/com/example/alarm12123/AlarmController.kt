package com.example.alarm12123

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat

/**
 * 报警控制器：最大音量循环播放闹铃 + 节律震动 + 全屏提醒通知
 */
object AlarmController {

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    val isRinging: Boolean get() = player != null

    fun start(context: Context) {
        if (player != null) return // 已经在响，避免重复叠加

        // 把闹钟音量拉到最大
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.setStreamVolume(
            AudioManager.STREAM_ALARM,
            audio.getStreamMaxVolume(AudioManager.STREAM_ALARM),
            0
        )

        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        try {
            player = MediaPlayer().apply {
                setDataSource(context, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            player?.release()
            player = null
        }

        vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        vibrator?.let { v ->
            val pattern = longArrayOf(0, 800, 400, 800, 400) // 震0.8s 停0.4s 循环
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(pattern, 0)
            }
        }

        postAlarmNotification(context)
    }

    fun stop(context: Context) {
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        vibrator?.cancel()
        vibrator = null
        try {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .cancel(1001)
        } catch (_: Exception) {
        }
    }

    private fun postAlarmNotification(context: Context) {
        // 点一下通知 / 全屏弹窗 → 打开报警界面
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // 通知上的"停止报警"按钮 → 让服务停止响铃
        val stop = PendingIntent.getService(
            context, 1,
            Intent(context, NotifyService::class.java).setAction(NotifyService.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, NotifyService.CHANNEL_ALARM)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("违停通知！请立刻挪车")
            .setContentText("检测到交管12123的违停推送")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(open, true)
            .addAction(0, "停止报警", stop)
            .build()
        try {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .notify(1001, n)
        } catch (_: SecurityException) {
            // 未授予通知权限时忽略，响铃和震动仍然有效
        }
    }
}
