package com.studenttimemanage.android.data

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings

/**
 * 本地会话：token、用户标识、角色与家庭归属、当前选中孩子、设备标识。
 * 角色 / 家庭归属由登录响应 member 直接回填；未入家庭时保持默认值。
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
    fun avatarUrl(): String = sp.getString(KEY_AVATAR, "") ?: ""
    fun familyId(): Long = sp.getLong(KEY_FAMILY_ID, 0L)
    /** 0 主家长 / 1 共管家长 / 2 孩子；-1 表示尚未回填 */
    fun role(): Int = sp.getInt(KEY_ROLE, -1)
    fun memberStatus(): Int = sp.getInt(KEY_MEMBER_STATUS, MemberStatus.ACTIVE)
    fun alias(): String = sp.getString(KEY_ALIAS, "") ?: ""
    fun deviceId(): String? = sp.getString(KEY_DEVICE, null)

    /** 家长当前选中的孩子 userId；孩子端即本人 */
    fun selectedStudentId(): Long = sp.getLong(KEY_STUDENT_ID, 0L)

    fun isLoggedIn(): Boolean = !token().isNullOrBlank()
    fun isParent(): Boolean = role() == Roles.PRIMARY_PARENT || role() == Roles.GUARDIAN_PARENT
    fun isPrimaryParent(): Boolean = role() == Roles.PRIMARY_PARENT
    fun isChild(): Boolean = role() == Roles.CHILD

    fun saveLogin(token: String, user: AuthUser?, member: Member?) {
        val edit = sp.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_USER_ID, user?.id ?: 0L)
            .putString(KEY_NICKNAME, user?.nickname ?: "")
            .putString(KEY_AVATAR, user?.avatarUrl ?: "")
        if (member != null) {
            edit.putLong(KEY_FAMILY_ID, member.familyId)
                .putInt(KEY_ROLE, member.role)
                .putInt(KEY_MEMBER_STATUS, member.status)
                .putString(KEY_ALIAS, member.alias)
            if (member.role == Roles.CHILD) {
                edit.putLong(KEY_STUDENT_ID, member.userId)
            }
        }
        edit.apply()
    }

    /** 登录后若未带 member，可由家庭成员列表回填本人归属 */
    fun saveMembership(member: Member) {
        sp.edit()
            .putLong(KEY_FAMILY_ID, member.familyId)
            .putInt(KEY_ROLE, member.role)
            .putInt(KEY_MEMBER_STATUS, member.status)
            .putString(KEY_ALIAS, member.alias)
            .apply()
    }

    fun setSelectedStudent(studentId: Long) {
        sp.edit().putLong(KEY_STUDENT_ID, studentId).apply()
    }

    fun clear() {
        sp.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_NICKNAME)
            .remove(KEY_AVATAR)
            .remove(KEY_FAMILY_ID)
            .remove(KEY_ROLE)
            .remove(KEY_MEMBER_STATUS)
            .remove(KEY_ALIAS)
            .remove(KEY_STUDENT_ID)
            .apply()
    }

    private const val KEY_TOKEN = "token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_NICKNAME = "nickname"
    private const val KEY_AVATAR = "avatar_url"
    private const val KEY_FAMILY_ID = "family_id"
    private const val KEY_ROLE = "role"
    private const val KEY_MEMBER_STATUS = "member_status"
    private const val KEY_ALIAS = "alias"
    private const val KEY_STUDENT_ID = "student_id"
    private const val KEY_DEVICE = "device_id"
}
