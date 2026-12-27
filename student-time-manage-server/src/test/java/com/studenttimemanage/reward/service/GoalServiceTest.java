package com.studenttimemanage.reward.service;

import com.studenttimemanage.common.enums.GoalStatus;
import com.studenttimemanage.common.enums.GoalType;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.enums.PointsChangeType;
import com.studenttimemanage.common.enums.RewardType;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.points.service.PointsService;
import com.studenttimemanage.reward.repository.ExchangeRepository;
import com.studenttimemanage.reward.repository.GoalRepository;
import com.studenttimemanage.reward.repository.GoalRepository.GoalRow;
import com.studenttimemanage.reward.repository.GoodsRepository;
import com.studenttimemanage.task.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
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
class GoalServiceTest {

    @Mock
    GoalRepository goalRepository;
    @Mock
    TaskRepository taskRepository;
    @Mock
    GoodsRepository goodsRepository;
    @Mock
    ExchangeRepository exchangeRepository;
    @Mock
    FamilyRepository familyRepository;
    @Mock
    PointsService pointsService;
    @Mock
    com.studenttimemanage.family.service.AuditService auditService;
    @InjectMocks
    GoalService goalService;

    private static final long FAMILY = 10L;
    private static final long PARENT = 30L;
    private static final long STUDENT = 20L;

    private MemberRow parent() {
        return new MemberRow(1L, FAMILY, PARENT, MemberRole.PRIMARY_PARENT, "爸", MemberStatus.ACTIVE);
    }

    private GoalRow goal(int status, int rewardType, Integer rewardPoints, int goalType, int target) {
        return new GoalRow(1L, FAMILY, STUDENT, PARENT, "连续打卡", goalType, target, 0, rewardType,
                rewardPoints, null, status, null, null);
    }

    @Test
    void fulfillPointsRewardCreditsGoalPoints() {
        when(familyRepository.findMember(FAMILY, PARENT)).thenReturn(Optional.of(parent()));
        when(goalRepository.findGoal(1L, FAMILY))
                .thenReturn(Optional.of(goal(GoalStatus.ACHIEVED, RewardType.POINTS, 20, GoalType.STREAK, 3)));

        goalService.fulfill(1L, PARENT, FAMILY);

        verify(pointsService).adjust(eq(FAMILY), eq(STUDENT), eq(PointsChangeType.GOAL_REWARD), eq(20),
                eq("GOAL"), eq(1L), any(), eq(PARENT));
        verify(goalRepository).markFulfilled(eq(1L), any());
    }

    @Test
    void fulfillRejectedWhenNotAchieved() {
        when(familyRepository.findMember(FAMILY, PARENT)).thenReturn(Optional.of(parent()));
        when(goalRepository.findGoal(1L, FAMILY))
                .thenReturn(Optional.of(goal(GoalStatus.NOT_ACHIEVED, RewardType.POINTS, 20, GoalType.STREAK, 3)));

        BizException ex = assertThrows(BizException.class, () -> goalService.fulfill(1L, PARENT, FAMILY));
        assertEquals(ErrorCode.PARAM_INVALID, ex.errorCode());
        verify(pointsService, never()).adjust(anyLong(), anyLong(), anyInt(), anyInt(), any(), any(), any(), any());
    }

    @Test
    void recalcMarksAchievedWhenStreakMeetsTarget() {
        GoalRow g = goal(GoalStatus.NOT_ACHIEVED, RewardType.POINTS, 20, GoalType.STREAK, 2);
        when(goalRepository.listGoals(FAMILY, STUDENT)).thenReturn(List.of(g));
        when(taskRepository.listDoneDates(FAMILY, STUDENT))
                .thenReturn(List.of(LocalDate.now().minusDays(1), LocalDate.now()));

        goalService.recalcForStudent(FAMILY, STUDENT);

        verify(goalRepository).markAchieved(eq(1L), any());
    }

    @Test
    void recalcRollsBackWhenAchievedGoalDropsBelowTarget() {
        GoalRow g = goal(GoalStatus.ACHIEVED, RewardType.POINTS, 20, GoalType.STREAK, 3);
        when(goalRepository.listGoals(FAMILY, STUDENT)).thenReturn(List.of(g));
        when(taskRepository.listDoneDates(FAMILY, STUDENT)).thenReturn(List.of());

        goalService.recalcForStudent(FAMILY, STUDENT);

        verify(goalRepository).rollbackNotAchieved(eq(1L));
    }

    @Test
    void viewComputesCurrentProgressInsteadOfZero() {
        GoalRow g = goal(GoalStatus.NOT_ACHIEVED, RewardType.POINTS, 20, GoalType.STREAK, 3);
        when(taskRepository.listDoneDates(FAMILY, STUDENT))
                .thenReturn(List.of(LocalDate.now().minusDays(1), LocalDate.now()));

        GoalService.GoalView view = goalService.view(g);

        assertEquals(2, view.progress());
    }
}
