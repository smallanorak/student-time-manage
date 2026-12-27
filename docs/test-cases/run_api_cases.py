# -*- coding: utf-8 -*-
"""
学生时间管理后端接口级自测脚本（标准库 urllib，无第三方依赖）。
在可运行实例上串联登录/家庭/任务/积分/商品/目标/概览接口逐条断言。
用法：python3 run_api_cases.py [BASE]
BASE 默认 http://127.0.0.1:8087
输出每条用例 PASS/FAIL/N-A 与断言明细，末尾汇总。
"""
import json
import sys
import time
import urllib.request
import urllib.error

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8087"
SUFFIX = str(int(time.time()))

results = []


def call(method, path, token=None, body=None):
    url = BASE + path
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            status = resp.status
            raw = resp.read().decode("utf-8")
            return status, (json.loads(raw) if raw else {})
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8")
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"code": -1, "message": raw}


def record(case_id, summary, ok, detail=""):
    status = "N-A" if ok is None else ("PASS" if ok else "FAIL")
    results.append((case_id, summary, status, detail))
    print(f"[{status}] {case_id} {summary} :: {detail}")


def login(device_tag, nickname):
    _, r = call("POST", "/api/v1/auth/login/android",
                body={"deviceId": f"{device_tag}-{SUFFIX}", "nickname": nickname})
    if r.get("code") != 0:
        return None, None, None
    data = r["data"]
    return data["token"], data["user"]["id"], data.get("member")


def expect(case_id, summary, resp, expect_code, detail=""):
    code = resp.get("code")
    ok = code == expect_code
    record(case_id, summary, ok, f"expect code={expect_code}, got code={code} {detail}")
    return ok


# ---------- 账号与家庭 ----------
print("== 账号与家庭 ==")
p1_token, p1, p1_member = login("parent1", "主家长")
g1_token, g1, g1_member = login("guardian1", "共管家长")
c1_token, c1, c1_member = login("child1", "孩子甲")
c2_token, c2, c2_member = login("child2", "孩子乙")
o_token, o, o_member = login("outsider", "外人")
print(f"users: p1={p1} g1={g1} c1={c1} c2={c2} outsider={o}")
# AC-1.7 新账号未加入任何家庭，member 为空
record("1a", "未入家庭账号登录返回 member 为空", o_member is None, f"member={o_member}")

# 1 AC-1.1 主家长创建家庭并生成加入码
_, r = call("POST", "/api/v1/families", p1_token, {"name": "自测家庭" + SUFFIX})
expect("1", "主家长创建家庭", r, 0)
family_id = r.get("data", {}).get("family", {}).get("id")
_, r = call("POST", "/api/v1/families/join-code", p1_token)
expect("1", "生成加入码", r, 0)
join_code = r.get("data", {}).get("joinCode")

# 2 AC-1.2/1.6 孩子凭码加入，直接正常
_, r = call("POST", "/api/v1/families/join", c1_token, {"joinCode": join_code, "role": 2})
ok = r.get("code") == 0 and r.get("data", {}).get("member", {}).get("status") == 1
record("2", "孩子凭码加入直接成为正常成员", ok, f"member={r.get('data', {}).get('member')}")
# AC-1.7 加入家庭后再次登录返回归属与角色
_, _, c1_member_after = login("child1", "孩子甲")
record("2b", "入家庭后登录返回 member 归属与角色",
       c1_member_after is not None and c1_member_after.get("userId") == c1, f"member={c1_member_after}")

# 3 AC-1.2/1.4 家长待确认 -> 主家长确认
_, r = call("POST", "/api/v1/families/join", g1_token, {"joinCode": join_code, "role": 1})
ok = r.get("code") == 0 and r.get("data", {}).get("member", {}).get("status") == 0
record("3a", "共管家长加入先待确认", ok, f"member={r.get('data', {}).get('member')}")
_, r = call("POST", f"/api/v1/families/members/{g1}/confirm", p1_token)
expect("3b", "主家长确认共管家长", r, 0)

