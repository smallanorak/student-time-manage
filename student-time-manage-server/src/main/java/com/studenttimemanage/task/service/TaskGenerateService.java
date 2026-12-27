package com.studenttimemanage.task.service;

import com.studenttimemanage.common.enums.CycleType;
import com.studenttimemanage.common.enums.InstanceStatus;
import com.studenttimemanage.reminder.service.ReminderService;
import com.studenttimemanage.task.repository.TaskRepository;
import com.studenttimemanage.task.repository.TaskRepository.InstanceRow;
import com.studenttimemanage.task.repository.TaskRepository.TemplateRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 任务实例周期展开：按模板规则在日期区间内生成实例，唯一键防重；模板修改不回改已生成实例。
 */
@Service
public class TaskGenerateService {

    private static final Logger log = LoggerFactory.getLogger(TaskGenerateService.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final int UPCOMING_DAYS = 7;

    private final TaskRepository taskRepository;
    private final ReminderService reminderService;

    public TaskGenerateService(TaskRepository taskRepository, ReminderService reminderService) {
        this.taskRepository = taskRepository;
        this.reminderService = reminderService;
    }

    /** 定时任务：每日凌晨扫描启用模板，生成未来 N 天实例。 */
    @Scheduled(cron = "${smtm.task.generate-cron:0 0 3 * * ?}")
    public void generateUpcoming() {
        List<TemplateRow> templates = taskRepository.listEnabledTemplates();
        LocalDate today = LocalDate.now();
        int created = 0;
        for (TemplateRow template : templates) {
            created += generateForTemplate(template, today, UPCOMING_DAYS);
        }
        log.info("实例生成完成：模板 {} 个，新增实例 {} 条", templates.size(), created);
    }

    /** 手动补生成：指定模板在未来 days 天内展开。 */
    @Transactional
    public int generateManual(long templateId, long familyId, int days) {
        TemplateRow template = taskRepository.findTemplate(templateId, familyId)
                .orElseThrow(() -> new IllegalStateException("模板不存在"));
        return generateForTemplate(template, LocalDate.now(), Math.max(days, 1));
    }

    @Transactional
    protected int generateForTemplate(TemplateRow template, LocalDate from, int days) {
        List<LocalDate> hitDates = resolveHitDates(template, from, days);
        int created = 0;
        for (LocalDate date : hitDates) {
            if (taskRepository.existsInstance(template.id(), template.studentId(), date)) {
                continue;
            }
            LocalDateTime startAt = LocalDateTime.of(date, template.startTime());
            LocalDateTime endAt = LocalDateTime.of(date, template.endTime());
            InstanceRow instance = new InstanceRow(
                    template.familyId(), template.id(), template.studentId(), template.name(), template.taskDesc(),
                    date, startAt, endAt, InstanceStatus.NOT_STARTED, template.pointsRule(), template.pointsValue(),
                    template.overtimePoints());
            long instanceId = taskRepository.insertInstance(instance);
            reminderService.scheduleForInstance(template.familyId(), instanceId, template.studentId(), startAt,
                    template.reminderInterval());
            created++;
        }
        return created;
    }

    private List<LocalDate> resolveHitDates(TemplateRow template, LocalDate from, int days) {
        List<LocalDate> result = new ArrayList<>();
        if (template.cycleType() == CycleType.SINGLE) {
            LocalDate single = LocalDate.parse(template.cycleValue(), DATE_FMT);
            if (!single.isBefore(from) && !single.isAfter(from.plusDays(days - 1))) {
                result.add(single);
            }
            return result;
        }
        if (template.cycleType() == CycleType.WEEKLY) {
            Set<Integer> weekDays = parseWeekly(template.cycleValue());
            for (int i = 0; i < days; i++) {
                LocalDate date = from.plusDays(i);
                if (weekDays.contains(date.getDayOfWeek().getValue())) {
                    result.add(date);
                }
            }
            return result;
        }
        // 固定日期：落在区间内的日期
        Set<LocalDate> fixed = parseDateSet(template.cycleValue());
        for (int i = 0; i < days; i++) {
            LocalDate date = from.plusDays(i);
            if (fixed.contains(date)) {
                result.add(date);
            }
        }
        return result;
    }

    private Set<Integer> parseWeekly(String cycleValue) {
        Set<Integer> days = new HashSet<>();
        for (String part : cycleValue.split(",")) {
            days.add(Integer.parseInt(part.trim()));
        }
        return days;
    }

    private Set<LocalDate> parseDateSet(String cycleValue) {
        Set<LocalDate> dates = new HashSet<>();
        for (String part : cycleValue.split(",")) {
            dates.add(LocalDate.parse(part.trim(), DATE_FMT));
        }
        return dates;
    }
}
