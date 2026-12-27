package com.studenttimemanage.statistic.service;

import com.studenttimemanage.common.enums.InstanceStatus;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.points.service.PointsService;
import com.studenttimemanage.task.repository.TaskRepository;
import com.studenttimemanage.task.repository.TaskRepository.InstanceView;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 概览聚合：当日任务计数、当前积分、连续打卡天数。 */
@Service
public class StatisticService {

    private final TaskRepository taskRepository;
    private final PointsService pointsService;
    private final FamilyRepository familyRepository;

    public StatisticService(TaskRepository taskRepository, PointsService pointsService,
                            FamilyRepository familyRepository) {
        this.taskRepository = taskRepository;
        this.pointsService = pointsService;
        this.familyRepository = familyRepository;
    }

    public Overview overview(long familyId, long operatorId, long studentId) {
        MemberRow me = assertActiveMember(familyId, operatorId);
        assertVisibleStudent(me, familyId, studentId);
        LocalDate today = LocalDate.now();
        List<InstanceView> todayInstances = taskRepository.listInstances(familyId, studentId, today, today);

        int dueCount = 0;
        int doneCount = 0;
        int reviewingCount = 0;
        int overtimeCount = 0;
        for (InstanceView t : todayInstances) {
            if (t.status() == InstanceStatus.LEAVE || t.status() == InstanceStatus.SKIP
                    || t.status() == InstanceStatus.CANCELLED) {
                continue;
            }
            dueCount++;
            if (t.status() == InstanceStatus.DONE) {
                doneCount++;
            } else if (t.status() == InstanceStatus.REVIEWING) {
                reviewingCount++;
            }
            if (t.isOvertime() == 1) {
                overtimeCount++;
            }
        }

        int totalPoints = pointsService.account(familyId, operatorId, studentId).total();
        int streak = streak(familyId, studentId);
        return new Overview(dueCount, doneCount, reviewingCount, overtimeCount, totalPoints, streak);
    }

    private int streak(long familyId, long studentId) {
        Set<LocalDate> done = new HashSet<>(taskRepository.listDoneDates(familyId, studentId));
        int count = 0;
        LocalDate cursor = LocalDate.now();
        if (!done.contains(cursor)) {
            cursor = cursor.minusDays(1);
        }
        while (done.contains(cursor)) {
            count++;
            cursor = cursor.minusDays(1);
        }
        return count;
    }

    private void assertVisibleStudent(MemberRow me, long familyId, long studentId) {
        if (me.role() == MemberRole.CHILD) {
            if (studentId != me.userId()) {
                throw new BizException(ErrorCode.FORBIDDEN, "仅可查看本人概览");
            }
            return;
        }
        familyRepository.findMember(familyId, studentId)
                .filter(m -> m.status() == MemberStatus.ACTIVE)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "成员不属于该家庭"));
    }

    private MemberRow assertActiveMember(long familyId, long operatorId) {
        MemberRow member = familyRepository.findMember(familyId, operatorId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN));
        if (member.status() != MemberStatus.ACTIVE) {
            throw new BizException(ErrorCode.FORBIDDEN, "待确认成员无操作权限");
        }
        return member;
    }

    public record Overview(int dueCount, int doneCount, int reviewingCount, int overtimeCount,
                           int totalPoints, int streak) {
    }
}
