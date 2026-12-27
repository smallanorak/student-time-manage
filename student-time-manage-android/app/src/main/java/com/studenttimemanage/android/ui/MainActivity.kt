package com.studenttimemanage.android.ui

import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.studenttimemanage.android.R
import com.studenttimemanage.android.data.Api
import com.studenttimemanage.android.data.ApiException
import com.studenttimemanage.android.data.Member
import com.studenttimemanage.android.data.MemberStatus
import com.studenttimemanage.android.data.Roles
import com.studenttimemanage.android.data.Session
import com.studenttimemanage.android.data.TaskInstance
import com.studenttimemanage.android.data.TaskStatus
import kotlinx.coroutines.launch

/**
 * 主页面：按角色加载概览、今日任务、积分、商品与目标主链路。
 * 孩子端 studentId 为本人 userId；家长端从成员列表 role=2 的正常成员中选择孩子。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var root: LinearLayout
    private var children: List<Member> = emptyList()
    private var currentStudentId: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Session.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_main)
        root = findViewById(R.id.contentRoot)

        if (Session.role() == -1) {
            renderNoFamily()
            return
        }
        lifecycleScope.launch { load() }
    }

    // ---------- 数据加载 ----------

    private suspend fun load() {
        root.removeAllViews()
        appendHeader()

        // 解析当前孩子
        if (Session.isChild()) {
            currentStudentId = Session.userId()
        } else {
            val members = Api.familyMembers()?.members.orEmpty()
            children = members.filter { it.role == Roles.CHILD && it.status == MemberStatus.ACTIVE }
            val selected = Session.selectedStudentId()
            currentStudentId = when {
                children.isEmpty() -> 0L
                children.any { it.userId == selected } -> selected
                else -> children.first().userId
            }
            if (currentStudentId != 0L) Session.setSelectedStudent(currentStudentId)
            if (children.isNotEmpty()) appendChildSwitcher()
            if (currentStudentId == 0L) {
                appendEmpty("家庭内暂无孩子，请由主家长通过加入码邀请孩子加入。")
                appendFooter()
                return
            }
        }

        appendLoading("正在加载…")

        // 概览 / 任务 / 积分 / 商品 / 目标 并行失败逐项兜底
        val overview = safeCall { Api.overview(currentStudentId) }
        val today = safeCall { Api.todayTasks(currentStudentId) }?.tasks.orEmpty()
        val account = safeCall { Api.pointsAccount(currentStudentId) }
        val details = safeCall { Api.pointsDetails(currentStudentId) }?.list.orEmpty()
        val goods = safeCall { Api.goods() }?.goods.orEmpty()
        val goals = safeCall { Api.goals(currentStudentId) }?.goals.orEmpty()

        root.removeAllViews()
        appendHeader()
        if (Session.isParent() && children.isNotEmpty()) appendChildSwitcher()

        appendOverview(overview?.dueCount ?: 0, overview?.doneCount ?: 0,
            overview?.reviewingCount ?: 0, overview?.overtimeCount ?: 0,
            overview?.streak ?: 0, overview?.totalPoints ?: (account?.total ?: 0))

        appendTasks(today)
        appendPoints(account?.total ?: 0, account?.today ?: 0,
            account?.week ?: 0, account?.month ?: 0, details)
        appendGoods(goods)
        appendGoals(goals)
        appendFooter()
    }

    private inline fun <T> safeCall(block: () -> T?): T? = try {
        block()
    } catch (e: ApiException) {
        Toast.makeText(this, e.message ?: "请求失败", Toast.LENGTH_SHORT).show()
        null
    } catch (e: Exception) {
        Toast.makeText(this, "网络异常：${e.message}", Toast.LENGTH_SHORT).show()
        null
    }

    // ---------- 区块渲染 ----------

    private fun appendHeader() {
        val name = Session.nickname().ifBlank { "用户" }
        val roleText = when {
            Session.isPrimaryParent() -> "主家长"
            Session.isParent() -> "共管家长"
            Session.isChild() -> "孩子"
            else -> "未入家庭"
        }
        val header = TextView(this)
        header.text = "你好，$name（$roleText）"
        header.textSize = 20f
        header.setTextColor(resources.getColor(R.color.text_primary, null))
        header.setPadding(0, 0, 0, dp(12))
        root.addView(header)
    }

    private fun appendChildSwitcher() {
        val label = TextView(this)
        label.text = "当前孩子"
        label.textSize = 14f
        label.setTextColor(resources.getColor(R.color.text_secondary, null))
        root.addView(label)

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(0, dp(8), 0, dp(8))
        children.forEach { child ->
            val btn = Button(this)
            val display = child.alias.ifBlank { "孩子 ${child.userId}" }
            btn.text = display
            btn.isAllCaps = false
            val isActive = child.userId == currentStudentId
            btn.setBackgroundColor(resources.getColor(if (isActive) R.color.primary else R.color.surface, null))
            btn.setTextColor(resources.getColor(if (isActive) R.color.white else R.color.text_primary, null))
            btn.setOnClickListener {
                currentStudentId = child.userId
                Session.setSelectedStudent(child.userId)
                lifecycleScope.launch { load() }
            }
            row.addView(btn)
        }
        root.addView(row)
    }

    private fun appendOverview(due: Int, done: Int, reviewing: Int, overtime: Int, streak: Int, total: Int) {
        val card = card()
        card.addView(sectionTitle("今日概览"))
        val stats = listOf(
            "待办" to due, "待审核" to reviewing, "已完成" to done,
            "超时" to overtime, "连续打卡" to streak, "总积分" to total
        )
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        stats.forEach { (k, v) ->
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER
            val value = TextView(this)
            value.text = v.toString()
            value.textSize = 18f
            value.gravity = Gravity.CENTER
            value.setTextColor(resources.getColor(R.color.primary, null))
            val key = TextView(this)
            key.text = k
            key.textSize = 12f
            key.gravity = Gravity.CENTER
            key.setTextColor(resources.getColor(R.color.text_secondary, null))
            col.addView(value)
            col.addView(key)
            row.addView(col)
        }
        card.addView(row)
        root.addView(card)
    }

    private fun appendTasks(tasks: List<TaskInstance>) {
        val card = card()
        card.addView(sectionTitle("今日任务"))
        if (tasks.isEmpty()) {
            card.addView(emptyText("今日暂无任务"))
            root.addView(card)
            return
        }
        tasks.forEach { task ->
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.setPadding(0, dp(10), 0, dp(10))
            val title = TextView(this)
            title.text = task.taskName
            title.textSize = 16f
            title.setTextColor(resources.getColor(R.color.text_primary, null))
            item.addView(title)

            val meta = TextView(this)
            val timeRange = listOf(task.startAt, task.endAt).filter { it.isNotBlank() }.joinToString(" ~ ")
            meta.text = "${statusText(task.status)}　${timeRange}　积分 ${task.pointsValue}"
            meta.textSize = 12f
            meta.setTextColor(resources.getColor(R.color.text_secondary, null))
            item.addView(meta)

            if (task.reviewNote.isNotBlank()) {
                val note = TextView(this)
                note.text = "备注：${task.reviewNote}"
                note.textSize = 12f
                note.setTextColor(resources.getColor(R.color.text_secondary, null))
                item.addView(note)
            }

            when {
                Session.isChild() && (task.status == TaskStatus.NOT_STARTED || task.status == TaskStatus.REJECTED) -> {
                    val btn = Button(this)
                    btn.text = "打卡"
                    btn.isAllCaps = false
                    btn.setOnClickListener { checkIn(task) }
                    item.addView(btn)
                }
                Session.isParent() && task.status == TaskStatus.REVIEWING -> {
                    val row = LinearLayout(this)
                    row.orientation = LinearLayout.HORIZONTAL
                    val pass = Button(this)
                    pass.text = "通过"
                    pass.isAllCaps = false
                    pass.setOnClickListener { reviewTask(task, true, null) }
                    val reject = Button(this)
                    reject.text = "驳回"
                    reject.isAllCaps = false
                    reject.setOnClickListener { promptReject(task) }
                    row.addView(pass)
                    row.addView(reject)
                    item.addView(row)
                }
            }
            card.addView(item)
        }
        root.addView(card)
    }

    private fun appendPoints(total: Int, today: Int, week: Int, month: Int, details: List<com.studenttimemanage.android.data.PointsDetail>) {
        val card = card()
        card.addView(sectionTitle("我的积分"))
        val account = TextView(this)
        account.text = "余额 $total　今日 +$today　本周 +$week　本月 +$month"
        account.setTextColor(resources.getColor(R.color.text_primary, null))
        card.addView(account)

        if (details.isEmpty()) {
            card.addView(emptyText("暂无积分流水"))
        } else {
            details.take(10).forEach { d ->
                val row = TextView(this)
                val sign = if (d.changePoints >= 0) "+" else ""
                row.text = "${d.createdAt}　${pointsTypeText(d.changeType)}　${sign}${d.changePoints}（余额 ${d.afterPoints}）"
                row.textSize = 13f
                row.setTextColor(resources.getColor(R.color.text_secondary, null))
                row.setPadding(0, dp(6), 0, 0)
                card.addView(row)
            }
        }
        root.addView(card)
    }

    private fun appendGoods(goods: List<com.studenttimemanage.android.data.Goods>) {
        val card = card()
        card.addView(sectionTitle("奖励商品"))
        if (goods.isEmpty()) {
            card.addView(emptyText("暂无上架商品"))
            root.addView(card)
            return
        }
        goods.forEach { g ->
            val item = LinearLayout(this)
            item.orientation = LinearLayout.HORIZONTAL
            item.gravity = Gravity.CENTER_VERTICAL
            item.setPadding(0, dp(10), 0, dp(10))
            val info = LinearLayout(this)
            info.orientation = LinearLayout.VERTICAL
            val name = TextView(this)
            name.text = g.name
            name.textSize = 16f
            name.setTextColor(resources.getColor(R.color.text_primary, null))
            val meta = TextView(this)
            val stock = if (g.stockType == 1) "　剩余 ${g.stockRemaining}" else "　不限量"
            meta.text = "兑换需 ${g.costPoints} 积分$stock"
            meta.textSize = 12f
            meta.setTextColor(resources.getColor(R.color.text_secondary, null))
            info.addView(name)
            info.addView(meta)
            item.addView(info)

            val btn = Button(this)
            btn.text = "兑换"
            btn.isAllCaps = false
            val soldOut = g.stockType == 1 && g.stockRemaining <= 0
            btn.isEnabled = g.status == 0 && !soldOut
            btn.setOnClickListener { exchange(g.id) }
            item.addView(btn)
            card.addView(item)
        }
        root.addView(card)
    }

    private fun appendGoals(goals: List<com.studenttimemanage.android.data.Goal>) {
        val card = card()
        card.addView(sectionTitle("奖励目标"))
        if (goals.isEmpty()) {
            card.addView(emptyText("暂无目标"))
            root.addView(card)
            return
        }
        goals.forEach { goal ->
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.setPadding(0, dp(10), 0, dp(10))
            val title = TextView(this)
            title.text = goal.goalName
            title.textSize = 16f
            title.setTextColor(resources.getColor(R.color.text_primary, null))
            val meta = TextView(this)
            val reward = if (goal.rewardType == 0) "积分 ${goal.rewardPoints}" else "商品奖励"
            meta.text = "进度 ${goal.progress}/${goal.targetValue}　${goalStatusText(goal.status)}　$reward"
            meta.textSize = 12f
            meta.setTextColor(resources.getColor(R.color.text_secondary, null))
            item.addView(title)
            item.addView(meta)
            card.addView(item)
        }
        root.addView(card)
    }

    private fun appendFooter() {
        val logout = Button(this)
        logout.text = "退出登录"
        logout.isAllCaps = false
        logout.setPadding(0, dp(16), 0, dp(16))
        logout.setOnClickListener {
            Session.clear()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
        root.addView(logout)
    }

    private fun renderNoFamily() {
        root.removeAllViews()
        appendEmpty("尚未加入家庭。请联系主家长获取加入码后加入。")
        appendFooter()
    }

    private fun appendLoading(text: String) {
        val t = emptyText(text)
        root.addView(t)
    }

    private fun appendEmpty(text: String) {
        root.addView(emptyText(text))
    }

    // ---------- 操作 ----------

    private fun checkIn(task: TaskInstance) {
        lifecycleScope.launch {
            safeCall { Api.checkIn(task.id) }
            Toast.makeText(this@MainActivity, "已提交打卡，等待家长审核", Toast.LENGTH_SHORT).show()
            load()
        }
    }

    private fun reviewTask(task: TaskInstance, pass: Boolean, note: String?) {
        lifecycleScope.launch {
            safeCall { Api.reviewTask(task.id, pass, note) }
            Toast.makeText(this@MainActivity, if (pass) "已通过" else "已驳回", Toast.LENGTH_SHORT).show()
            load()
        }
    }

    private fun promptReject(task: TaskInstance) {
        val input = EditText(this)
        input.hint = "驳回原因（可选）"
        AlertDialog.Builder(this)
            .setTitle("驳回任务")
            .setView(input)
            .setPositiveButton("确认驳回") { _, _ ->
                reviewTask(task, false, input.text.toString().trim().ifBlank { null })
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun exchange(goodsId: Long) {
        lifecycleScope.launch {
            safeCall { Api.exchangeGoods(goodsId) }
            Toast.makeText(this@MainActivity, "兑换成功，等待发放", Toast.LENGTH_SHORT).show()
            load()
        }
    }

    // ---------- 文本与视图辅助 ----------

    private fun card(): LinearLayout {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(16), dp(14), dp(16), dp(14))
        card.setBackgroundResource(R.color.surface)
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(12)
        card.layoutParams = lp
        return card
    }

    private fun sectionTitle(text: String): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = 16f
        t.setTextColor(resources.getColor(R.color.text_primary, null))
        t.setPadding(0, 0, 0, dp(8))
        return t
    }

    private fun emptyText(text: String): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = 14f
        t.setTextColor(resources.getColor(R.color.text_secondary, null))
        return t
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun statusText(status: Int): String = when (status) {
        TaskStatus.NOT_STARTED -> "待开始"
        TaskStatus.REVIEWING -> "待审核"
        TaskStatus.DONE -> "已完成"
        TaskStatus.REJECTED -> "已驳回"
        TaskStatus.OVERDUE -> "未完成"
        TaskStatus.LEAVE -> "请假"
        TaskStatus.SKIPPED -> "已跳过"
        TaskStatus.CANCELLED -> "已取消"
        else -> "未知"
    }

    private fun pointsTypeText(type: Int): String = when (type) {
        com.studenttimemanage.android.data.PointsChangeType.TASK_COMPLETE -> "任务完成"
        com.studenttimemanage.android.data.PointsChangeType.TASK_OVERTIME -> "超时完成"
        com.studenttimemanage.android.data.PointsChangeType.GOAL_REWARD -> "目标奖励"
        com.studenttimemanage.android.data.PointsChangeType.GOODS_EXCHANGE -> "商品兑换"
        com.studenttimemanage.android.data.PointsChangeType.PARENT_ADJUST -> "家长调整"
        else -> "其他"
    }

    private fun goalStatusText(status: Int): String = when (status) {
        com.studenttimemanage.android.data.GoalStatus.NOT_ACHIEVED -> "未达成"
        com.studenttimemanage.android.data.GoalStatus.ACHIEVED -> "待兑现"
        com.studenttimemanage.android.data.GoalStatus.FULFILLED -> "已兑现"
        com.studenttimemanage.android.data.GoalStatus.CANCELLED -> "已取消"
        else -> "未知"
    }
}