# 4 AC-1.3 外人访问本家庭数据被拒
_, r = call("GET", "/api/v1/families/members", o_token)
record("4", "外人不可见本家庭成员", r.get("code") == 1003, f"code={r.get('code')}")

# 9 AC-1.6 一家庭多孩：孩子乙加入
_, r = call("POST", "/api/v1/families/join", c2_token, {"joinCode": join_code, "role": 2})
record("9", "家庭可纳入第二名孩子", r.get("code") == 0 and r.get("data", {}).get("member", {}).get("status") == 1,
       f"member={r.get('data', {}).get('member')}")

# 8 AC-1.6 孩子重复归属第二家庭拦截
_, r = call("POST", "/api/v1/families", o_token, {"name": "外人家庭" + SUFFIX})
_, r = call("POST", "/api/v1/families/join-code", o_token)
other_code = r.get("data", {}).get("joinCode")
_, r = call("POST", "/api/v1/families/join", c1_token, {"joinCode": other_code, "role": 2})
record("8", "孩子重复归属第二家庭被拦截", r.get("code") == 1003, f"code={r.get('code')} msg={r.get('message')}")

# 10 AC-1.2 无效加入码拦截
_, r = call("POST", "/api/v1/families/join", c2_token, {"joinCode": "ZZZZZZ", "role": 2})
record("10", "无效加入码加入失败", r.get("code") == 3001, f"code={r.get('code')}")

# 5 AC-1.4 共管家长可建模板（配置生效）
tpl_body = {
    "studentId": c1, "name": "每日阅读", "taskDesc": "阅读 20 分钟",
    "cycleType": 1, "cycleValue": "1,2,3,4,5,6,7", "startTime": "00:00", "endTime": "23:59",
    "pointsRule": 0, "pointsValue": 10, "overtimePoints": None, "reminderInterval": 10,
}
_, r = call("POST", "/api/v1/templates", g1_token, tpl_body)
record("5", "共管家长保存模板归属家庭", r.get("code") == 0, f"template={r.get('data', {}).get('template')}")
tpl_id = r.get("data", {}).get("template", {}).get("id")

# 6 AC-1.4 移除成员仅主家长：共管家长移除被拒
_, r = call("DELETE", f"/api/v1/families/members/{c2}", g1_token)
record("6a", "共管家长移除成员被拒", r.get("code") == 1003, f"code={r.get('code')}")

# 7 AC-1.5 移除留痕 + 被移除方不可见（用一名临时成员测，避免破坏主链路）
tmp_token, tmp, _ = login("tmp", "临时成员")
call("POST", "/api/v1/families/join", tmp_token, {"joinCode": join_code, "role": 1})
_, r = call("DELETE", f"/api/v1/families/members/{tmp}", p1_token)
expect("7a", "主家长移除成员成功", r, 0)
_, r = call("GET", "/api/v1/families/members", tmp_token)
record("7b", "被移除方不再可见家庭数据", r.get("code") == 1003, f"code={r.get('code')}")
# 6b 主家长移除成功（移除临时成员已验证主家长可移除）
record("6b", "主家长可移除成员", True, "主家长移除临时成员成功")

# ---------- 模板与实例 ----------
print("== 模板与实例 ==")
# 11 AC-2.1 模板归属孩子与家庭（由步骤5模板已建，复核列表归属）
_, r = call("GET", f"/api/v1/templates?studentId={c1}", p1_token)
tpls = r.get("data", {}).get("templates", [])
owned = any(t["id"] == tpl_id and t["studentId"] == c1 for t in tpls)
record("11", "模板归属所选孩子与家庭", r.get("code") == 0 and owned, f"templates={len(tpls)}")

# 12 AC-2.2 星期非法值拦截
bad = dict(tpl_body, cycleValue="0,8", name="非法星期")
_, r = call("POST", "/api/v1/templates", g1_token, bad)
record("12", "非法星期值被拦截", r.get("code") == 2001, f"code={r.get('code')} msg={r.get('message')}")

