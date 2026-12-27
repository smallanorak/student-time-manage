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
import com.studenttimemanage.android.data.ExchangeRecord
import com.studenttimemanage.android.data.Goods
import com.studenttimemanage.android.data.Goal
import com.studenttimemanage.android.data.Member
import com.studenttimemanage.android.data.MemberStatus
import com.studenttimemanage.android.data.PointsDetail
import com.studenttimemanage.android.data.Roles
import com.studenttimemanage.android.data.Session
import com.studenttimemanage.android.data.TaskInstance
import com.studenttimemanage.android.data.TaskStatus
import com.studenttimemanage.android.data.TaskTemplate
import kotlinx.coroutines.launch

/**
 * 主页面：按角色加载概览、今日任务、积分、商品、目标、兑换记录与成员管理。
 * 孩子端 studentId 为本人 userId；家长端从成员列表 role=2 的正常成员中选择孩子。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var root: LinearLayout
    private var children: List<Member> = emptyList()
    private var members: List<Member> = emptyList()
    private var goodsList: List<Goods> = emptyList()
    private var currentStudentId: Long = 0L

    private companion object {
        const val CODE_UNAUTHORIZED = 1001
    }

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

        if (Session.isChild()) {
            currentStudentId = Session.userId()
        } else {
            val all = safeCall { Api.familyMembers() }?.members.orEmpty()
            members = all
            children = all.filter { it.role == Roles.CHILD && it.status == MemberStatus.ACTIVE }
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
                appendMembers()
                appendFooter()
                return
            }
        }

        appendLoading("正在加载…")

        val overview = safeCall { Api.overview(currentStudentId) }
        val today = safeCall { Api.todayTasks(currentStudentId) }?.tasks.orEmpty()
        val account = safeCall { Api.pointsAccount(currentStudentId) }
        val details = safeCall { Api.pointsDetails(currentStudentId) }?.list.orEmpty()
        val goods = safeCall { Api.goods() }?.goods.orEmpty()
        goodsList = goods
        val goals = safeCall { Api.goals(currentStudentId) }?.goals.orEmpty()
        val exchanges = safeCall { Api.exchanges(currentStudentId) }?.records.orEmpty()
        val templates = if (Session.isParent())
            safeCall { Api.templates(currentStudentId) }?.templates.orEmpty() else emptyList()

        root.removeAllViews()
        appendHeader()
        if (Session.isParent() && children.isNotEmpty()) appendChildSwitcher()

        appendOverview(overview?.dueCount ?: 0, overview?.doneCount ?: 0,
            overview?.reviewingCount ?: 0, overview?.overtimeCount ?: 0,
            overview?.streak ?: 0, overview?.totalPoints ?: (account?.total ?: 0))

        appendTasks(today)
        appendPoints(account?.total ?: 0, account?.today ?: 0,
            account?.week ?: 0, account?.month ?: 0, details)
        if (Session.isParent()) appendTemplates(templates)
        appendGoods(goods)
        appendGoals(goals)
        appendExchanges(exchanges, goods)
        if (Session.isParent()) appendMembers()
        appendFooter()
    }

    private inline fun <T> safeCall(block: () -> T?): T? = try {
        block()
    } catch (e: ApiException) {
        if (e.code == CODE_UNAUTHORIZED) {
            Session.clear()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        } else {
            Toast.makeText(this, e.message ?: "请求失败", Toast.LENGTH_SHORT).show()
        }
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
                    val row = LinearLayout(this)
                    row.orientation = LinearLayout.HORIZONTAL
                    val checkIn = Button(this)
                    checkIn.text = "打卡"
                    checkIn.isAllCaps = false
                    checkIn.setOnClickListener { checkIn(task) }
                    val leave = Button(this)
                    leave.text = "请假"
                    leave.isAllCaps = false
                    leave.setOnClickListener { leaveTask(task) }
                    val skip = Button(this)
                    skip.text = "跳过"
                    skip.isAllCaps = false
                    skip.setOnClickListener { skipTask(task) }
                    row.addView(checkIn)
                    row.addView(leave)
                    row.addView(skip)
                    item.addView(row)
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

    private fun appendPoints(total: Int, today: Int, week: Int, month: Int, details: List<PointsDetail>) {
        val card = card()
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        val title = sectionTitle("我的积分")
        header.addView(title)
        if (Session.isParent()) {
            val adjust = Button(this)
            adjust.text = "加减分"
            adjust.isAllCaps = false
            adjust.setOnClickListener { promptAdjust() }
            header.addView(adjust)
        }
        card.addView(header)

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

    private fun appendTemplates(templates: List<TaskTemplate>) {
        val card = card()
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.addView(sectionTitle("任务模板"))
        val add = Button(this)
        add.text = "新增"
        add.isAllCaps = false
        add.setOnClickListener { promptTemplate(null) }
        header.addView(add)
        card.addView(header)

        if (templates.isEmpty()) {
            card.addView(emptyText("暂无模板"))
        }
        templates.forEach { t ->
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.setPadding(0, dp(10), 0, dp(10))
            val title = TextView(this)
            title.text = t.name
            title.textSize = 16f
            title.setTextColor(resources.getColor(R.color.text_primary, null))
            val meta = TextView(this)
            meta.text = "积分 ${t.pointsValue}　${if (t.status == 1) "已停用" else "启用中"}"
            meta.textSize = 12f
            meta.setTextColor(resources.getColor(R.color.text_secondary, null))
            item.addView(title)
            item.addView(meta)
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            val edit = Button(this)
            edit.text = "编辑"
            edit.isAllCaps = false
            edit.setOnClickListener { promptTemplate(t) }
            val toggle = Button(this)
            toggle.text = if (t.status == 1) "启用" else "停用"
            toggle.isAllCaps = false
            toggle.setOnClickListener { toggleTemplate(t) }
            val gen = Button(this)
            gen.text = "生成任务"
            gen.isAllCaps = false
            gen.setOnClickListener { generateInstances(t.id) }
            row.addView(edit)
            row.addView(toggle)
            row.addView(gen)
            item.addView(row)
            card.addView(item)
        }
        root.addView(card)
    }

    private fun appendGoods(goods: List<Goods>) {
        val card = card()
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.addView(sectionTitle("奖励商品"))
        if (Session.isParent()) {
            val add = Button(this)
            add.text = "新增"
            add.isAllCaps = false
            add.setOnClickListener { promptGoods(null) }
            header.addView(add)
        }
        card.addView(header)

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

            val actions = LinearLayout(this)
            actions.orientation = LinearLayout.HORIZONTAL
            if (Session.isChild()) {
                val btn = Button(this)
                btn.text = "兑换"
                btn.isAllCaps = false
                val soldOut = g.stockType == 1 && g.stockRemaining <= 0
                btn.isEnabled = g.status == 0 && !soldOut
                btn.setOnClickListener { exchange(g.id) }
                actions.addView(btn)
            } else {
                val edit = Button(this)
                edit.text = "编辑"
                edit.isAllCaps = false
                edit.setOnClickListener { promptGoods(g) }
                val toggle = Button(this)
                toggle.text = if (g.status == 1) "上架" else "下架"
                toggle.isAllCaps = false
                toggle.setOnClickListener { toggleGoods(g) }
                actions.addView(edit)
                actions.addView(toggle)
            }
            item.addView(actions)
            card.addView(item)
        }
        root.addView(card)
    }

    private fun appendGoals(goals: List<Goal>) {
        val card = card()
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.addView(sectionTitle("奖励目标"))
        if (Session.isParent()) {
            val add = Button(this)
            add.text = "新增"
            add.isAllCaps = false
            add.setOnClickListener { promptGoal(null) }
            header.addView(add)
        }
        card.addView(header)

        if (goals.isEmpty()) {
            card.addView(emptyText("暂无目标"))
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

            if (Session.isParent() && (goal.status == 0 || goal.status == 1)) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                if (goal.status == 1) {
                    val fulfill = Button(this)
                    fulfill.text = "兑现"
                    fulfill.isAllCaps = false
                    fulfill.setOnClickListener { fulfillGoal(goal.id) }
                    row.addView(fulfill)
                }
                val edit = Button(this)
                edit.text = "编辑"
                edit.isAllCaps = false
                edit.setOnClickListener { promptGoal(goal) }
                val cancel = Button(this)
                cancel.text = "取消"
                cancel.isAllCaps = false
                cancel.setOnClickListener { cancelGoal(goal.id) }
                row.addView(edit)
                row.addView(cancel)
                item.addView(row)
            }
            card.addView(item)
        }
        root.addView(card)
    }

    private fun appendExchanges(exchanges: List<ExchangeRecord>, goods: List<Goods>) {
        val card = card()
        card.addView(sectionTitle("兑换记录"))
        if (exchanges.isEmpty()) {
            card.addView(emptyText("暂无兑换记录"))
            root.addView(card)
            return
        }
        exchanges.forEach { e ->
            val name = goods.find { it.id == e.goodsId }?.name ?: "商品#${e.goodsId}"
            val item = LinearLayout(this)
            item.orientation = LinearLayout.HORIZONTAL
            item.gravity = Gravity.CENTER_VERTICAL
            item.setPadding(0, dp(10), 0, dp(10))
            val info = LinearLayout(this)
            info.orientation = LinearLayout.VERTICAL
            val title = TextView(this)
            title.text = name
            title.textSize = 16f
            title.setTextColor(resources.getColor(R.color.text_primary, null))
            val meta = TextView(this)
            meta.text = "${e.costPoints} 积分　${exchangeStatusText(e.status)}"
            meta.textSize = 12f
            meta.setTextColor(resources.getColor(R.color.text_secondary, null))
            info.addView(title)
            info.addView(meta)
            item.addView(info)

            if (Session.isParent() && e.status == 0) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                val deliver = Button(this)
                deliver.text = "发放"
                deliver.isAllCaps = false
                deliver.setOnClickListener { deliverExchange(e.id) }
                val cancel = Button(this)
                cancel.text = "取消"
                cancel.isAllCaps = false
                cancel.setOnClickListener { cancelExchange(e.id) }
                row.addView(deliver)
                row.addView(cancel)
                item.addView(row)
            }
            card.addView(item)
        }
        root.addView(card)
    }

    private fun appendMembers() {
        val card = card()
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.addView(sectionTitle("家庭成员"))
        val join = Button(this)
        join.text = "凭码加入"
        join.isAllCaps = false
        join.setOnClickListener { promptJoin() }
        val code = Button(this)
        code.text = "加入码"
        code.isAllCaps = false
        code.setOnClickListener { showJoinCode() }
        header.addView(join)
        header.addView(code)
        card.addView(header)

        if (members.isEmpty()) {
            card.addView(emptyText("暂无成员"))
        }
        members.forEach { m ->
            val item = LinearLayout(this)
            item.orientation = LinearLayout.HORIZONTAL
            item.gravity = Gravity.CENTER_VERTICAL
            item.setPadding(0, dp(10), 0, dp(10))
            val info = LinearLayout(this)
            info.orientation = LinearLayout.VERTICAL
            val name = TextView(this)
            name.text = m.alias.ifBlank { "用户#${m.userId}" }
            name.textSize = 16f
            name.setTextColor(resources.getColor(R.color.text_primary, null))
            val meta = TextView(this)
            meta.text = "${roleText(m.role)}　${memberStatusText(m.status)}"
            meta.textSize = 12f
            meta.setTextColor(resources.getColor(R.color.text_secondary, null))
            info.addView(name)
            info.addView(meta)
            item.addView(info)

            if (Session.isPrimaryParent() && m.role != Roles.PRIMARY_PARENT) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                if (m.status == MemberStatus.PENDING) {
                    val confirm = Button(this)
                    confirm.text = "确认"
                    confirm.isAllCaps = false
                    confirm.setOnClickListener { confirmMember(m.userId) }
                    row.addView(confirm)
                }
                val remove = Button(this)
                remove.text = "移除"
                remove.isAllCaps = false
                remove.setOnClickListener { removeMember(m.userId) }
                row.addView(remove)
                item.addView(row)
            }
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
        val card = card()
        card.addView(emptyText("尚未加入家庭：可创建家庭成为主家长，或凭主家长分享的加入码加入。"))
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val create = Button(this)
        create.text = "创建家庭"
        create.isAllCaps = false
        create.setOnClickListener { promptCreateFamily() }
        val join = Button(this)
        join.text = "凭码加入"
        join.isAllCaps = false
        join.setOnClickListener { promptJoin() }
        row.addView(create)
        row.addView(join)
        card.addView(row)
        root.addView(card)
        appendFooter()
    }

    private suspend fun reloadMembership() {
        val all = safeCall { Api.familyMembers() }?.members.orEmpty()
        members = all
        val me = all.find { it.userId == Session.userId() }
        if (me != null) Session.saveMembership(me)
    }

    private fun appendLoading(text: String) {
        root.addView(emptyText(text))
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

    private fun leaveTask(task: TaskInstance) {
        promptReason("请假原因（可选）") { reason ->
            lifecycleScope.launch {
                safeCall { Api.leaveTask(task.id, reason) }
                Toast.makeText(this@MainActivity, "已提交请假", Toast.LENGTH_SHORT).show()
                load()
            }
        }
    }

    private fun skipTask(task: TaskInstance) {
        AlertDialog.Builder(this)
            .setTitle("跳过任务")
            .setMessage("确认跳过本次任务？")
            .setPositiveButton("确认") { _, _ ->
                lifecycleScope.launch {
                    safeCall { Api.skipTask(task.id) }
                    Toast.makeText(this@MainActivity, "已跳过", Toast.LENGTH_SHORT).show()
                    load()
                }
            }
            .setNegativeButton("取消", null)
            .show()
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

    private fun toggleGoods(g: Goods) {
        lifecycleScope.launch {
            safeCall {
                if (g.status == 1) Api.onShelfGoods(g.id) else Api.offShelfGoods(g.id)
            }
            load()
        }
    }

    private fun fulfillGoal(id: Long) {
        lifecycleScope.launch {
            safeCall { Api.fulfillGoal(id) }
            Toast.makeText(this@MainActivity, "已兑现", Toast.LENGTH_SHORT).show()
            load()
        }
    }

    private fun cancelGoal(id: Long) {
        AlertDialog.Builder(this)
            .setTitle("取消目标")
            .setMessage("确认取消该目标？")
            .setPositiveButton("确认") { _, _ ->
                lifecycleScope.launch {
                    safeCall { Api.cancelGoal(id) }
                    load()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun deliverExchange(id: Long) {
        lifecycleScope.launch {
            safeCall { Api.deliverExchange(id) }
            Toast.makeText(this@MainActivity, "已发放", Toast.LENGTH_SHORT).show()
            load()
        }
    }

    private fun cancelExchange(id: Long) {
        promptReason("取消原因（可选）") { reason ->
            lifecycleScope.launch {
                safeCall { Api.cancelExchange(id, reason) }
                load()
            }
        }
    }

    private fun confirmMember(userId: Long) {
        lifecycleScope.launch {
            safeCall { Api.confirmMember(userId) }
            Toast.makeText(this@MainActivity, "已确认", Toast.LENGTH_SHORT).show()
            load()
        }
    }

    private fun removeMember(userId: Long) {
        AlertDialog.Builder(this)
            .setTitle("移除成员")
            .setMessage("确认将该成员移出家庭？")
            .setPositiveButton("确认") { _, _ ->
                lifecycleScope.launch {
                    safeCall { Api.removeMember(userId) }
                    load()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showJoinCode() {
        lifecycleScope.launch {
            val data = safeCall { Api.joinCode() }
            Toast.makeText(this@MainActivity, "加入码：${data?.joinCode ?: "获取失败"}", Toast.LENGTH_LONG).show()
        }
    }

    private fun promptCreateFamily() {
        val input = EditText(this)
        input.hint = "家庭名称（可选，默认“我的家庭”）"
        AlertDialog.Builder(this)
            .setTitle("创建家庭")
            .setView(input)
            .setPositiveButton("创建") { _, _ ->
                lifecycleScope.launch {
                    safeCall { Api.createFamily(input.text.toString().trim()) }
                    reloadMembership()
                    if (Session.role() == -1) renderNoFamily() else load()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun promptJoin() {
        val input = EditText(this)
        input.hint = "请输入家庭加入码"
        val roleHolder = intArrayOf(Roles.GUARDIAN_PARENT)
        val roleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val parentBtn = Button(this@MainActivity).apply {
                text = "我是家长"; isAllCaps = false
                setOnClickListener { roleHolder[0] = Roles.GUARDIAN_PARENT }
            }
            val childBtn = Button(this@MainActivity).apply {
                text = "我是孩子"; isAllCaps = false
                setOnClickListener { roleHolder[0] = Roles.CHILD }
            }
            addView(parentBtn); addView(childBtn)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
            addView(input); addView(roleRow)
        }
        AlertDialog.Builder(this)
            .setTitle("凭码加入")
            .setView(box)
            .setPositiveButton("加入") { _, _ ->
                val code = input.text.toString().trim()
                if (code.isBlank()) return@setPositiveButton
                lifecycleScope.launch {
                    safeCall { Api.joinFamily(code, roleHolder[0]) }
                    reloadMembership()
                    if (Session.role() == -1) renderNoFamily() else load()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun promptAdjust() {
        val points = EditText(this).apply { hint = "正数加分，负数扣分"; inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED }
        val remark = EditText(this).apply { hint = "备注（可选）" }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
            addView(points)
            addView(remark)
        }
        AlertDialog.Builder(this)
            .setTitle("家长加减分")
            .setView(box)
            .setPositiveButton("确认") { _, _ ->
                val change = points.text.toString().trim().toIntOrNull()
                if (change == null) {
                    Toast.makeText(this, "请输入有效分数", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    safeCall { Api.adjustPoints(currentStudentId, change, remark.text.toString().trim().ifBlank { "家长调整" }) }
                    load()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun promptTemplate(existing: TaskTemplate?) {
        val name = EditText(this).apply { hint = "模板名称"; setText(existing?.name ?: "") }
        val desc = EditText(this).apply { hint = "任务描述"; setText(existing?.taskDesc ?: "") }
        val cycleType = EditText(this).apply { hint = "周期类型 0单次 1每周 2固定日期"; setText((existing?.cycleType ?: 0).toString()) }
        val cycleValue = EditText(this).apply {
            hint = "周期值：日期或星期1-7逗号串"
            setText(existing?.cycleValue ?: java.time.LocalDate.now().toString())
        }
        val startTime = EditText(this).apply { hint = "开始时段 HH:mm"; setText(existing?.startTime?.take(5) ?: "09:00") }
        val endTime = EditText(this).apply { hint = "结束时段 HH:mm"; setText(existing?.endTime?.take(5) ?: "10:00") }
        val pointsRule = EditText(this).apply { hint = "积分规则 0全额 1打折 2超时不计"; setText((existing?.pointsRule ?: 0).toString()) }
        val points = EditText(this).apply { hint = "按时积分"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText(existing?.pointsValue?.toString() ?: "") }
        val overtime = EditText(this).apply { hint = "超时打折积分"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText((existing?.overtimePoints ?: 0).toString()) }
        val reminder = EditText(this).apply { hint = "提醒间隔 5/10/15 分钟"; setText((existing?.reminderInterval ?: 5).toString()) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
            addView(name); addView(desc); addView(cycleType); addView(cycleValue)
            addView(startTime); addView(endTime); addView(pointsRule); addView(points)
            addView(overtime); addView(reminder)
        }
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "新增模板" else "编辑模板")
            .setView(box)
            .setPositiveButton("保存") { _, _ ->
                val toSec = { v: String -> if (v.length == 5) "$v:00" else v }
                val body = mapOf(
                    "studentId" to currentStudentId,
                    "name" to name.text.toString().trim(),
                    "taskDesc" to desc.text.toString().trim(),
                    "cycleType" to (cycleType.text.toString().trim().toIntOrNull() ?: 0),
                    "cycleValue" to cycleValue.text.toString().trim(),
                    "startTime" to toSec(startTime.text.toString().trim()),
                    "endTime" to toSec(endTime.text.toString().trim()),
                    "pointsRule" to (pointsRule.text.toString().trim().toIntOrNull() ?: 0),
                    "pointsValue" to (points.text.toString().trim().toIntOrNull() ?: 0),
                    "overtimePoints" to (overtime.text.toString().trim().toIntOrNull() ?: 0),
                    "reminderInterval" to (reminder.text.toString().trim().toIntOrNull() ?: 5)
                )
                lifecycleScope.launch {
                    safeCall {
                        if (existing == null) Api.createTemplate(body) else Api.updateTemplate(existing.id, body)
                    }
                    load()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun toggleTemplate(t: TaskTemplate) {
        lifecycleScope.launch {
            safeCall {
                if (t.status == 1) Api.enableTemplate(t.id) else Api.disableTemplate(t.id)
            }
            load()
        }
    }

    private fun generateInstances(id: Long) {
        lifecycleScope.launch {
            safeCall { Api.generateInstances(id, 7) }
            Toast.makeText(this@MainActivity, "已生成近期任务", Toast.LENGTH_SHORT).show()
        }
    }

    private fun promptGoods(existing: Goods?) {
        val name = EditText(this).apply { hint = "商品名称"; setText(existing?.name ?: "") }
        val desc = EditText(this).apply { hint = "商品描述"; setText(existing?.goodsDesc ?: "") }
        val cost = EditText(this).apply { hint = "兑换积分"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText(existing?.costPoints?.toString() ?: "") }
        val stockType = EditText(this).apply { hint = "库存类型 0不限量 1限量"; setText((existing?.stockType ?: 0).toString()) }
        val stockTotal = EditText(this).apply { hint = "限量库存总量"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText(existing?.stockTotal?.toString() ?: "") }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
            addView(name); addView(desc); addView(cost); addView(stockType); addView(stockTotal)
        }
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "新增商品" else "编辑商品")
            .setView(box)
            .setPositiveButton("保存") { _, _ ->
                val type = stockType.text.toString().trim().toIntOrNull() ?: 0
                val body = mapOf(
                    "name" to name.text.toString().trim(),
                    "goodsDesc" to desc.text.toString().trim(),
                    "iconUrl" to "",
                    "costPoints" to (cost.text.toString().trim().toIntOrNull() ?: 0),
                    "stockType" to type,
                    "stockTotal" to if (type == 1) (stockTotal.text.toString().trim().toIntOrNull() ?: 0) else null
                )
                lifecycleScope.launch {
                    safeCall {
                        if (existing == null) Api.createGoods(body) else Api.updateGoods(existing.id, body)
                    }
                    load()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun promptGoal(existing: Goal?) {
        val name = EditText(this).apply { hint = "目标名称"; setText(existing?.goalName ?: "") }
        val target = EditText(this).apply { hint = "目标值"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText(existing?.targetValue?.toString() ?: "") }
        val goalType = EditText(this).apply { hint = "目标类型 0连续打卡 1完成率 2无超时"; setText((existing?.goalType ?: 0).toString()) }
        val rewardType = EditText(this).apply { hint = "奖励形式 0积分 1商品"; setText((existing?.rewardType ?: 0).toString()) }
        val rewardPoints = EditText(this).apply { hint = "奖励积分"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText(existing?.rewardPoints?.toString() ?: "") }
        val goodsId = EditText(this).apply { hint = "奖励商品 ID（商品奖励时填）"; existing?.rewardGoodsId?.let { setText(it.toString()) } }
        val hint = EditText(this).apply {
            isFocusable = false
            setText("可选商品：" + (if (goodsList.isEmpty()) "无" else goodsList.joinToString { "${it.id} ${it.name}" }))
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
            addView(name); addView(target); addView(goalType); addView(rewardType)
            addView(rewardPoints); addView(goodsId); addView(hint)
        }
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "新增目标" else "编辑目标")
            .setView(box)
            .setPositiveButton("保存") { _, _ ->
                val rType = rewardType.text.toString().trim().toIntOrNull() ?: 0
                val body = mapOf(
                    "studentId" to currentStudentId,
                    "goalName" to name.text.toString().trim(),
                    "goalType" to (goalType.text.toString().trim().toIntOrNull() ?: 0),
                    "targetValue" to (target.text.toString().trim().toIntOrNull() ?: 0),
                    "windowType" to 0,
                    "rewardType" to rType,
                    "rewardPoints" to if (rType == 0) (rewardPoints.text.toString().trim().toIntOrNull() ?: 0) else null,
                    "rewardGoodsId" to if (rType == 1) (goodsId.text.toString().trim().toLongOrNull() ?: 0L) else null
                )
                lifecycleScope.launch {
                    safeCall {
                        if (existing == null) Api.createGoal(body) else Api.updateGoal(existing.id, body)
                    }
                    load()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun promptReason(hint: String, cb: (String?) -> Unit) {
        val input = EditText(this)
        input.hint = hint
        AlertDialog.Builder(this)
            .setTitle(hint)
            .setView(input)
            .setPositiveButton("确认") { _, _ ->
                cb(input.text.toString().trim().ifBlank { null })
            }
            .setNegativeButton("取消", null)
            .show()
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

    private fun exchangeStatusText(status: Int): String = when (status) {
        com.studenttimemanage.android.data.ExchangeStatus.PENDING -> "待发放"
        com.studenttimemanage.android.data.ExchangeStatus.DELIVERED -> "已发放"
        com.studenttimemanage.android.data.ExchangeStatus.CANCELLED -> "已取消"
        else -> "未知"
    }

    private fun roleText(role: Int): String = when (role) {
        Roles.PRIMARY_PARENT -> "主家长"
        Roles.GUARDIAN_PARENT -> "共管家长"
        Roles.CHILD -> "孩子"
        else -> "未知"
    }

    private fun memberStatusText(status: Int): String = when (status) {
        MemberStatus.PENDING -> "待确认"
        MemberStatus.ACTIVE -> "正常"
        MemberStatus.REMOVED -> "已移除"
        else -> "未知"
    }
}
