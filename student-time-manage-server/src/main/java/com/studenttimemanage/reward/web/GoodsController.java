package com.studenttimemanage.reward.web;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.common.web.ApiResponse;
import com.studenttimemanage.family.service.FamilyService;
import com.studenttimemanage.reward.repository.GoodsRepository.GoodsRow;
import com.studenttimemanage.reward.service.ExchangeService;
import com.studenttimemanage.reward.service.GoodsService;
import com.studenttimemanage.reward.service.GoodsService.GoodsRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/** 奖励商品接口：家长维护，孩子兑换。 */
@RestController
@RequestMapping("/api/v1/goods")
public class GoodsController {

    private final GoodsService goodsService;
    private final ExchangeService exchangeService;
    private final FamilyService familyService;

    public GoodsController(GoodsService goodsService, ExchangeService exchangeService, FamilyService familyService) {
        this.goodsService = goodsService;
        this.exchangeService = exchangeService;
        this.familyService = familyService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list() {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        var list = goodsService.list(familyId, userId);
        return ApiResponse.ok(Map.of("goods", list.stream().map(GoodsController::toMap).toList()));
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestBody GoodsRequest req) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        GoodsRow row = goodsService.create(req, userId, familyId);
        return ApiResponse.ok(Map.of("goods", toMap(row)));
    }

    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable long id, @RequestBody GoodsRequest req) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        GoodsRow row = goodsService.update(id, req, userId, familyId);
        return ApiResponse.ok(Map.of("goods", toMap(row)));
    }

    @PostMapping("/{id}/off-shelf")
    public ApiResponse<Void> offShelf(@PathVariable long id) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        goodsService.changeStatus(id, userId, familyId, 1);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/on-shelf")
    public ApiResponse<Void> onShelf(@PathVariable long id) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        goodsService.changeStatus(id, userId, familyId, 0);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/exchange")
    public ApiResponse<Map<String, Object>> exchange(@PathVariable long id) {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        var record = exchangeService.exchange(id, userId, familyId);
        return ApiResponse.ok(Map.of("record", ExchangeController.toMap(record)));
    }

    private static Map<String, Object> toMap(GoodsRow g) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", g.id());
        m.put("name", g.name());
        m.put("goodsDesc", g.goodsDesc() == null ? "" : g.goodsDesc());
        m.put("iconUrl", g.iconUrl() == null ? "" : g.iconUrl());
        m.put("costPoints", g.costPoints());
        m.put("stockType", g.stockType());
        m.put("stockTotal", g.stockTotal());
        m.put("stockRemaining", g.stockRemaining());
        m.put("status", g.status());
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