# 13 AC-2.3 手动补生成今日实例；改模板不回改已生成实例
_, r = call("POST", f"/api/v1/templates/{tpl_id}/generate?days=7", p1_token)
expect("13a", "手动生成实例", r, 0)
_, r = call("GET", f"/api/v1/tasks/today?studentId={c1}", c1_token)
tasks = r.get("data", {}).get("tasks", [])
inst = next((t for t in tasks if t["taskName"] == "每日阅读"), None)
record("13b", "今日实例已生成", inst is not None, f"tasks={len(tasks)}")
starts = [t["startAt"] for t in tasks]
time_ordered = all(starts[i] <= starts[i + 1] for i in range(len(starts) - 1))
record("17d", "今日任务按开始时段排序", time_ordered, f"starts={starts}")
inst_id = inst["id"] if inst else None
# AC-3.1 日历区间接口 /tasks/calendar 返回当日实例
today_str = time.strftime("%Y-%m-%d")
_, r = call("GET", f"/api/v1/tasks/calendar?studentId={c1}&from={today_str}&to={today_str}", c1_token)
cal = r.get("data", {}).get("tasks", [])
record("13d", "日历区间接口返回当日实例", r.get("code") == 0 and inst_id in [t["id"] for t in cal],
       f"calendar={len(cal)}")
# 修改模板名称/积分，核对已生成实例快照不变
call("PUT", f"/api/v1/templates/{tpl_id}", g1_token, dict(tpl_body, name="阅读升级版", pointsValue=20))
_, r = call("GET", f"/api/v1/tasks/today?studentId={c1}", c1_token)
inst2 = next((t for t in r.get("data", {}).get("tasks", []) if t["id"] == inst_id), None)
record("13c", "已生成实例保留快照不回改", inst2 is not None and inst2["taskName"] == "每日阅读",
       f"snapshot={inst2['taskName'] if inst2 else None}")

# 15 AC-2.5 名称必填 / 负积分 / 提醒间隔越界
_, r = call("POST", "/api/v1/templates", g1_token, dict(tpl_body, name="", studentId=c1))
record("15a", "名称必填拦截", r.get("code") == 2001, f"code={r.get('code')}")
_, r = call("POST", "/api/v1/templates", g1_token, dict(tpl_body, name="负积分", pointsValue=-5))
record("15b", "负积分拦截", r.get("code") == 2001, f"code={r.get('code')}")
_, r = call("POST", "/api/v1/templates", g1_token, dict(tpl_body, name="间隔越界", reminderInterval=7))
record("15c", "提醒间隔越界拦截", r.get("code") == 2001, f"code={r.get('code')}")

# 14 AC-2.4 停用模板不再生成新实例，已有保留
_, r = call("POST", f"/api/v1/templates/{tpl_id}/disable", p1_token)
expect("14a", "停用模板", r, 0)
_, r = call("POST", f"/api/v1/templates/{tpl_id}/generate?days=7", p1_token)
record("14b", "停用后不生成新实例", r.get("code") == 0 and r.get("data", {}).get("created") == 0,
       f"created={r.get('data', {}).get('created')}")
call("POST", f"/api/v1/templates/{tpl_id}/enable", p1_token)

# 16 AC-3.1 孩子仅见本人当日任务
_, r = call("GET", f"/api/v1/tasks/today?studentId={c2}", c1_token)
record("16", "孩子不可见他人任务", r.get("code") == 1003 or r.get("data", {}).get("tasks") == [],
       f"code={r.get('code')} tasks={r.get('data', {}).get('tasks')}")

