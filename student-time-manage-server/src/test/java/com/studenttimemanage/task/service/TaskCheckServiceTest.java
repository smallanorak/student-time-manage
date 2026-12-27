package com.studenttimemanage.task.service;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.enums.InstanceStatus;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.enums.PointsChangeType;
import com.studenttimemanage.common.enums.PointsRule;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.points.service.PointsService;
import com.studenttimemanage.task.repository.TaskRepository;
import com.studenttimemanage.task.repository.TaskRepository.InstanceView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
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
class TaskCheckServiceTest {

    @Mock
    TaskRepository taskRepository;
    @Mock
    FamilyRepository familyRepository;
    @Mock
    PointsService pointsService;
    @Mock
    com.studenttimemanage.reward.service.GoalService goalService;
    @Mock
    com.studenttimemanage.reminder.service.ReminderService reminderService;
    @Mock
    com.studenttimemanage.family.service.AuditService auditService;
    @InjectMocks
    TaskCheckService checkService;

    private static final long FAMILY = 10L;
    private static final long PARENT = 30L;
    private static final long STUDENT = 20L;

    @BeforeEach
    void setUp() {
        UserContext.set(new UserContext.LoginUser(PARENT, FAMILY, String.valueOf(MemberRole.PRIMARY_PARENT),
                "APP_ANDROID", "trace"));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private InstanceView instance(int status, int pointsRule, int pointsValue, int overtime, Integer overtimePoints) {
        return new InstanceView(1L, FAMILY, 5L, STUDENT, "早读", "desc", LocalDate.now(),
                LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1),
                status, pointsRule, pointsValue, null, null, null, null, null, overtime, 0, overtimePoints);
    }

    private MemberRow parent() {
        return new MemberRow(1L, FAMILY, PARENT, MemberRole.PRIMARY_PARENT, "爸", MemberStatus.ACTIVE);
    }

    @Test
    void reviewPassOnTimeFullRuleCreditsFullPoints() {
        when(taskRepository.findInstance(1L, FAMILY))
                .thenReturn(Optional.of(instance(InstanceStatus.REVIEWING, PointsRule.FULL, 10, 0, null)));
        when(familyRepository.findMember(FAMILY, PARENT)).thenReturn(Optional.of(parent()));

        checkService.review(1L, true, null);

        verify(pointsService).adjust(eq(FAMILY), eq(STUDENT), eq(PointsChangeType.TASK_COMPLETE), eq(10),
                eq("TASK_INSTANCE"), eq(1L), any(), eq(PARENT));
        verify(taskRepository).updateReview(eq(1L), eq(InstanceStatus.DONE), eq(PARENT), any(), eq(null), eq(10));
    }

    @Test
    void reviewRejectedDoesNotCredit() {
        when(taskRepository.findInstance(1L, FAMILY))
                .thenReturn(Optional.of(instance(InstanceStatus.REVIEWING, PointsRule.FULL, 10, 0, null)));
        when(familyRepository.findMember(FAMILY, PARENT)).thenReturn(Optional.of(parent()));

        checkService.review(1L, false, "不达标");

        verify(pointsService, never()).adjust(anyLong(), anyLong(), anyInt(), anyInt(), any(), any(), any(), any());
        verify(taskRepository).updateReview(eq(1L), eq(InstanceStatus.REJECTED), eq(PARENT), any(), eq("不达标"), eq(0));
    }

    @Test
    void reviewPassOvertimeDiscountUsesOvertimePoints() {
        when(taskRepository.findInstance(1L, FAMILY))
                .thenReturn(Optional.of(instance(InstanceStatus.REVIEWING, PointsRule.OVERTIME_DISCOUNT, 10, 1, 4)));
        when(familyRepository.findMember(FAMILY, PARENT)).thenReturn(Optional.of(parent()));

        checkService.review(1L, true, null);

        ArgumentCaptor<Integer> points = ArgumentCaptor.forClass(Integer.class);
        verify(pointsService).adjust(eq(FAMILY), eq(STUDENT), eq(PointsChangeType.TASK_OVERTIME), points.capture(),
                eq("TASK_INSTANCE"), eq(1L), any(), eq(PARENT));
        assertEquals(4, points.getValue());
    }

    @Test
    void reviewPassOvertimeNoneRuleCreditsZero() {
        when(taskRepository.findInstance(1L, FAMILY))
                .thenReturn(Optional.of(instance(InstanceStatus.REVIEWING, PointsRule.OVERTIME_NONE, 10, 1, null)));
        when(familyRepository.findMember(FAMILY, PARENT)).thenReturn(Optional.of(parent()));

        checkService.review(1L, true, null);

        verify(pointsService, never()).adjust(anyLong(), anyLong(), anyInt(), anyInt(), any(), any(), any(), any());
        verify(taskRepository).updateReview(eq(1L), eq(InstanceStatus.DONE), eq(PARENT), any(), eq(null), eq(0));
    }

    @Test
    void checkInBeforeStartTimeRejected() {
        InstanceView early = new InstanceView(1L, FAMILY, 5L, STUDENT, "早读", null, LocalDate.now(),
                LocalDateTime.now().plusHours(1), LocalDateTime.now().plusHours(2),
                InstanceStatus.NOT_STARTED, PointsRule.FULL, 10, null, null, null, null, null, 0, 0, null);
        when(taskRepository.findInstance(1L, FAMILY)).thenReturn(Optional.of(early));
        UserContext.set(new UserContext.LoginUser(STUDENT, FAMILY, String.valueOf(MemberRole.CHILD),
                "APP_ANDROID", "trace"));
        when(familyRepository.findMember(FAMILY, STUDENT))
                .thenReturn(Optional.of(new MemberRow(2L, FAMILY, STUDENT, MemberRole.CHILD, "孩", MemberStatus.ACTIVE)));

        assertThrows(BizException.class, () -> checkService.checkIn(1L, null, null));
        verify(taskRepository, never()).updateCheckIn(anyLong(), any(), any(), any());
    }
}
