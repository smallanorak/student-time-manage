package com.studenttimemanage.android.data

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.studenttimemanage.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.lang.reflect.Type
import java.util.concurrent.TimeUnit

class ApiException(val code: Int, override val message: String) : IOException(message)

/**
 * 学生时间管理 C 端接口。所有方法返回可空 data，业务错误抛 [ApiException]。
 * 服务端契约见后端 docs/详细设计.md，Base 路径 /api/v1。
 */
object Api {

    private val gson = Gson()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val baseUrl: String = BuildConfig.API_BASE.trimEnd('/')

    private fun envelopeType(type: Type): Type =
        TypeToken.getParameterized(Envelope::class.java, type).type

    private suspend fun <T> call(method: String, path: String, body: Any?, dataType: Type): T? =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(baseUrl + path)
            Session.token()?.let { builder.header("Authorization", "Bearer $it") }
            val payload = body?.let { gson.toJson(it).toRequestBody(jsonType) }
            when (method) {
                "GET" -> builder.get()
                "POST" -> builder.post(payload ?: ByteArray(0).toRequestBody(jsonType))
                "PUT" -> builder.put(payload ?: ByteArray(0).toRequestBody(jsonType))
                "DELETE" -> builder.delete()
                else -> error("unsupported method $method")
            }
            client.newCall(builder.build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (text.isBlank()) {
                    if (resp.isSuccessful) return@withContext null
                    throw ApiException(resp.code, "HTTP ${resp.code}")
                }
                val env: Envelope<T> = gson.fromJson(text, envelopeType(dataType))
                if (env == null) throw ApiException(resp.code, "响应解析失败")
                if (env.code != 0) throw ApiException(env.code, env.message ?: "请求失败")
                env.data
            }
        }

    private suspend fun postVoid(path: String, body: Any? = null) {
        call<Any>("POST", path, body, Any::class.java)
    }

    // ---------- 账号 ----------

    /** Android 手机号密码登录；无密码时按昵称 + 设备标识首登 */
    suspend fun loginAndroid(phone: String?, password: String?, nickname: String?): AuthData? =
        call("POST", "/auth/login/android", buildMap {
            if (!phone.isNullOrBlank()) put("phone", phone)
            if (!password.isNullOrBlank()) put("password", password)
            if (!nickname.isNullOrBlank()) put("nickname", nickname)
            put("deviceId", Session.deviceId())
        }, AuthData::class.java)

    // ---------- 家庭 ----------

    suspend fun familyMembers(): FamilyMembersData? =
        call("GET", "/families/members", null, FamilyMembersData::class.java)

    suspend fun createFamily(name: String) =
        call<Any>("POST", "/families", mapOf("name" to name), Any::class.java)

    suspend fun joinFamily(joinCode: String, role: Int) =
        call<Any>("POST", "/families/join", mapOf("joinCode" to joinCode, "role" to role), Any::class.java)

    // ---------- 任务模板 ----------

    suspend fun templates(studentId: Long? = null): TaskTemplatesData? {
        val q = if (studentId != null) "?studentId=$studentId" else ""
        return call("GET", "/templates$q", null, TaskTemplatesData::class.java)
    }

    // ---------- 任务实例 ----------

    suspend fun todayTasks(studentId: Long): TaskTodayData? =
        call("GET", "/tasks/today?studentId=$studentId", null, TaskTodayData::class.java)

    suspend fun checkIn(id: Long, remark: String? = null) =
        call<Any>("POST", "/tasks/$id/check-in", mapOf("remark" to remark), Any::class.java)

    suspend fun reviewTask(id: Long, pass: Boolean, note: String? = null) =
        call<Any>("POST", "/tasks/$id/review", mapOf("pass" to pass, "note" to note), Any::class.java)

    suspend fun leaveTask(id: Long, reason: String? = null) =
        call<Any>("POST", "/tasks/$id/leave", mapOf("reason" to reason), Any::class.java)

    suspend fun skipTask(id: Long) =
        call<Any>("POST", "/tasks/$id/skip", null, Any::class.java)

    // ---------- 积分 ----------

    suspend fun pointsAccount(studentId: Long): PointsAccount? =
        call("GET", "/points/account?studentId=$studentId", null, PointsAccount::class.java)

    suspend fun pointsDetails(studentId: Long, page: Int = 1, size: Int = 20): PointsDetailsData? =
        call("GET", "/points/details?studentId=$studentId&page=$page&size=$size", null,
            PointsDetailsData::class.java)

    suspend fun adjustPoints(studentId: Long, changePoints: Int, remark: String) =
        call<Any>("POST", "/points/adjust",
            mapOf("studentId" to studentId, "changePoints" to changePoints, "remark" to remark),
            Any::class.java)

    // ---------- 商品 ----------

    suspend fun goods(): GoodsData? = call("GET", "/goods", null, GoodsData::class.java)

    suspend fun exchangeGoods(id: Long) =
        call<Any>("POST", "/goods/$id/exchange", null, Any::class.java)

    // ---------- 兑换记录 ----------

    suspend fun exchanges(studentId: Long): ExchangesData? =
        call("GET", "/exchanges?studentId=$studentId", null, ExchangesData::class.java)

    suspend fun deliverExchange(id: Long, note: String? = null) =
        call<Any>("POST", "/exchanges/$id/deliver", mapOf("note" to note), Any::class.java)

    suspend fun cancelExchange(id: Long, reason: String? = null) =
        call<Any>("POST", "/exchanges/$id/cancel", mapOf("reason" to reason), Any::class.java)

    // ---------- 目标 ----------

    suspend fun goals(studentId: Long): GoalsData? =
        call("GET", "/goals?studentId=$studentId", null, GoalsData::class.java)

    suspend fun fulfillGoal(id: Long) =
        postVoid("/goals/$id/fulfill")

    suspend fun cancelGoal(id: Long) =
        call<Any>("POST", "/goals/$id/cancel", null, Any::class.java)

    // ---------- 概览 ----------

    suspend fun overview(studentId: Long): Overview? =
        call("GET", "/stat/overview?studentId=$studentId", null, Overview::class.java)
}
