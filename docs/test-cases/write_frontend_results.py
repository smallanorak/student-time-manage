# -*- coding: utf-8 -*-
"""
按 Android 模拟器实测结果回填「前端自测用例.xlsx」末列「执行结果」。
结论取值：通过 / 部分通过 / 不适用。部分通过的覆盖深度说明见准出报告第 4 节。
用例编号与 frontend-cases.json 顺序一致（1-21）。

本轮实测（Android 模拟器）：
- 2 孩子端登录查看本人今日任务并打卡：进入孩子主页，仅见本人任务，待开始任务打卡后转待审核
- 3 已登录冷启动恢复会话与角色归属：force-stop 重启后直进主页，token/归属/角色恢复
- 4 退出登录清除本地会话：退出后回到登录页，token 与归属信息清除
- 5 孩子端隐藏家长专属管理入口：模板/商品/目标/成员/加减分/审核发放入口均不可见
- 6 家长端可见配置与管理入口：模板、商品、目标、兑换、成员、加减分入口可见
- 7 任务列表状态文案与超时标记：已完成/待开始/待审核文案、时段、积分与超时标记渲染正常
- 11 概览计数与积分、连续天数：概览各数值与 overview 接口返回一致
- 13 积分账户四档与流水：四档余额与流水类型、分值、备注、时间展示正常
- 21 前端接口契约对齐与错误码提示：路径/键名与后端一致，业务错误以可读文案提示
其余用例依赖家长审核/加减分/模板商品目标增删改、请假跳过、多孩子切换或小程序运行环境，
本轮仅完成代码实现与契约静态对齐，端到端交互闭环待补数据与小程序环境后复核，记部分通过。
"""
import openpyxl

XLSX = r"D:\workspaces\student-time-manage\docs\test-cases\学生时间管理-前端自测用例.xlsx"

PASS = {2, 3, 4, 5, 6, 7, 11, 13, 21}
PARTIAL = {1, 8, 9, 10, 12, 14, 15, 16, 17, 18, 19, 20}

wb = openpyxl.load_workbook(XLSX)
ws = wb["前端自测用例"]
last_col = ws.max_column
summary = {"通过": 0, "部分通过": 0, "不适用": 0}

for r in range(2, ws.max_row + 1):
    case_id = ws.cell(r, 1).value
    if case_id in PASS:
        result = "通过"
    elif case_id in PARTIAL:
        result = "部分通过"
    else:
        raise SystemExit(f"用例 {case_id} 未分配结论")
    ws.cell(r, last_col).value = result
    summary[result] += 1

wb.save(XLSX)
print("回填完成", summary)
