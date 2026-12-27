package com.studenttimemanage.reward.service;

import com.studenttimemanage.common.enums.GoodsStatus;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.reward.repository.GoodsRepository;
import com.studenttimemanage.reward.repository.GoodsRepository.GoodsRow;
import org.springframework.stereotype.Service;

import java.util.List;

/** 奖励商品：家长维护上下架，孩子端仅见上架商品。 */
@Service
public class GoodsService {

    private final GoodsRepository goodsRepository;
    private final FamilyRepository familyRepository;

    public GoodsService(GoodsRepository goodsRepository, FamilyRepository familyRepository) {
        this.goodsRepository = goodsRepository;
        this.familyRepository = familyRepository;
    }

    public List<GoodsRow> list(long familyId, long operatorId) {
        MemberRow member = assertActiveMember(familyId, operatorId);
        boolean asParent = member.role() == MemberRole.PRIMARY_PARENT || member.role() == MemberRole.GUARDIAN_PARENT;
        return goodsRepository.listGoods(familyId, !asParent);
    }

    public GoodsRow create(GoodsRequest req, long operatorId, long familyId) {
        assertParent(familyId, operatorId);
        validate(req);
        int stockType = req.stockType();
        Integer total = stockType == 1 ? req.stockTotal() : null;
        Integer remaining = stockType == 1 ? req.stockTotal() : null;
        long id = goodsRepository.insertGoods(new GoodsRow(null, familyId, req.name(), req.goodsDesc(), req.iconUrl(),
                req.costPoints(), stockType, total, remaining, GoodsStatus.ON_SHELF));
        return goodsRepository.findGoods(id, familyId).orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
    }

    public GoodsRow update(long id, GoodsRequest req, long operatorId, long familyId) {
        assertParent(familyId, operatorId);
        GoodsRow existing = goodsRepository.findGoods(id, familyId)
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "商品不存在"));
        validate(req);
        int stockType = req.stockType();
        Integer total = stockType == 1 ? req.stockTotal() : null;
        Integer remaining = stockType == 1 ? req.stockTotal() : existing.stockRemaining();
        goodsRepository.updateGoods(new GoodsRow(id, familyId, req.name(), req.goodsDesc(), req.iconUrl(),
                req.costPoints(), stockType, total, remaining, existing.status()));
        return goodsRepository.findGoods(id, familyId).orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
    }

    public void changeStatus(long id, long operatorId, long familyId, int status) {
        assertParent(familyId, operatorId);
        goodsRepository.findGoods(id, familyId).orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "商品不存在"));
        goodsRepository.updateStatus(id, familyId, status);
    }

    private void validate(GoodsRequest req) {
        if (req.name() == null || req.name().isBlank() || req.name().length() > 100) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品名称需为 1-100 字");
        }
        if (req.goodsDesc() != null && req.goodsDesc().length() > 255) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品描述不能超过 255 字");
        }
        if (req.costPoints() == null || req.costPoints() <= 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "所需积分须为正整数");
        }
        if (req.stockType() != 0 && req.stockType() != 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "库存类型非法");
        }
        if (req.stockType() == 1 && (req.stockTotal() == null || req.stockTotal() < 0)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "限量商品库存总量须为非负整数");
        }
    }

    private void assertParent(long familyId, long operatorId) {
        MemberRow member = assertActiveMember(familyId, operatorId);
        if (member.role() != MemberRole.PRIMARY_PARENT && member.role() != MemberRole.GUARDIAN_PARENT) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅家长可维护商品");
        }
    }

    private MemberRow assertActiveMember(long familyId, long operatorId) {
        MemberRow member = familyRepository.findMember(familyId, operatorId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN));
        if (member.status() != MemberStatus.ACTIVE) {
            throw new BizException(ErrorCode.FORBIDDEN, "待确认成员无操作权限");
        }
        return member;
    }

    public record GoodsRequest(String name, String goodsDesc, String iconUrl, Integer costPoints,
                               int stockType, Integer stockTotal) {
    }
}
