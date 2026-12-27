package com.studenttimemanage.task.service;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.enums.InstanceStatus;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.enums.PointsChangeType;
import com.studenttimemanage.common.enums.PointsRule;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.family.service.AuditService;
import com.studenttimemanage.points.service.PointsService;
import com.studenttimemanage.reward.service.GoalService;
import com.studenttimemanage.reminder.service.ReminderService;
import com.studenttimemanage.task.repository.TaskRepository;
import com.studenttimemanage.task.repository.TaskRepository.InstanceView;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 任务打卡、审核、请假/跳过与超时标记。审核通过才入账，驳回/请假/跳过不计分。
 */
@Service
public class TaskCheckService {

    private final TaskRepository taskRepository;
    private final FamilyRepository familyRepository;
    private final PointsService pointsService;
    private final GoalService goalService;
    private final ReminderService reminderService;
    private final AuditService auditService;

    public TaskCheckService(TaskRepository taskRepository, FamilyRepository familyRepository,
                            PointsService pointsService, GoalService goalService, ReminderService reminderService,
                            AuditService auditService) {
        this.taskRepository = taskRepository;
        this.familyRepository = familyRepository;
        this.pointsService = pointsService;
        this.goalService = goalService;
        this.reminderService = reminderService;
        this.auditService = auditService;
    }

    /** 当天任务列表。 */
    public List<InstanceView> today(long studentId) {
        LocalDate today = LocalDate.now();
        return listRange(studentId, today, today);
    }

    /** 区间任务列表。 */
    public List<InstanceView> listRange(long studentId, LocalDate from, LocalDate to) {
        LoginUserContext ctx = currentContext();
        MemberRow me = assertMemberActive(ctx.familyId, ctx.userId);
        assertVisibleStudent(me, ctx.familyId, studentId);
        return taskRepository.listInstances(ctx.familyId, studentId, from, to);
    }

