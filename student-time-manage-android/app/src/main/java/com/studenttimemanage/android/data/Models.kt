package com.studenttimemanage.android.data

/** 统一响应外壳 {code, message, data, traceId}；code=0 为成功 */
data class Envelope<T>(
    val code: Int = -1,
    val message: String? = null,
    val data: T? = null,
    val traceId: String? = null
)

/** 登录返回：token + 基础用户信息 + 当前生效家庭归属（未入家庭 member 为空） */
data class AuthData(
    val token: String = "",
    val user: AuthUser? = null,
    val member: Member? = null
)

data class AuthUser(
    val id: Long = 0,
    val nickname: String = "",
    val avatarUrl: String = ""
)

/** 家庭成员：role 0 主家长 / 1 共管家长 / 2 孩子；status 0 待确认 / 1 正常 / 2 已移除 */
data class Member(
    val id: Long = 0,
    val familyId: Long = 0,
    val userId: Long = 0,
    val role: Int = 0,
    val alias: String = "",
    val status: Int = 1
)

/** 任务模板 */
data class TaskTemplate(
    val id: Long = 0,
    val studentId: Long = 0,
    val name: String = "",
    val taskDesc: String = "",
    val cycleType: Int = 0,
    val cycleValue: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val pointsRule: Int = 0,
    val pointsValue: Int = 0,
    val overtimePoints: Int = 0,
    val reminderInterval: Int = 0,
    val status: Int = 0
)

/** 任务实例：status 0 待开始 / 1 待审核 / 2 已完成 / 3 已驳回 / 4 未完成 / 5 请假 / 6 跳过 / 7 已取消 */
data class TaskInstance(
    val id: Long = 0,
    val studentId: Long = 0,
    val taskName: String = "",
    val taskDesc: String = "",
    val taskDate: String = "",
    val startAt: String = "",
    val endAt: String = "",
    val status: Int = 0,
    val pointsRule: Int = 0,
    val pointsValue: Int = 0,
    val isOvertime: Boolean = false,
    val actualPoints: Int = 0,
    val checkInTime: String? = null,
    val reviewNote: String = ""
)

/** 积分账户：total 余额 / today 今日 / week 本周 / month 本月 */
data class PointsAccount(
    val total: Int = 0,
    val today: Int = 0,
    val week: Int = 0,
    val month: Int = 0
)

/** 积分流水：changeType 0 任务完成 / 1 超时完成 / 2 目标奖励 / 3 商品兑换 / 4 家长调整 */
data class PointsDetail(
    val id: Long = 0,
    val changeType: Int = 0,
    val changePoints: Int = 0,
    val afterPoints: Int = 0,
    val refType: String = "",
    val refId: Long = 0,
    val remark: String = "",
    val createdAt: String = ""
)

/** 奖励商品 */
data class Goods(
    val id: Long = 0,
    val name: String = "",
    val goodsDesc: String = "",
    val iconUrl: String = "",
    val costPoints: Int = 0,
    val stockType: Int = 0,
    val stockTotal: Int = 0,
    val stockRemaining: Int = 0,
    val status: Int = 0
)

/** 兑换记录：status 0 待发放 / 1 已发放 / 2 已取消 */
data class ExchangeRecord(
    val id: Long = 0,
    val studentId: Long = 0,
    val goodsId: Long = 0,
    val costPoints: Int = 0,
    val status: Int = 0,
    val deliverNote: String = "",
    val deliverTime: String? = null,
    val createdAt: String = ""
)

/** 奖励目标：status 0 未达成 / 1 已达成待兑现 / 2 已兑现 / 3 已取消 */
data class Goal(
    val id: Long = 0,
    val studentId: Long = 0,
    val goalName: String = "",
    val goalType: Int = 0,
    val targetValue: Int = 0,
    val windowType: Int = 0,
    val rewardType: Int = 0,
    val rewardPoints: Int = 0,
    val rewardGoodsId: Long? = null,
    val status: Int = 0,
    val progress: Int = 0,
    val achieveTime: String? = null,
    val fulfillTime: String? = null
)

/** 概览统计 */
data class Overview(
    val dueCount: Int = 0,
    val doneCount: Int = 0,
    val reviewingCount: Int = 0,
    val overtimeCount: Int = 0,
    val totalPoints: Int = 0,
    val streak: Int = 0
)

// ---------- 列表响应包装：后端 data 为带键的对象，而非顶层数组 ----------

data class FamilyMembersData(val members: List<Member> = emptyList())
data class TaskTemplatesData(val templates: List<TaskTemplate> = emptyList())
data class TaskTodayData(val tasks: List<TaskInstance> = emptyList())
data class GoodsData(val goods: List<Goods> = emptyList())
data class ExchangesData(val records: List<ExchangeRecord> = emptyList())
data class GoalsData(val goals: List<Goal> = emptyList())
data class PointsDetailsData(
    val list: List<PointsDetail> = emptyList(),
    val total: Long = 0,
    val page: Long = 1,
    val size: Long = 20
)

// ---------- 枚举常量（与后端常量类保持一致） ----------

object Roles {
    const val PRIMARY_PARENT = 0
    const val GUARDIAN_PARENT = 1
    const val CHILD = 2
}

object MemberStatus {
    const val PENDING = 0
    const val ACTIVE = 1
    const val REMOVED = 2
}

object TaskStatus {
    const val NOT_STARTED = 0
    const val REVIEWING = 1
    const val DONE = 2
    const val REJECTED = 3
    const val OVERDUE = 4
    const val LEAVE = 5
    const val SKIPPED = 6
    const val CANCELLED = 7
}

object GoalStatus {
    const val NOT_ACHIEVED = 0
    const val ACHIEVED = 1
    const val FULFILLED = 2
    const val CANCELLED = 3
}

object ExchangeStatus {
    const val PENDING = 0
    const val DELIVERED = 1
    const val CANCELLED = 2
}

object PointsChangeType {
    const val TASK_COMPLETE = 0
    const val TASK_OVERTIME = 1
    const val GOAL_REWARD = 2
    const val GOODS_EXCHANGE = 3
    const val PARENT_ADJUST = 4
}
