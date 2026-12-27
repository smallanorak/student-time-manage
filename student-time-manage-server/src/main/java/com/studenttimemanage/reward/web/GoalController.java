package com.studenttimemanage.reward.web;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.common.web.ApiResponse;
import com.studenttimemanage.family.service.FamilyService;
import com.studenttimemanage.reward.service.GoalService;
import com.studenttimemanage.reward.service.GoalService.GoalRequest;
import com.studenttimemanage.reward.service.GoalService.GoalView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/** 奖励目标接口：查询（含进度）、家长维护、兑现、取消。 */
@RestController
@RequestMapping("/api/v1/goals")
public class GoalController {

    private final GoalService goalService;
    private final FamilyService familyService;

    public GoalController(GoalService goalService, FamilyService familyService) {
        this.goalService = goalService;
        this.familyService = familyService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(@RequestParam long studentId) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        var list = goalService.list(familyId, userId, studentId);
        return ApiResponse.ok(Map.of("goals", list.stream().map(GoalController::toMap).toList()));
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestBody GoalRequest req) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        var row = goalService.create(req, userId, familyId);
        return ApiResponse.ok(Map.of("goal", toMap(goalService.view(row))));
    }

    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable long id, @RequestBody GoalRequest req) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        var row = goalService.update(id, req, userId, familyId);
        return ApiResponse.ok(Map.of("goal", toMap(goalService.view(row))));
    }

    @PostMapping("/{id}/fulfill")
    public ApiResponse<Void> fulfill(@PathVariable long id) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        goalService.fulfill(id, userId, familyId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable long id) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        goalService.cancel(id, userId, familyId);
        return ApiResponse.ok(null);
    }

    private static Map<String, Object> toMap(GoalView v) {
        var g = v.goal();
        Map<String, Object> m = new HashMap<>();
        m.put("id", g.id());
        m.put("studentId", g.studentId());
        m.put("goalName", g.goalName());
        m.put("goalType", g.goalType());
        m.put("targetValue", g.targetValue());
        m.put("windowType", g.windowType());
        m.put("rewardType", g.rewardType());
        m.put("rewardPoints", g.rewardPoints());
        m.put("rewardGoodsId", g.rewardGoodsId());
        m.put("status", g.status());
        m.put("progress", v.progress());
        m.put("achieveTime", g.achieveTime() == null ? null : g.achieveTime().toString());
        m.put("fulfillTime", g.fulfillTime() == null ? null : g.fulfillTime().toString());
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
