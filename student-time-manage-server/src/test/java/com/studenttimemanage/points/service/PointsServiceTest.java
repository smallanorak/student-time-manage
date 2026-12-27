package com.studenttimemanage.points.service;

import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.points.repository.PointsRepository;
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
class PointsServiceTest {

    @Mock
    PointsRepository pointsRepository;
    @Mock
    FamilyRepository familyRepository;
    @InjectMocks
    PointsService pointsService;

    private MemberRow child(long familyId, long userId) {
        return new MemberRow(1L, familyId, userId, MemberRole.CHILD, "孩子", MemberStatus.ACTIVE);
    }

    @Test
    void creditIncreasesBalanceAndWritesDetail() {
        when(familyRepository.findMember(anyLong(), anyLong())).thenReturn(Optional.of(child(1L, 10L)));
        when(pointsRepository.sumBalance(1L, 10L)).thenReturn(0);
        when(pointsRepository.findAccount(1L, 10L)).thenReturn(Optional.empty());
        when(pointsRepository.createAccount(1L, 10L)).thenReturn(99L);

        int after = pointsService.adjust(1L, 10L, 0, 10, "TASK", 5L, "任务完成", 20L);

        assertEquals(10, after);
        verify(pointsRepository).insertDetail(eq(1L), eq(10L), eq(0), eq(10), eq(10),
                eq("TASK"), eq(5L), any(), eq(20L));
        verify(pointsRepository).updateAccountTotal(99L, 10);
    }

    @Test
    void debitRejectedWhenBalanceNotEnough() {
        when(familyRepository.findMember(anyLong(), anyLong())).thenReturn(Optional.of(child(1L, 10L)));
        when(pointsRepository.sumBalance(1L, 10L)).thenReturn(5);

        BizException ex = assertThrows(BizException.class,
                () -> pointsService.adjust(1L, 10L, 4, -10, "GOODS", 7L, "扣分", 20L));

        assertEquals(ErrorCode.POINTS_NOT_ENOUGH.code(), ex.errorCode().code());
        verify(pointsRepository, never()).insertDetail(anyLong(), anyLong(), anyInt(), anyInt(),
                anyInt(), any(), anyLong(), any(), any());
    }

    @Test
    void accountAggregatesByPeriod() {
        when(familyRepository.findMember(anyLong(), anyLong())).thenReturn(Optional.of(child(1L, 10L)));
        when(pointsRepository.sumBalance(1L, 10L)).thenReturn(30);
        when(pointsRepository.sumSince(eq(1L), eq(10L), any())).thenReturn(5, 12, 30);

        PointsService.AccountView view = pointsService.account(1L, 20L, 10L);

        assertEquals(30, view.total());
        assertEquals(5, view.today());
        assertEquals(12, view.week());
        assertEquals(30, view.month());
    }
}