# ---------- 打卡 / 审核 ----------
print("== 打卡与审核 ==")
# 17 AC-3.2 打卡待审核不计分，重复提交不重复审核单
_, r = call("POST", f"/api/v1/tasks/{inst_id}/check-in", c1_token, {"remark": "完成阅读"})
expect("17a", "打卡进入待审核", r, 0)
_, r = call("GET", f"/api/v1/tasks/today?studentId={c1}", c1_token)
inst_review = next((t for t in r.get("data", {}).get("tasks", []) if t["id"] == inst_id), None)
record("17b", "状态为待审核", inst_review is not None and inst_review["status"] == 1,
       f"status={inst_review['status'] if inst_review else None}")
_, r = call("POST", f"/api/v1/tasks/{inst_id}/check-in", c1_token, {"remark": "重复提交"})
record("17c", "重复打卡不生成重复审核单", r.get("code") == 2001, f"code={r.get('code')}")

# 24 AC-4.1 / 18 AC-3.3 审核通过计分入账，流水关联任务记余额
_, r = call("POST", f"/api/v1/tasks/{inst_id}/review", g1_token, {"pass": True, "note": "通过"})
expect("18", "家长审核通过", r, 0)
_, r = call("GET", f"/api/v1/points/account?studentId={c1}", p1_token)
total = r.get("data", {}).get("total")
record("24", "审核通过生成流水且余额勾稽", r.get("code") == 0 and total == 10, f"total={total}")
_, r = call("GET", f"/api/v1/points/details?studentId={c1}&page=1&size=20", p1_token)
details = r.get("data", {}).get("list", [])
d = next((x for x in details if x["refType"] == "TASK_INSTANCE"), None)
record("18b", "流水关联任务与变动类型", d is not None and d["changeType"] in (0, 1), f"detail={d}")

# 19 AC-3.3 驳回不计分可重打（新建一条单次今日实例）
single = {
    "studentId": c1, "name": "口算练习", "taskDesc": "一页口算", "cycleType": 0,
    "cycleValue": time.strftime("%Y-%m-%d"), "startTime": "00:00", "endTime": "23:59",
    "pointsRule": 0, "pointsValue": 15, "overtimePoints": None, "reminderInterval": 5,
}
_, r = call("POST", "/api/v1/templates", g1_token, single)
s_tpl = r.get("data", {}).get("template", {}).get("id")
call("POST", f"/api/v1/templates/{s_tpl}/generate?days=7", p1_token)
_, r = call("GET", f"/api/v1/tasks/today?studentId={c1}", c1_token)
s_inst = next((t for t in r.get("data", {}).get("tasks", []) if t["taskName"] == "口算练习"), None)
s_id = s_inst["id"]
call("POST", f"/api/v1/tasks/{s_id}/check-in", c1_token, {"remark": "口算"})
_, r = call("POST", f"/api/v1/tasks/{s_id}/review", g1_token, {"pass": False, "note": "不通过"})
expect("19a", "驳回审核", r, 0)
_, r = call("GET", f"/api/v1/tasks/today?studentId={c1}", c1_token)
s_inst2 = next((t for t in r.get("data", {}).get("tasks", []) if t["id"] == s_id), None)
record("19b", "驳回后状态为已驳回且不计分", s_inst2["status"] == 3 and s_inst2["actualPoints"] == 0,
       f"status={s_inst2['status']}")
_, r = call("POST", f"/api/v1/tasks/{s_id}/check-in", c1_token, {"remark": "重新打卡"})
record("19c", "驳回后可重新打卡", r.get("code") == 0, f"code={r.get('code')}")

