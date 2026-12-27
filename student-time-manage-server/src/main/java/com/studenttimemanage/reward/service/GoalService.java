package com.studenttimemanage.reward.service;

import com.studenttimemanage.common.enums.GoalStatus;
import com.studenttimemanage.common.enums.GoalType;
import com.studenttimemanage.common.enums.InstanceStatus;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.enums.PointsChangeType;
import com.studenttimemanage.common.enums.RewardType;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.family.service.AuditService;
import com.studenttimemanage.points.service.PointsService;
import com.studenttimemanage.reward.repository.ExchangeRepository;
import com.studenttimemanage.reward.repository.GoalRepository;
import com.studenttimemanage.reward.repository.GoalRepository.GoalRow;
import com.studenttimemanage.reward.repository.GoodsRepository;
import com.studenttimemanage.reward.repository.GoodsRepository.GoodsRow;
import com.studenttimemanage.task.repository.TaskRepository;
import com.studenttimemanage.task.repository.TaskRepository.InstanceView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 奖励目标：进度计算、达成判定、兑现发放与冲正回退。 */
@Service
public class GoalService {

    private final GoalRepository goalRepository;
    private final TaskRepository taskRepository;
    private final GoodsRepository goodsRepository;
    private final ExchangeRepository exchangeRepository;
    private final FamilyRepository familyRepository;
    private final PointsService pointsService;
    private final AuditService auditService;

    public GoalService(GoalRepository goalRepository, TaskRepository taskRepository, GoodsRepository goodsRepository,
                       ExchangeRepository exchangeRepository, FamilyRepository familyRepository,
                       PointsService pointsService, AuditService auditService) {
        this.goalRepository = goalRepository;
        this.taskRepository = taskRepository;
        this.goodsRepository = goodsRepository;
        this.exchangeRepository = exchangeRepository;
        this.familyRepository = familyRepository;
        this.pointsService = pointsService;
        this.auditService = auditService;
    }

    public List<GoalView> list(long familyId, long operatorId, long studentId) {
        MemberRow me = assertActiveMember(familyId, operatorId);
        assertVisibleStudent(me, familyId, studentId);
        return goalRepository.listGoals(familyId, studentId).stream()
                .map(this::view)
                .toList();
    }

    @Transactional
    public GoalRow create(GoalRequest req, long operatorId, long familyId) {
        assertParent(familyId, operatorId);
        validate(req);
        assertStudentInFamily(familyId, req.studentId());
        long id = goalRepository.insertGoal(new GoalRow(null, familyId, req.studentId(), operatorId, req.goalName(),
                req.goalType(), req.targetValue(), req.windowType(), req.rewardType(), req.rewardPoints(),
                req.rewardGoodsId(), GoalStatus.NOT_ACHIEVED, null, null));
        recalcForStudent(familyId, req.studentId());
        return goalRepository.findGoal(id, familyId).orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
    }

