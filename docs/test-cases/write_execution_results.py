# -*- coding: utf-8 -*-
"""
按接口级自测执行结果回填「研发自测用例.xlsx」末列「执行结果」。
结论取值：通过 / 部分通过 / 不适用。部分通过的覆盖深度说明见准出报告。
用例编号与 cases.json 顺序一致（1-42）。
"""
import openpyxl

XLSX = r"D:\workspaces\student-time-manage\docs\test-cases\学生时间管理-研发自测用例.xlsx"

PASS = {1, 2, 3, 4, 5, 6, 7, 9, 10, 11, 12, 13, 14, 15, 16, 18, 19, 20, 22,
        25, 27, 29, 30, 32, 33, 35, 36, 37, 38, 39}
PARTIAL = {8, 17, 21, 23, 26, 28, 31, 40, 41}
NA = {24, 34, 42}

wb = openpyxl.load_workbook(XLSX)
ws = wb["研发自测用例"]
last_col = ws.max_column
summary = {"通过": 0, "部分通过": 0, "不适用": 0}

for r in range(2, ws.max_row + 1):
    case_id = ws.cell(r, 1).value
    if case_id in PASS:
        result = "通过"
    elif case_id in PARTIAL:
        result = "部分通过"
    elif case_id in NA:
        result = "不适用"
    else:
        raise SystemExit(f"用例 {case_id} 未分配结论")
    ws.cell(r, last_col).value = result
    summary[result] += 1

wb.save(XLSX)
print("回填完成", summary)