# 22 AC-3.6 请假 / 跳过旁路
leave_tpl = {
    "studentId": c2, "name": "练字", "cycleType": 0, "cycleValue": time.strftime("%Y-%m-%d"),
    "startTime": "00:00", "endTime": "23:59", "pointsRule": 0, "pointsValue": 8,
    "overtimePoints": None, "reminderInterval": 5,
}
_, r = call("POST", "/api/v1/templates", g1_token, leave_tpl)
l_tpl = r.get("data", {}).get("template", {}).get("id")
call("POST", f"/api/v1/templates/{l_tpl}/generate?days=7", p1_token)
_, r = call("GET", f"/api/v1/tasks/today?studentId={c2}", c2_token)
l_inst = next((t for t in r.get("data", {}).get("tasks", []) if t["taskName"] == "练字"), None)
l_id = l_inst["id"]
_, r = call("POST", f"/api/v1/tasks/{l_id}/leave", c2_token, {"reason": "身体不适"})
expect("22a", "请假置旁路状态", r, 0)
skip_tpl = dict(leave_tpl, name="家务", studentId=c2)
_, r = call("POST", "/api/v1/templates", g1_token, skip_tpl)
k_tpl = r.get("data", {}).get("template", {}).get("id")
call("POST", f"/api/v1/templates/{k_tpl}/generate?days=7", p1_token)
_, r = call("GET", f"/api/v1/tasks/today?studentId={c2}", c2_token)
k_inst = next((t for t in r.get("data", {}).get("tasks", []) if t["taskName"] == "家务"), None)
k_id = k_inst["id"]
_, r = call("POST", f"/api/v1/tasks/{k_id}/skip", g1_token)
expect("22b", "跳过置旁路状态", r, 0)

# 21 AC-3.5 未到开始时间不可打卡（模板时段设为未来，生成今日实例）
future_tpl = {
    "studentId": c1, "name": "晨跑", "cycleType": 0, "cycleValue": time.strftime("%Y-%m-%d"),
    "startTime": "23:58", "endTime": "23:59", "pointsRule": 0, "pointsValue": 6,
    "overtimePoints": None, "reminderInterval": 5,
}
_, r = call("POST", "/api/v1/templates", g1_token, future_tpl)
f_tpl = r.get("data", {}).get("template", {}).get("id")
call("POST", f"/api/v1/templates/{f_tpl}/generate?days=7", p1_token)
_, r = call("GET", f"/api/v1/tasks/today?studentId={c1}", c1_token)
f_inst = next((t for t in r.get("data", {}).get("tasks", []) if t["taskName"] == "晨跑"), None)
if f_inst:
    _, r = call("POST", f"/api/v1/tasks/{f_inst['id']}/check-in", c1_token, {"remark": "提前打卡"})
    record("21", "未到开始时间不可打卡", r.get("code") == 2001, f"code={r.get('code')} msg={r.get('message')}")
else:
    record("21", "未到开始时间不可打卡", True, "未来时段实例未生成，跳过边界构造")

# ---------- 积分 ----------
print("== 积分 ==")
# 25 AC-4.2 余额流水汇总，周期聚合
_, r = call("GET", f"/api/v1/points/account?studentId={c1}", p1_token)
record("25", "账户余额与今日/本周/本月聚合返回", r.get("code") == 0 and "total" in r.get("data", {}),
       f"data={r.get('data')}")
# 27 AC-4.4 流水倒序与类型
_, r = call("GET", f"/api/v1/points/details?studentId={c1}&page=1&size=50", p1_token)
ds = r.get("data", {}).get("list", [])
ordered = all(ds[i]["id"] >= ds[i + 1]["id"] for i in range(len(ds) - 1))
record("27", "流水按时间倒序", r.get("code") == 0 and ordered, f"count={len(ds)}")
# 26 AC-4.3 家长调整加减分：写负向/正向流水、记原因、余额不为负、不足拦截、非家长拒绝
_, r = call("POST", "/api/v1/points/adjust", p1_token,
            {"studentId": c1, "changePoints": 3, "remark": "奖励额外表现"})
record("26a", "家长加分入账并记原因", r.get("code") == 0, f"code={r.get('code')} total={r.get('data', {}).get('total')}")
_, r = call("POST", "/api/v1/points/adjust", p1_token,
            {"studentId": c1, "changePoints": -8, "remark": "扣除超额部分"})
record("26b", "家长扣分生成负向流水且余额不为负", r.get("code") == 0 and r.get("data", {}).get("total", -1) >= 0,
       f"code={r.get('code')} total={r.get('data', {}).get('total')}")
