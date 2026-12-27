package com.studenttimemanage.reward.service;

import com.studenttimemanage.common.enums.GoodsStatus;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.enums.PointsChangeType;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.points.service.PointsService;
import com.studenttimemanage.reward.repository.ExchangeRepository;
import com.studenttimemanage.reward.repository.ExchangeRepository.ExchangeRow;
import com.studenttimemanage.reward.repository.GoodsRepository;
import com.studenttimemanage.reward.repository.GoodsRepository.GoodsRow;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExchangeServiceTest {

    @Mock
    ExchangeRepository exchangeRepository;
    @Mock
    GoodsRepository goodsRepository;
    @Mock
    FamilyRepository familyRepository;
    @Mock
    PointsService pointsService;
    @Mock
    com.studenttimemanage.family.service.AuditService auditService;
    @InjectMocks
    ExchangeService exchangeService;

    private static final long FAMILY = 10L;
    private static final long STUDENT = 20L;

    private MemberRow child() {
        return new MemberRow(2L, FAMILY, STUDENT, MemberRole.CHILD, "孩", MemberStatus.ACTIVE);
    }

    @Test
    void exchangeDeductsPointsAndStock() {
        when(familyRepository.findMember(FAMILY, STUDENT)).thenReturn(Optional.of(child()));
        GoodsRow goods = new GoodsRow(5L, FAMILY, "贴纸", null, null, 30, 1, 5, 5, GoodsStatus.ON_SHELF);
        when(goodsRepository.findGoods(5L, FAMILY)).thenReturn(Optional.of(goods));
        when(exchangeRepository.insertRecord(FAMILY, STUDENT, 5L, 30, STUDENT)).thenReturn(99L);
        when(exchangeRepository.findRecord(99L, FAMILY)).thenReturn(Optional.of(
                new ExchangeRow(99L, FAMILY, STUDENT, 5L, 30, 0, null, null, STUDENT, LocalDateTime.now())));

        exchangeService.exchange(5L, STUDENT, FAMILY);

        verify(pointsService).adjust(eq(FAMILY), eq(STUDENT), eq(PointsChangeType.GOODS_EXCHANGE), eq(-30),
                eq("GOODS"), eq(5L), any(), eq(STUDENT));
        verify(goodsRepository).deductStock(eq(5L), eq(4));
    }

    @Test
    void exchangeRejectedWhenStockEmpty() {
        when(familyRepository.findMember(FAMILY, STUDENT)).thenReturn(Optional.of(child()));
        GoodsRow goods = new GoodsRow(5L, FAMILY, "贴纸", null, null, 30, 1, 5, 0, GoodsStatus.ON_SHELF);
        when(goodsRepository.findGoods(5L, FAMILY)).thenReturn(Optional.of(goods));

        BizException ex = assertThrows(BizException.class, () -> exchangeService.exchange(5L, STUDENT, FAMILY));
        assertEquals(ErrorCode.STOCK_NOT_ENOUGH, ex.errorCode());
        verify(pointsService, never()).adjust(anyLong(), anyLong(), anyInt(), anyInt(), any(), any(), any(), any());
    }

    @Test
    void exchangeUnlimitedGoodsDoesNotTouchStock() {
        when(familyRepository.findMember(FAMILY, STUDENT)).thenReturn(Optional.of(child()));
        GoodsRow goods = new GoodsRow(6L, FAMILY, "不限量", null, null, 10, 0, null, null, GoodsStatus.ON_SHELF);
        when(goodsRepository.findGoods(6L, FAMILY)).thenReturn(Optional.of(goods));
        when(exchangeRepository.insertRecord(FAMILY, STUDENT, 6L, 10, STUDENT)).thenReturn(98L);
        when(exchangeRepository.findRecord(98L, FAMILY)).thenReturn(Optional.of(
                new ExchangeRow(98L, FAMILY, STUDENT, 6L, 10, 0, null, null, STUDENT, LocalDateTime.now())));

        exchangeService.exchange(6L, STUDENT, FAMILY);

        verify(pointsService).adjust(eq(FAMILY), eq(STUDENT), eq(PointsChangeType.GOODS_EXCHANGE), eq(-10),
                eq("GOODS"), eq(6L), any(), eq(STUDENT));
        verify(goodsRepository, never()).deductStock(anyLong(), anyInt());
    }
}
