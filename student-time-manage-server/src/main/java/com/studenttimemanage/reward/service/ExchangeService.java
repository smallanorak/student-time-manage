package com.studenttimemanage.reward.service;

import com.studenttimemanage.common.enums.ExchangeStatus;
import com.studenttimemanage.common.enums.GoodsStatus;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.enums.PointsChangeType;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.family.service.AuditService;
import com.studenttimemanage.points.service.PointsService;
import com.studenttimemanage.reward.repository.ExchangeRepository;
import com.studenttimemanage.reward.repository.ExchangeRepository.ExchangeRow;
import com.studenttimemanage.reward.repository.GoodsRepository;
import com.studenttimemanage.reward.repository.GoodsRepository.GoodsRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 兑换：扣积分扣库存生成待发放；发放登记；取消退回积分与库存。 */
@Service
public class ExchangeService {

    private final ExchangeRepository exchangeRepository;
    private final GoodsRepository goodsRepository;
    private final FamilyRepository familyRepository;
    private final PointsService pointsService;
    private final AuditService auditService;

    public ExchangeService(ExchangeRepository exchangeRepository, GoodsRepository goodsRepository,
                           FamilyRepository familyRepository, PointsService pointsService,
                           AuditService auditService) {
        this.exchangeRepository = exchangeRepository;
        this.goodsRepository = goodsRepository;
        this.familyRepository = familyRepository;
        this.pointsService = pointsService;
        this.auditService = auditService;
    }

    public List<ExchangeRow> list(long familyId, long operatorId, long studentId) {
        MemberRow me = assertActiveMember(familyId, operatorId);
        assertVisibleStudent(me, familyId, studentId);
        return exchangeRepository.listRecords(familyId, studentId);
    }

    private void assertVisibleStudent(MemberRow me, long familyId, long studentId) {
        if (me.role() != MemberRole.CHILD) {
            familyRepository.findMember(familyId, studentId)
                    .filter(m -> m.status() == MemberStatus.ACTIVE)
                    .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "成员不属于该家庭"));
            return;
        }
        if (studentId != me.userId()) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅可查看本人兑换记录");
        }
    }

    @Transactional
    public ExchangeRow exchange(long goodsId, long operatorId, long familyId) {
        MemberRow me = assertActiveMember(familyId, operatorId);
        if (me.role() != MemberRole.CHILD) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅孩子本人可兑换");
        }
        GoodsRow goods = goodsRepository.findGoods(goodsId, familyId)
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "商品不存在"));
        if (goods.status() != GoodsStatus.ON_SHELF) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品已下架");
        }
        if (goods.stockType() == 1 && (goods.stockRemaining() == null || goods.stockRemaining() <= 0)) {
            throw new BizException(ErrorCode.STOCK_NOT_ENOUGH);
        }

        long studentId = me.userId();
        pointsService.adjust(familyId, studentId, PointsChangeType.GOODS_EXCHANGE, -goods.costPoints(),
                "GOODS", goodsId, goods.name(), operatorId);

        int remaining = goods.stockType() == 1 ? goods.stockRemaining() - 1 : null;
        if (goods.stockType() == 1) {
            goodsRepository.deductStock(goodsId, remaining);
        }
        long id = exchangeRepository.insertRecord(familyId, studentId, goodsId, goods.costPoints(), operatorId);
        return exchangeRepository.findRecord(id, familyId).orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
    }

    @Transactional
    public void deliver(long recordId, String note, long operatorId, long familyId) {
        assertParent(familyId, operatorId);
        ExchangeRow record = exchangeRepository.findRecord(recordId, familyId)
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "兑换记录不存在"));
        if (record.status() != ExchangeStatus.PENDING) {
            throw new BizException(ErrorCode.PARAM_INVALID, "仅待发放记录可登记发放");
        }
        exchangeRepository.markDelivered(recordId, operatorId, note, LocalDateTime.now());
        auditService.record(familyId, operatorId, "EXCHANGE_DELIVER", "EXCHANGE", recordId, note);
    }

    @Transactional
    public void cancel(long recordId, String reason, long operatorId, long familyId) {
        MemberRow me = assertActiveMember(familyId, operatorId);
        ExchangeRow record = exchangeRepository.findRecord(recordId, familyId)
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "兑换记录不存在"));
        if (record.status() != ExchangeStatus.PENDING) {
            throw new BizException(ErrorCode.PARAM_INVALID, "仅待发放记录可取消");
        }
        boolean isParent = me.role() == MemberRole.PRIMARY_PARENT || me.role() == MemberRole.GUARDIAN_PARENT;
        if (!isParent && record.studentId() != operatorId) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅家长或兑换孩子本人可取消");
        }

        GoodsRow goods = goodsRepository.findGoods(record.goodsId(), familyId)
                .orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
        pointsService.adjust(familyId, record.studentId(), PointsChangeType.GOODS_EXCHANGE, record.costPoints(),
                "GOODS", record.goodsId(), "取消兑换退回：" + goods.name(), operatorId);
        if (goods.stockType() == 1) {
            int remaining = (goods.stockRemaining() == null ? 0 : goods.stockRemaining()) + 1;
            goodsRepository.restoreStock(goods.id(), remaining);
        }
        exchangeRepository.markCancelled(recordId, reason);
        auditService.record(familyId, operatorId, "EXCHANGE_CANCEL", "EXCHANGE", recordId, reason);
    }

    private MemberRow assertParent(long familyId, long operatorId) {
        MemberRow member = assertActiveMember(familyId, operatorId);
        if (member.role() != MemberRole.PRIMARY_PARENT && member.role() != MemberRole.GUARDIAN_PARENT) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅家长可操作");
        }
        return member;
    }

    private MemberRow assertActiveMember(long familyId, long operatorId) {
        MemberRow member = familyRepository.findMember(familyId, operatorId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN));
        if (member.status() != MemberStatus.ACTIVE) {
            throw new BizException(ErrorCode.FORBIDDEN, "待确认成员无操作权限");
        }
        return member;
    }
}