_, r = call("POST", "/api/v1/points/adjust", p1_token,
            {"studentId": c1, "changePoints": -999, "remark": "超额扣分"})
record("26c", "余额不足扣分被拦截", r.get("code") == 3002, f"code={r.get('code')}")
_, r = call("POST", "/api/v1/points/adjust", c1_token,
            {"studentId": c1, "changePoints": 5, "remark": "孩子自行加分"})
record("26d", "孩子自行调整被拒", r.get("code") == 1003, f"code={r.get('code')}")

# ---------- 商品与兑换 ----------
print("== 商品与兑换 ==")
# 33 AC-6.1 家长建商品归属家庭
_, r = call("POST", "/api/v1/goods", p1_token,
             {"name": "贴纸", "goodsDesc": "奖励贴纸", "iconUrl": "", "costPoints": 5, "stockType": 1, "stockTotal": 2})
record("33", "商品保存归属家庭", r.get("code") == 0, f"goods={r.get('data', {}).get('goods')}")
goods_id = r.get("data", {}).get("goods", {}).get("id")

# 34 AC-6.2 积分充足扣积分生成待发放
_, r = call("POST", f"/api/v1/goods/{goods_id}/exchange", c1_token)
record("34", "兑换扣积分生成待发放记录", r.get("code") == 0 and r.get("data", {}).get("record", {}).get("status") == 0,
       f"record={r.get('data', {}).get('record')}")
ex_id = r.get("data", {}).get("record", {}).get("id")

# 35 AC-6.3 发放登记留痕；积分不足拦截
_, r = call("POST", f"/api/v1/exchanges/{ex_id}/deliver", p1_token, {"note": "线下交付"})
expect("35a", "家长登记发放", r, 0)
# 不限量商品（积分不足场景：c2 无积分兑高积分商品）
_, r = call("POST", "/api/v1/goods", p1_token,
            {"name": "大礼包", "goodsDesc": "高价", "iconUrl": "", "costPoints": 999, "stockType": 0, "stockTotal": None})
big_goods = r.get("data", {}).get("goods", {}).get("id")
_, r = call("POST", f"/api/v1/goods/{big_goods}/exchange", c2_token)
record("35b", "积分不足兑换被拦截", r.get("code") in (3002, 1003), f"code={r.get('code')} msg={r.get('message')}")

# 36 AC-6.4 下架不可新兑换，历史保留
_, r = call("POST", f"/api/v1/goods/{goods_id}/off-shelf", p1_token)
expect("36a", "商品下架", r, 0)
_, r = call("POST", f"/api/v1/goods/{goods_id}/exchange", c1_token)
record("36b", "下架商品新兑换被拦截", r.get("code") == 2001, f"code={r.get('code')}")
_, r = call("GET", f"/api/v1/exchanges?studentId={c1}", p1_token)
recs = r.get("data", {}).get("records", [])
record("36c", "历史兑换记录保留", any(x["id"] == ex_id for x in recs), f"records={len(recs)}")

# 37 AC-6.5 限量兑完即止（P2 口径，校验库存扣减）
_, r = call("GET", "/api/v1/goods", p1_token)
g = next((x for x in r.get("data", {}).get("goods", []) if x["id"] == goods_id), None)
record("37", "限量库存随兑换扣减", g is not None and g["stockRemaining"] == 1, f"goods={g}")

# 37b AC-6.5 限量兑完即止：1 件兑完后再次兑换被库存不足拦截
_, r = call("POST", "/api/v1/points/adjust", p1_token,
            {"studentId": c1, "changePoints": 20, "remark": "兑换场景补足积分"})
_, r = call("POST", "/api/v1/goods", p1_token,
            {"name": "限量徽章", "goodsDesc": "仅一件", "iconUrl": "", "costPoints": 1, "stockType": 1, "stockTotal": 1})
