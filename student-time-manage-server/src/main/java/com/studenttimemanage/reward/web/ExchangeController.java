package com.studenttimemanage.reward.web;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.common.web.ApiResponse;
import com.studenttimemanage.family.service.FamilyService;
import com.studenttimemanage.reward.repository.ExchangeRepository.ExchangeRow;
import com.studenttimemanage.reward.service.ExchangeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/** 兑换记录接口：查询、家长发放登记、取消退回。 */
@RestController
@RequestMapping("/api/v1/exchanges")
public class ExchangeController {

    private final ExchangeService exchangeService;
    private final FamilyService familyService;

    public ExchangeController(ExchangeService exchangeService, FamilyService familyService) {
        this.exchangeService = exchangeService;
        this.familyService = familyService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(@RequestParam long studentId) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        var list = exchangeService.list(familyId, userId, studentId);
        return ApiResponse.ok(Map.of("records", list.stream().map(ExchangeController::toMap).toList()));
    }

    @PostMapping("/{id}/deliver")
    public ApiResponse<Void> deliver(@PathVariable long id, @RequestBody(required = false) DeliverReq req) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        exchangeService.deliver(id, req == null ? null : req.note(), userId, familyId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable long id, @RequestBody(required = false) CancelReq req) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        exchangeService.cancel(id, req == null ? null : req.reason(), userId, familyId);
        return ApiResponse.ok(null);
    }

    public static Map<String, Object> toMap(ExchangeRow e) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", e.id());
        m.put("studentId", e.studentId());
        m.put("goodsId", e.goodsId());
        m.put("costPoints", e.costPoints());
        m.put("status", e.status());
        m.put("deliverNote", e.deliverNote() == null ? "" : e.deliverNote());
        m.put("deliverTime", e.deliverTime() == null ? null : e.deliverTime().toString());
        m.put("createdAt", e.createdAt().toString());
        return m;
    }

    private long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    public record DeliverReq(String note) {
    }

    public record CancelReq(String reason) {
    }
}
