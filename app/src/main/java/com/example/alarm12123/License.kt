package com.example.alarm12123

import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

/**
 * 授权管理：前90天免费试用，激活后解锁365天。
 * 激活码 = SHA-256(设备码|盐) 前8位大写 —— 激活码与设备绑定，换设备需重新申请。
 * 无服务器方案，防普通用户改手机时间续命（记录见过的最大时间戳）。
 */
object License {

    // 盐值：与激活码生成器网页保持一致，请勿外泄、勿上传GitHub公开仓库
    private const val SECRET = "NQTX#2026#license"
    private const val TRIAL_DAYS = 150L
    private const val YEAR_DAYS = 365L
    private const val DAY_MS = 24L * 60 * 60 * 1000

    private fun prefs(context: Context) =
        context.getSharedPreferences("license", Context.MODE_PRIVATE)

    /** 本机设备码（安卓8+对同一签名App稳定不变） */
    fun deviceCode(context: Context): String =
        (Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN").uppercase()

    /** 该设备对应的激活码 */
    fun expectedCode(context: Context): String {
        val input = deviceCode(context) + "|" + SECRET
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return hex.substring(0, 8).uppercase()
    }

    /** 当前是否被锁（试用到期且未激活）。同时负责首次启动记录和时钟回拨防护 */
    fun isLocked(context: Context): Boolean {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val last = p.getLong("max_time", 0L)
        // 取当前时间与历史最大时间中较大的作为参考，防止改时间续命
        val ref = maxOf(now, last)
        if (ref > last) p.edit().putLong("max_time", ref).apply()
        if (!p.contains("first")) p.edit().putLong("first", ref).apply()

        val first = p.getLong("first", ref)
        val expiry = p.getLong("expiry", 0L)
        return ref >= expiry && ref >= first + TRIAL_DAYS * DAY_MS
    }

    /** 距试用结束还剩几天 */
    fun trialDaysLeft(context: Context): Long {
        val p = prefs(context)
        val ref = maxOf(System.currentTimeMillis(), p.getLong("max_time", 0L))
        val first = p.getLong("first", ref)
        return ((first + TRIAL_DAYS * DAY_MS - ref) / DAY_MS) + 1
    }

    /** 当前授权到期时间戳（未激活返回0） */
    fun expiry(context: Context): Long = prefs(context).getLong("expiry", 0L)

    /** 尝试激活，成功返回true并解锁365天（在现有到期时间基础上顺延） */
    fun tryActivate(context: Context, code: String): Boolean {
        if (code.trim().uppercase() != expectedCode(context)) return false
        val p = prefs(context)
        val ref = maxOf(System.currentTimeMillis(), p.getLong("max_time", 0L))
        val newExpiry = maxOf(ref, p.getLong("expiry", 0L)) + YEAR_DAYS * DAY_MS
        p.edit().putLong("expiry", newExpiry).apply()
        return true
    }
}
