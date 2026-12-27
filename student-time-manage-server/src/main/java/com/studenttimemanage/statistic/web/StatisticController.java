package com.studenttimemanage.statistic.web;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.common.web.ApiResponse;
import com.studenttimemanage.family.service.FamilyService;
import com.studenttimemanage.statistic.service.StatisticService;
import com.studenttimemanage.statistic.service.StatisticService.Overview;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 统计概览接口。 */
@RestController
@RequestMapping("/api/v1/stat")
public class StatisticController {

    private final StatisticService statisticService;
    private final FamilyService familyService;

    public StatisticController(StatisticService statisticService, FamilyService familyService) {
        this.statisticService = statisticService;
        this.familyService = familyService;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview(@RequestParam long studentId) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        Overview overview = statisticService.overview(familyId, userId, studentId);
        return ApiResponse.ok(Map.of(
                "dueCount", overview.dueCount(),
                "doneCount", overview.doneCount(),
                "reviewingCount", overview.reviewingCount(),
                "overtimeCount", overview.overtimeCount(),
                "totalPoints", overview.totalPoints(),
                "streak", overview.streak()));
    }

    private long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }
}