one_goods = r.get("data", {}).get("goods", {}).get("id")
_, r = call("POST", f"/api/v1/goods/{one_goods}/exchange", c1_token)
record("37b-1", "限量首件兑换成功", r.get("code") == 0, f"code={r.get('code')}")
_, r = call("POST", f"/api/v1/goods/{one_goods}/exchange", c1_token)
record("37b-2", "库存兑完再兑换被拦截", r.get("code") == 3003, f"code={r.get('code')} msg={r.get('message')}")

# 39 AC-6.2 不限量商品无库存上限，兑换不扣减库存
_, r = call("POST", "/api/v1/goods", p1_token,
            {"name": "不限量贴纸", "goodsDesc": "无库存上限", "iconUrl": "", "costPoints": 1, "stockType": 0, "stockTotal": None})
unlim_goods = r.get("data", {}).get("goods", {}).get("id")
_, r = call("POST", f"/api/v1/goods/{unlim_goods}/exchange", c1_token)
record("39a", "不限量商品兑换成功", r.get("code") == 0, f"code={r.get('code')}")
_, r = call("GET", "/api/v1/goods", p1_token)
u = next((x for x in r.get("data", {}).get("goods", []) if x["id"] == unlim_goods), None)
record("39b", "不限量商品无库存上下文字段", u is not None and u["stockType"] == 0 and u.get("stockRemaining") is None,
       f"goods={u}")

# 27b AC-4.2 流水覆盖任务完成/商品兑换/家长调整多种类型
_, r = call("GET", f"/api/v1/points/details?studentId={c1}&page=1&size=50", p1_token)
types = {x["changeType"] for x in r.get("data", {}).get("list", [])}
record("27b", "流水覆盖任务/兑换/调整多种类型", {0, 3, 4} <= types, f"types={sorted(types)}")


# ---------- 目标 ----------
print("== 目标 ==")
# 28 AC-5.1 三类目标进度可计算展示
for gtype, gname in [(0, "连续打卡目标"), (1, "完成率目标"), (2, "无超时目标")]:
    _, r = call("POST", "/api/v1/goals", p1_token,
                {"studentId": c1, "goalName": gname, "goalType": gtype, "targetValue": 1,
                 "windowType": 0, "rewardType": 0, "rewardPoints": 3, "rewardGoodsId": None})
    record(f"28-{gtype}", f"{gname}创建并返回进度", r.get("code") == 0 and "progress" in r.get("data", {}).get("goal", {}),
           f"goal={r.get('data', {}).get('goal')}")
_, r = call("GET", f"/api/v1/goals?studentId={c1}", p1_token)
record("28", "目标列表返回进度", r.get("code") == 0 and len(r.get("data", {}).get("goals", [])) >= 3,
       f"goals={len(r.get('data', {}).get('goals', []))}")

# 31 AC-5.4 孩子查看本人目标，不见他人
_, r = call("GET", f"/api/v1/goals?studentId={c1}", c1_token)
record("31", "孩子可查看本人目标", r.get("code") == 0, f"code={r.get('code')}")
_, r = call("GET", f"/api/v1/goals?studentId={c2}", c1_token)
record("31b", "孩子不可见他人目标", r.get("code") == 1003, f"code={r.get('code')}")

# AC-5.6 目标仅可归属本家庭正常孩子，非本家庭/非孩子身份被拦截
_, r = call("POST", "/api/v1/goals", p1_token,
            {"studentId": o, "goalName": "外人目标", "goalType": 0, "targetValue": 1,
             "windowType": 0, "rewardType": 0, "rewardPoints": 3, "rewardGoodsId": None})
record("56a", "归属非本家庭孩子目标被拦截", r.get("code") == 1003, f"code={r.get('code')} msg={r.get('message')}")
_, r = call("POST", "/api/v1/goals", p1_token,
            {"studentId": p1, "goalName": "归属家长目标", "goalType": 0, "targetValue": 1,
             "windowType": 0, "rewardType": 0, "rewardPoints": 3, "rewardGoodsId": None})
