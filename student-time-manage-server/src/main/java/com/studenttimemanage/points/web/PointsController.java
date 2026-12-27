package com.studenttimemanage.points.web;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.common.web.ApiResponse;
import com.studenttimemanage.family.service.FamilyService;
import com.studenttimemanage.points.repository.PointsRepository.DetailRow;
import com.studenttimemanage.points.service.PointsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 积分账户与流水查询接口。
 */
@RestController
@RequestMapping("/api/v1/points")
public class PointsController {

    private final PointsService pointsService;
    private final FamilyService familyService;

    public PointsController(PointsService pointsService, FamilyService familyService) {
        this.pointsService = pointsService;
        this.familyService = familyService;
    }

    @GetMapping("/account")
    public ApiResponse<Map<String, Object>> account(@RequestParam long studentId) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        PointsService.AccountView view = pointsService.account(familyId, userId, studentId);
        return ApiResponse.ok(Map.of(
                "total", view.total(), "today", view.today(), "week", view.week(), "month", view.month()));
    }

    @GetMapping("/details")
    public ApiResponse<Map<String, Object>> details(@RequestParam long studentId,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        PointsService.PageView view = pointsService.details(familyId, userId, studentId, page, size);
        List<Map<String, Object>> list = view.list().stream().map(PointsController::toMap).toList();
        return ApiResponse.ok(Map.of("list", list, "total", view.total(), "page", view.page(), "size", view.size()));
    }

    private static Map<String, Object> toMap(DetailRow d) {
        return Map.of(
                "id", d.id(),
                "changeType", d.changeType(),
                "changePoints", d.changePoints(),
                "afterPoints", d.afterPoints(),
                "refType", d.refType() == null ? "" : d.refType(),
                "refId", d.refId() == null ? 0 : d.refId(),
                "remark", d.remark() == null ? "" : d.remark(),
                "createdAt", d.createdAt().toString());
    }

    private long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }
}
