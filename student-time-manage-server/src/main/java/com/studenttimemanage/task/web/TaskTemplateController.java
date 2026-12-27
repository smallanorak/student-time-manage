package com.studenttimemanage.task.web;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.common.web.ApiResponse;
import com.studenttimemanage.family.service.FamilyService;
import com.studenttimemanage.task.repository.TaskRepository.TemplateRow;
import com.studenttimemanage.task.service.TaskGenerateService;
import com.studenttimemanage.task.service.TaskTemplateService;
import com.studenttimemanage.task.service.TaskTemplateService.TemplateRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 任务模板接口：查询、新建、编辑、启停、手动补生成实例。
 */
@RestController
@RequestMapping("/api/v1/templates")
public class TaskTemplateController {

    private final TaskTemplateService templateService;
    private final TaskGenerateService generateService;
    private final FamilyService familyService;

    public TaskTemplateController(TaskTemplateService templateService,
                                  TaskGenerateService generateService,
                                  FamilyService familyService) {
        this.templateService = templateService;
        this.generateService = generateService;
        this.familyService = familyService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(@RequestParam(required = false) Long studentId) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        List<TemplateRow> templates = templateService.list(familyId, userId, studentId);
        return ApiResponse.ok(Map.of("templates", templates.stream().map(TaskTemplateController::toMap).toList()));
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestBody TemplateRequest req) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        TemplateRow row = templateService.create(req, userId, familyId);
        return ApiResponse.ok(Map.of("template", toMap(row)));
    }

    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable long id, @RequestBody TemplateRequest req) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        TemplateRow row = templateService.update(id, req, userId, familyId);
        return ApiResponse.ok(Map.of("template", toMap(row)));
    }

    @PostMapping("/{id}/disable")
    public ApiResponse<Void> disable(@PathVariable long id) {
        changeStatus(id, 1);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/enable")
    public ApiResponse<Void> enable(@PathVariable long id) {
        changeStatus(id, 0);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/generate")
    public ApiResponse<Map<String, Object>> generate(@PathVariable long id,
                                                     @RequestParam(defaultValue = "7") int days) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        int created = generateService.generateManual(id, familyId, days);
        return ApiResponse.ok(Map.of("created", created));
    }

    private void changeStatus(long id, int status) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        templateService.changeStatus(id, userId, familyId, status);
    }

    private static Map<String, Object> toMap(TemplateRow t) {
        Map<String, Object> m = new java.util.HashMap<>();
        m.put("id", t.id());
        m.put("studentId", t.studentId());
        m.put("name", t.name());
        m.put("taskDesc", t.taskDesc() == null ? "" : t.taskDesc());
        m.put("cycleType", t.cycleType());
        m.put("cycleValue", t.cycleValue() == null ? "" : t.cycleValue());
        m.put("startTime", t.startTime().toString());
        m.put("endTime", t.endTime().toString());
        m.put("pointsRule", t.pointsRule());
        m.put("pointsValue", t.pointsValue());
        m.put("overtimePoints", t.overtimePoints() == null ? 0 : t.overtimePoints());
        m.put("reminderInterval", t.reminderInterval());
        m.put("status", t.status());
        return m;
    }

    private long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }
}