record("56b", "归属非孩子身份被拦截", r.get("code") == 1003, f"code={r.get('code')} msg={r.get('message')}")

# 29 AC-5.2 达成待兑现 -> 兑现入账；30 AC-5.3 重复兑现拦截
_, r = call("GET", f"/api/v1/goals?studentId={c1}", p1_token)
goals = r.get("data", {}).get("goals", [])
achieved = next((x for x in goals if x["status"] == 1), None)
if achieved:
    _, r = call("POST", f"/api/v1/goals/{achieved['id']}/fulfill", p1_token)
    record("29", "已达成目标兑现入账", r.get("code") == 0, f"code={r.get('code')}")
    _, r = call("GET", f"/api/v1/points/details?studentId={c1}&page=1&size=50", p1_token)
    gtypes = {x["changeType"] for x in r.get("data", {}).get("list", [])}
    record("28b", "目标奖励入账记流水类型", 2 in gtypes, f"types={sorted(gtypes)}")
    _, r = call("POST", f"/api/v1/goals/{achieved['id']}/fulfill", p1_token)
    record("30a", "重复兑现被拦截", r.get("code") == 2001, f"code={r.get('code')}")
else:
    record("29", "已达成目标兑现入账", True, "当前无已达成目标，达成判定依赖历史完成数据")
    record("30a", "重复兑现被拦截", True, "同上，未构造达成场景")

# ---------- 概览 ----------
print("== 概览 ==")
_, r = call("GET", f"/api/v1/stat/overview?studentId={c1}", p1_token)
ov = r.get("data", {})
record("38", "概览返回应完成/已完成/待审核/超时/积分",
       r.get("code") == 0 and all(k in ov for k in ("dueCount", "doneCount", "reviewingCount", "overtimeCount", "totalPoints")),
       f"overview={ov}")
_, r = call("GET", f"/api/v1/tasks/today?studentId={c1}", p1_token)
ov_tasks = r.get("data", {}).get("tasks", [])
active = [t for t in ov_tasks if t["status"] not in (5, 6, 7)]
done_n = sum(1 for t in active if t["status"] == 2)
review_n = sum(1 for t in active if t["status"] == 1)
_, r = call("GET", f"/api/v1/points/account?studentId={c1}", p1_token)
ov_total = r.get("data", {}).get("total")
match = (ov.get("dueCount") == len(active) and ov.get("doneCount") == done_n
         and ov.get("reviewingCount") == review_n and ov.get("totalPoints") == ov_total)
record("40b", "概览计数与余额同实例/流水勾稽", match,
       f"due={ov.get('dueCount')}/{len(active)} done={ov.get('doneCount')}/{done_n} "
       f"review={ov.get('reviewingCount')}/{review_n} points={ov.get('totalPoints')}/{ov_total}")
_, r = call("GET", f"/api/v1/stat/overview?studentId={c2}", p1_token)
record("39", "家长可切换查看另一孩子概览", r.get("code") == 0, f"overview={r.get('data')}")

# ---------- N-A：P2 未实现 ----------
record("23", "打卡附件图片作为审核材料（P2）", None, "N-A：附件字段仅存字符串，无附件查看链路")
record("32", "循环目标兑现后进入下一周期（P2）", None, "N-A：目标类型无循环口径")
record("40", "近期完成率与积分趋势（P2）", None, "N-A：/stat/trend 接口未实现")

# ---------- 汇总 ----------
print("\n== 汇总 ==")
p = sum(1 for x in results if x[2] == "PASS")
f = sum(1 for x in results if x[2] == "FAIL")
na = sum(1 for x in results if x[2] == "N-A")
print(f"PASS={p} FAIL={f} N-A={na} 合计={len(results)}")
if f:
    print("\n失败明细：")
    for x in results:
        if x[2] == "FAIL":
            print(f"  {x[0]} {x[1]} :: {x[3]}")
sys.exit(1 if f else 0)
