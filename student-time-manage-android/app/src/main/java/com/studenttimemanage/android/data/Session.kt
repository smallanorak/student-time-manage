package com.studenttimemanage.android.data

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings

/**
 * 本地会话：token、用户标识、角色与家庭归属、设备标识。
 * 角色 / 家庭 ID 由登录后拉取家庭成员列表回填。
 */
object Session {

    private const val PREF = "smtm_session"
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        if (deviceId().isNullOrBlank()) {
            val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            val id = (androidId ?: "").ifBlank { "unknown-device" }
            sp.edit().putString(KEY_DEVICE, "dev-$id".take(64)).apply()
        }
    }

    fun token(): String? = sp.getString(KEY_TOKEN, null)
    fun userId(): Long = sp.getLong(KEY_USER_ID, 0L)
    fun nickname(): String = sp.getString(KEY_NICKNAME, "") ?: ""
    fun familyId(): Long = sp.getLong(KEY_FAMILY_ID, 0L)
    /** 0 主家长 / 1 共管家长 / 2 孩子；-1 表示尚未回填 */
    fun role(): Int = sp.getInt(KEY_ROLE, -1)
    fun deviceId(): String? = sp.getString(KEY_DEVICE, null)

    fun isLoggedIn(): Boolean = !token().isNullOrBlank()

    fun saveLogin(token: String, userId: Long, nickname: String) {
        sp.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_USER_ID, userId)
            .putString(KEY_NICKNAME, nickname)
            .apply()
    }

    fun saveMembership(familyId: Long, role: Int) {
        sp.edit().putLong(KEY_FAMILY_ID, familyId).putInt(KEY_ROLE, role).apply()
    }

    fun clear() {
        sp.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_NICKNAME)
            .remove(KEY_FAMILY_ID)
            .remove(KEY_ROLE)
            .apply()
    }

    private const val KEY_TOKEN = "token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_NICKNAME = "nickname"
    private const val KEY_FAMILY_ID = "family_id"
    private const val KEY_ROLE = "role"
    private const val KEY_DEVICE = "device_id"
}
