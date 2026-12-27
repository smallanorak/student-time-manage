# -*- coding: utf-8 -*-
"""
按接口级自测执行结果回填「研发自测用例.xlsx」末列「执行结果」。
结论取值：通过 / 部分通过 / 不适用。部分通过的覆盖深度说明见准出报告。
用例编号与 cases.json 顺序一致（1-40）。
"""
import openpyxl

XLSX = r"D:\workspaces\student-time-manage\docs\test-cases\学生时间管理-研发自测用例.xlsx"

PASS = {1, 2, 3, 4, 5, 6, 8, 9, 10, 11, 12, 13, 14, 15, 17, 18, 19, 21,
        24, 26, 28, 29, 31, 33, 34, 36}
PARTIAL = {7, 16, 20, 22, 25, 27, 30, 35, 37, 38, 39}
NA = {23, 32, 40}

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
