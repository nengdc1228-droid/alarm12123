package com.example.alarm12123

import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

/**
 * 授权管理（方案B：按年发码）：前150天免费试用；每次激活解锁365天。
 * 激活码 = SHA-256(设备码|第几次激活|盐) 前8位大写 —— 与设备+次数绑定。
 * 每次续费需要新的一次数（旧码自动失效），防止老用户拿老码无限续期。
 * 无服务器方案，防改手机时间续命（记录见过的最大时间戳）。
 */
object License {

    // 盐值：与激活码生成器网页保持一致，请勿外泄、勿上传GitHub公开仓库
    private const val SECRET = "NQTX#2026#license"
    const val TRIAL_DAYS = 150L
    private const val YEAR_DAYS = 365L
    private const val DAY_MS = 24L * 60 * 60 * 1000

    private fun prefs(context: Context) =
        context.getSharedPreferences("license", Context.MODE_PRIVATE)

    /** 本机设备码（安卓8+对同一签名App稳定不变） */
    fun deviceCode(context: Context): String =
        (Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN").uppercase()

    /** 当前是第几次激活（从未激活=1，激活过一次后=2，依此类推） */
    fun activationPeriod(context: Context): Long =
        prefs(context).getLong("acts", 0L) + 1L

    /** "第period次激活"对应的激活码 */
    fun expectedCode(context: Context, period: Long): String {
        val input = deviceCode(context) + "|" + period + "|" + SECRET
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return hex.substring(0, 8).uppercase()
    }

    /** 当前是否被锁（试用到期且未激活/授权过期）。同时负责首次启动记录和时钟回拨防护 */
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

    /** 试用期的精确到期时间戳（首次启动时间 + 试用天数） */
    fun trialEndsAt(context: Context): Long {
        val p = prefs(context)
        val ref = maxOf(System.currentTimeMillis(), p.getLong("max_time", 0L))
        val first = p.getLong("first", ref)
        return first + TRIAL_DAYS * DAY_MS
    }

    /** 当前授权到期时间戳（未激活返回0） */
    fun expiry(context: Context): Long = prefs(context).getLong("expiry", 0L)

    /** 尝试激活：只接受"当前这次"对应的激活码；成功后次数+1并解锁365天 */
    fun tryActivate(context: Context, code: String): Boolean {
        val p = prefs(context)
        val period = p.getLong("acts", 0L) + 1L
        if (code.trim().uppercase() != expectedCode(context, period)) return false
        val now = System.currentTimeMillis()
        val ref = maxOf(now, p.getLong("max_time", 0L))
        if (ref > p.getLong("max_time", 0L)) p.edit().putLong("max_time", ref).apply()
        val newExpiry = maxOf(ref, p.getLong("expiry", 0L)) + YEAR_DAYS * DAY_MS
        p.edit().putLong("expiry", newExpiry).putLong("acts", period).apply()
        return true
    }
}
