package com.studenttimemanage.task.web;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.common.web.ApiResponse;
import com.studenttimemanage.task.repository.TaskRepository.InstanceView;
import com.studenttimemanage.task.service.TaskCheckService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 任务实例接口：今日/区间查询、打卡、审核、请假、跳过。
 */
@RestController
@RequestMapping("/api/v1/tasks")
public class TaskCheckController {

    private final TaskCheckService checkService;

    public TaskCheckController(TaskCheckService checkService) {
        this.checkService = checkService;
    }

    @GetMapping("/today")
    public ApiResponse<Map<String, Object>> today(@RequestParam long studentId) {
        List<InstanceView> list = checkService.today(studentId);
        return ApiResponse.ok(Map.of("tasks", list.stream().map(TaskCheckController::toMap).toList()));
    }

    @RequestMapping(path = {"", "/calendar"}, method = RequestMethod.GET)
    public ApiResponse<Map<String, Object>> range(@RequestParam long studentId,
                                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        List<InstanceView> list = checkService.listRange(studentId, from, to);
        return ApiResponse.ok(Map.of("tasks", list.stream().map(TaskCheckController::toMap).toList()));
    }

    @PostMapping("/{id}/check-in")
    public ApiResponse<Void> checkIn(@PathVariable long id, @RequestBody(required = false) CheckInReq req) {
        checkService.checkIn(id, req == null ? null : req.remark(), req == null ? null : req.attachments());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/review")
    public ApiResponse<Void> review(@PathVariable long id, @RequestBody ReviewReq req) {
        checkService.review(id, req.pass(), req.note());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/leave")
    public ApiResponse<Void> leave(@PathVariable long id, @RequestBody(required = false) LeaveReq req) {
        checkService.leave(id, req == null ? null : req.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/skip")
    public ApiResponse<Void> skip(@PathVariable long id) {
        checkService.skip(id);
        return ApiResponse.ok(null);
    }

    private static Map<String, Object> toMap(InstanceView t) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", t.id());
        m.put("studentId", t.studentId());
        m.put("taskName", t.taskName());
        m.put("taskDesc", t.taskDesc() == null ? "" : t.taskDesc());
        m.put("taskDate", t.taskDate().toString());
        m.put("startAt", t.startAt().toString());
        m.put("endAt", t.endAt().toString());
        m.put("status", t.status());
        m.put("pointsRule", t.pointsRule());
        m.put("pointsValue", t.pointsValue());
        m.put("isOvertime", t.isOvertime());
        m.put("actualPoints", t.actualPoints());
        m.put("checkInTime", t.checkInTime() == null ? null : t.checkInTime().toString());
        m.put("reviewNote", t.reviewNote() == null ? "" : t.reviewNote());
        return m;
    }

    private long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    public record CheckInReq(String remark, String attachments) {
    }

    public record ReviewReq(boolean pass, String note) {
    }

    public record LeaveReq(String reason) {
    }
}