    @Transactional
    public GoalRow update(long id, GoalRequest req, long operatorId, long familyId) {
        assertParent(familyId, operatorId);
        GoalRow existing = goalRepository.findGoal(id, familyId)
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "目标不存在"));
        validate(req);
        assertStudentInFamily(familyId, req.studentId());
        goalRepository.updateGoal(new GoalRow(id, familyId, existing.studentId(), existing.creatorId(), req.goalName(),
                req.goalType(), req.targetValue(), req.windowType(), req.rewardType(), req.rewardPoints(),
                req.rewardGoodsId(), existing.status(), existing.achieveTime(), existing.fulfillTime()));
        recalcForStudent(familyId, existing.studentId());
        return goalRepository.findGoal(id, familyId).orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
    }

    @Transactional
    public void cancel(long id, long operatorId, long familyId) {
        assertParent(familyId, operatorId);
        goalRepository.findGoal(id, familyId).orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "目标不存在"));
        goalRepository.cancelGoal(id);
    }

    /** 家长兑现：发积分或转商品待发放；已达成待兑现才可兑现，防重复。 */
    @Transactional
    public void fulfill(long id, long operatorId, long familyId) {
        assertParent(familyId, operatorId);
        GoalRow goal = goalRepository.findGoal(id, familyId)
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "目标不存在"));
        if (goal.status() != GoalStatus.ACHIEVED) {
            throw new BizException(ErrorCode.PARAM_INVALID, "仅已达成待兑现目标可兑现");
        }

        if (goal.rewardType() == RewardType.POINTS) {
            pointsService.adjust(familyId, goal.studentId(), PointsChangeType.GOAL_REWARD, goal.rewardPoints(),
                    "GOAL", id, goal.goalName(), operatorId);
        } else {
            GoodsRow goods = goodsRepository.findGoods(goal.rewardGoodsId(), familyId)
                    .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "奖励商品不存在"));
            exchangeRepository.insertRecord(familyId, goal.studentId(), goods.id(), 0, operatorId);
        }
        goalRepository.markFulfilled(id, LocalDateTime.now());
        auditService.record(familyId, operatorId, "GOAL_FULFILL", "GOAL", id, goal.goalName());
    }

    /** 审核完成/驳回后重算该孩子全部目标：达成置已达成；已达成跌破则回退未达成。 */
    @Transactional
    public void recalcForStudent(long familyId, long studentId) {
        List<GoalRow> goals = goalRepository.listGoals(familyId, studentId);
        for (GoalRow goal : goals) {
            if (goal.status() == GoalStatus.FULFILLED || goal.status() == GoalStatus.CANCELLED) {
                continue;
            }
            int progress = progress(goal);
            boolean achieved = progress >= goal.targetValue();
            if (achieved && goal.status() == GoalStatus.NOT_ACHIEVED) {
                goalRepository.markAchieved(goal.id(), LocalDateTime.now());
            } else if (!achieved && goal.status() == GoalStatus.ACHIEVED) {
                goalRepository.rollbackNotAchieved(goal.id());
            }
        }
    }

    private int progress(GoalRow goal) {
        return switch (goal.goalType()) {
            case GoalType.STREAK -> streak(goal.familyId(), goal.studentId());
            case GoalType.COMPLETION_RATE -> completionRate(goal.familyId(), goal.studentId());
            case GoalType.NO_OVERTIME -> noOvertimeCount(goal.familyId(), goal.studentId());
            default -> 0;
        };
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

    private int completionRate(long familyId, long studentId) {
        LocalDate from = LocalDate.now().minusDays(6);
        List<InstanceView> instances = taskRepository.listInstances(familyId, studentId, from, LocalDate.now());
        int denominator = 0;
        int done = 0;
        for (InstanceView t : instances) {
            if (t.status() == InstanceStatus.LEAVE || t.status() == InstanceStatus.SKIP
                    || t.status() == InstanceStatus.CANCELLED) {
                continue;
            }
            denominator++;
            if (t.status() == InstanceStatus.DONE) {
                done++;
            }
        }
        if (denominator == 0) {
            return 0;
        }
        return (int) Math.round(done * 100.0 / denominator);
    }

    private int noOvertimeCount(long familyId, long studentId) {
        LocalDate from = LocalDate.now().minusYears(1);
        List<InstanceView> instances = taskRepository.listInstances(familyId, studentId, from, LocalDate.now());
        return (int) instances.stream()
                .filter(t -> t.status() == InstanceStatus.DONE && t.isOvertime() == 0)
                .count();
    }

    private void validate(GoalRequest req) {
        if (req.goalName() == null || req.goalName().isBlank() || req.goalName().length() > 100) {
            throw new BizException(ErrorCode.PARAM_INVALID, "目标名称需为 1-100 字");
        }
        if (req.targetValue() <= 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "目标值须为正整数");
        }
        if (req.goalType() < 0 || req.goalType() > 2) {
            throw new BizException(ErrorCode.PARAM_INVALID, "目标类型非法");
        }
        if (req.rewardType() == RewardType.POINTS && (req.rewardPoints() == null || req.rewardPoints() <= 0)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "积分奖励须为正整数");
        }
        if (req.rewardType() == RewardType.GOODS && req.rewardGoodsId() == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品奖励须选择商品");
        }
    }

    private void assertStudentInFamily(long familyId, Long studentId) {
        if (studentId == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "目标归属孩子不能为空");
        }
        familyRepository.findMember(familyId, studentId)
                .filter(m -> m.role() == MemberRole.CHILD && m.status() == MemberStatus.ACTIVE)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "孩子不属于该家庭"));
    }

    private void assertParent(long familyId, long operatorId) {
        MemberRow member = assertActiveMember(familyId, operatorId);
        if (member.role() != MemberRole.PRIMARY_PARENT && member.role() != MemberRole.GUARDIAN_PARENT) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅家长可维护目标");
        }
    }

    private void assertVisibleStudent(MemberRow me, long familyId, long studentId) {
        if (me.role() == MemberRole.CHILD) {
            if (studentId != me.userId()) {
                throw new BizException(ErrorCode.FORBIDDEN, "仅可查看本人目标");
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

    /** 按最新数据计算进度并包装为视图，供创建/更新后返回。 */
    public GoalView view(GoalRow row) {
        return new GoalView(row, progress(row));
    }

    public record GoalRequest(Long studentId, String goalName, int goalType, int targetValue, Integer windowType,
                              int rewardType, Integer rewardPoints, Long rewardGoodsId) {
    }

    public record GoalView(GoalRow goal, int progress) {
    }
}
