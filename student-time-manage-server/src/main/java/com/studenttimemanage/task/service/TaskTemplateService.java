package com.studenttimemanage.task.service;

import com.studenttimemanage.common.enums.CycleType;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.enums.PointsRule;
import com.studenttimemanage.common.enums.TemplateStatus;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.task.repository.TaskRepository;
import com.studenttimemanage.task.repository.TaskRepository.TemplateRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 任务模板：校验、CRUD、启停。模板归属孩子与家庭；仅家长可写。
 */
@Service
public class TaskTemplateService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final Set<Integer> REMINDER_INTERVALS = Set.of(5, 10, 15);

    private final TaskRepository taskRepository;
    private final FamilyRepository familyRepository;

    public TaskTemplateService(TaskRepository taskRepository, FamilyRepository familyRepository) {
        this.taskRepository = taskRepository;
        this.familyRepository = familyRepository;
    }

    @Transactional
    public TemplateRow create(TemplateRequest req, long operatorId, long familyId) {
        requireParent(familyId, operatorId);
        assertStudentInFamily(familyId, req.studentId());
        validate(req);

        TemplateRow row = new TemplateRow(
                null, familyId, req.studentId(), operatorId, req.name().trim(), trim(req.taskDesc()),
                req.cycleType(), req.cycleValue(), LocalTime.parse(req.startTime()), LocalTime.parse(req.endTime()),
                req.pointsRule(), req.pointsValue(), req.overtimePoints(), req.reminderInterval(),
                TemplateStatus.ENABLED);
        long id = taskRepository.insertTemplate(row);
        return taskRepository.findTemplate(id, familyId).orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
    }

    @Transactional
    public TemplateRow update(long templateId, TemplateRequest req, long operatorId, long familyId) {
        requireParent(familyId, operatorId);
        assertStudentInFamily(familyId, req.studentId());
        TemplateRow existing = taskRepository.findTemplate(templateId, familyId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "模板不存在"));
        validate(req);

        TemplateRow row = new TemplateRow(
                existing.id(), familyId, req.studentId(), existing.creatorId(), req.name().trim(), trim(req.taskDesc()),
                req.cycleType(), req.cycleValue(), LocalTime.parse(req.startTime()), LocalTime.parse(req.endTime()),
                req.pointsRule(), req.pointsValue(), req.overtimePoints(), req.reminderInterval(), existing.status());
        taskRepository.updateTemplate(row);
        return taskRepository.findTemplate(templateId, familyId).orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
    }

    public List<TemplateRow> list(long familyId, long operatorId, Long studentId) {
        requireActiveMember(familyId, operatorId);
        return taskRepository.listTemplates(familyId, studentId);
    }

    @Transactional
    public void changeStatus(long templateId, long operatorId, long familyId, int status) {
        requireParent(familyId, operatorId);
        if (status != TemplateStatus.ENABLED && status != TemplateStatus.DISABLED) {
            throw new BizException(ErrorCode.PARAM_INVALID, "模板状态不合法");
        }
        taskRepository.findTemplate(templateId, familyId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "模板不存在"));
        taskRepository.updateTemplateStatus(templateId, familyId, status);
    }

    private void validate(TemplateRequest req) {
        if (req.name() == null || req.name().isBlank() || req.name().trim().length() > 100) {
            throw new BizException(ErrorCode.PARAM_INVALID, "任务名称必填且不超过 100 字");
        }
        if (req.taskDesc() != null && req.taskDesc().length() > 255) {
            throw new BizException(ErrorCode.PARAM_INVALID, "描述不超过 255 字");
        }
        if (req.pointsValue() < 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "积分不可为负");
        }
        if (req.pointsRule() == PointsRule.OVERTIME_DISCOUNT
                && (req.overtimePoints() == null || req.overtimePoints() < 0)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "打折规则需填写非负超时积分");
        }
        if (req.reminderInterval() == null || !REMINDER_INTERVALS.contains(req.reminderInterval())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "提醒间隔须为 5/10/15 分钟");
        }
        LocalTime start;
        LocalTime end;
        try {
            start = LocalTime.parse(req.startTime());
            end = LocalTime.parse(req.endTime());
        } catch (DateTimeParseException ex) {
            throw new BizException(ErrorCode.PARAM_INVALID, "时段格式不合法");
        }
        if (!end.isAfter(start)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "结束时间须晚于开始时间");
        }
        validateCycle(req.cycleType(), req.cycleValue());
    }

    private void validateCycle(int cycleType, String cycleValue) {
        if (cycleType == CycleType.SINGLE) {
            parseDate(cycleValue);
        } else if (cycleType == CycleType.WEEKLY) {
            Set<Integer> days = parseWeekly(cycleValue);
            if (days.isEmpty()) {
                throw new BizException(ErrorCode.PARAM_INVALID, "每周指定天数不能为空");
            }
        } else if (cycleType == CycleType.FIXED_DATE) {
            parseDateList(cycleValue);
        } else {
            throw new BizException(ErrorCode.PARAM_INVALID, "周期类型不合法");
        }
    }

    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value == null ? "" : value.trim(), DATE_FMT);
        } catch (DateTimeParseException ex) {
            throw new BizException(ErrorCode.PARAM_INVALID, "日期格式不合法");
        }
    }

    private Set<Integer> parseWeekly(String cycleValue) {
        Set<Integer> days = new HashSet<>();
        if (cycleValue == null || cycleValue.isBlank()) {
            return days;
        }
        for (String part : cycleValue.split(",")) {
            String v = part.trim();
            try {
                int d = Integer.parseInt(v);
                if (d < 1 || d > 7) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "星期取值须在 1-7");
                }
                days.add(d);
            } catch (NumberFormatException ex) {
                throw new BizException(ErrorCode.PARAM_INVALID, "星期取值须为 1-7");
            }
        }
        return days;
    }

    private List<LocalDate> parseDateList(String cycleValue) {
        List<LocalDate> dates = new ArrayList<>();
        if (cycleValue == null || cycleValue.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "固定日期不能为空");
        }
        for (String part : cycleValue.split(",")) {
            dates.add(parseDate(part));
        }
        return dates;
    }

    private void requireParent(long familyId, long operatorId) {
        MemberRow member = requireActiveMember(familyId, operatorId);
        if (member.role() == MemberRole.CHILD) {
            throw new BizException(ErrorCode.FORBIDDEN, "孩子无该操作权限");
        }
    }

    private MemberRow requireActiveMember(long familyId, long operatorId) {
        MemberRow member = familyRepository.findMember(familyId, operatorId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN));
        if (member.status() != MemberStatus.ACTIVE) {
            throw new BizException(ErrorCode.FORBIDDEN, "待确认成员无该操作权限");
        }
        return member;
    }

    private void assertStudentInFamily(long familyId, long studentId) {
        familyRepository.findMember(familyId, studentId)
                .filter(m -> m.role() == MemberRole.CHILD && m.status() == MemberStatus.ACTIVE)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "孩子不属于该家庭"));
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    public record TemplateRequest(Long studentId, String name, String taskDesc, Integer cycleType, String cycleValue,
                                  String startTime, String endTime, Integer pointsRule, Integer pointsValue,
                                  Integer overtimePoints, Integer reminderInterval) {
    }
}