    private void assertVisibleStudent(MemberRow me, long familyId, long studentId) {
        if (me.role() == MemberRole.CHILD) {
            if (studentId != me.userId()) {
                throw new BizException(ErrorCode.FORBIDDEN, "仅可查看本人任务");
            }
            return;
        }
        familyRepository.findMember(familyId, studentId)
                .filter(m -> m.status() == MemberStatus.ACTIVE)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "成员不属于该家庭"));
    }

    /** 孩子本人打卡。 */
    @Transactional
    public void checkIn(long instanceId, String remark, String attachments) {
        LoginUserContext ctx = currentContext();
        InstanceView instance = load(instanceId, ctx.familyId);
        MemberRow me = assertMemberActive(ctx.familyId, ctx.userId);
        if (me.role() != MemberRole.CHILD || instance.studentId() != ctx.userId) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅任务所属孩子本人可打卡");
        }
        if (instance.status() != InstanceStatus.NOT_STARTED && instance.status() != InstanceStatus.REJECTED) {
            throw new BizException(ErrorCode.PARAM_INVALID, "当前状态不可打卡");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(instance.startAt())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "未到任务开始时间");
        }
        boolean overtime = now.isAfter(instance.endAt());
        taskRepository.updateCheckIn(instanceId, now, remark, attachments);
        if (overtime) {
            taskRepository.markOvertime(instanceId);
        }
    }

    /** 家长审核：通过计分入账，驳回退回。 */
    @Transactional
    public void review(long instanceId, boolean pass, String note) {
        LoginUserContext ctx = currentContext();
        InstanceView instance = load(instanceId, ctx.familyId);
        MemberRow me = assertMemberActive(ctx.familyId, ctx.userId);
        if (me.role() != MemberRole.PRIMARY_PARENT && me.role() != MemberRole.GUARDIAN_PARENT) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅家长可审核");
        }
        if (instance.status() != InstanceStatus.REVIEWING) {
            throw new BizException(ErrorCode.PARAM_INVALID, "仅待审核任务可审核");
        }

        if (!pass) {
            taskRepository.updateReview(instanceId, InstanceStatus.REJECTED, ctx.userId, LocalDateTime.now(), note, 0);
            goalService.recalcForStudent(ctx.familyId, instance.studentId());
            reminderService.terminate(instanceId);
            auditService.record(ctx.familyId, ctx.userId, "REVIEW_REJECT", "TASK_INSTANCE", instanceId, note);
            return;
        }

        int actualPoints = settlePoints(instance);
        int changeType = instance.isOvertime() == 1 ? PointsChangeType.TASK_OVERTIME : PointsChangeType.TASK_COMPLETE;
        if (actualPoints > 0) {
            pointsService.adjust(ctx.familyId, instance.studentId(), changeType, actualPoints,
                    "TASK_INSTANCE", instanceId, instance.taskName(), ctx.userId);
        }
        taskRepository.updateReview(instanceId, InstanceStatus.DONE, ctx.userId, LocalDateTime.now(), note, actualPoints);
        goalService.recalcForStudent(ctx.familyId, instance.studentId());
        reminderService.terminate(instanceId);
        auditService.record(ctx.familyId, ctx.userId, "REVIEW_PASS", "TASK_INSTANCE", instanceId,
                "入账积分 " + actualPoints);
    }

    /** 孩子请假：旁路状态，不计入完成率分母。 */
    @Transactional
    public void leave(long instanceId, String reason) {
        LoginUserContext ctx = currentContext();
        InstanceView instance = load(instanceId, ctx.familyId);
        MemberRow me = assertMemberActive(ctx.familyId, ctx.userId);
        if (me.role() != MemberRole.CHILD || instance.studentId() != ctx.userId) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅任务所属孩子本人可请假");
        }
        if (instance.status() != InstanceStatus.NOT_STARTED && instance.status() != InstanceStatus.REJECTED) {
            throw new BizException(ErrorCode.PARAM_INVALID, "当前状态不可请假");
        }
        taskRepository.updateStatus(instanceId, InstanceStatus.LEAVE, reason);
        reminderService.terminate(instanceId);
    }

    /** 家长跳过：旁路状态，不计分。 */
    @Transactional
    public void skip(long instanceId) {
        LoginUserContext ctx = currentContext();
        InstanceView instance = load(instanceId, ctx.familyId);
        MemberRow me = assertMemberActive(ctx.familyId, ctx.userId);
        if (me.role() != MemberRole.PRIMARY_PARENT && me.role() != MemberRole.GUARDIAN_PARENT) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅家长可跳过");
        }
        if (instance.status() != InstanceStatus.NOT_STARTED) {
            throw new BizException(ErrorCode.PARAM_INVALID, "当前状态不可跳过");
        }
        taskRepository.updateStatus(instanceId, InstanceStatus.SKIP, null);
        reminderService.terminate(instanceId);
    }

    /** 定时扫描超时未打卡实例，置超时标记。 */
    @Scheduled(cron = "${smtm.task.overtime-cron:0 */5 * * * ?}")
    public void scanOvertime() {
        LocalDateTime now = LocalDateTime.now();
        List<InstanceView> expired = taskRepository.findExpiredNotStarted(now);
        for (InstanceView instance : expired) {
            taskRepository.markOvertime(instance.id());
        }
    }

    private int settlePoints(InstanceView instance) {
        boolean overtime = instance.isOvertime() == 1;
        if (!overtime) {
            return instance.pointsValue();
        }
        switch (instance.pointsRule()) {
            case PointsRule.OVERTIME_DISCOUNT:
                return instance.overtimePoints() == null ? instance.pointsValue() : instance.overtimePoints();
            case PointsRule.OVERTIME_NONE:
                return 0;
            case PointsRule.FULL:
            default:
                return instance.pointsValue();
        }
    }

    private InstanceView load(long instanceId, long familyId) {
        return taskRepository.findInstance(instanceId, familyId)
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "任务不存在"));
    }

    private MemberRow assertMemberActive(long familyId, long userId) {
        MemberRow member = familyRepository.findMember(familyId, userId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN));
        if (member.status() != MemberStatus.ACTIVE) {
            throw new BizException(ErrorCode.FORBIDDEN, "待确认成员无操作权限");
        }
        return member;
    }

    private LoginUserContext currentContext() {
        var login = UserContext.get();
        if (login == null || login.familyId() == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return new LoginUserContext(login.userId(), login.familyId());
    }

    private record LoginUserContext(long userId, long familyId) {
    }
}
