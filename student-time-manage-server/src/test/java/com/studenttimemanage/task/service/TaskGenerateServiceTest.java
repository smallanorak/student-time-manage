package com.studenttimemanage.task.service;

import com.studenttimemanage.common.enums.CycleType;
import com.studenttimemanage.common.enums.PointsRule;
import com.studenttimemanage.common.enums.TemplateStatus;
import com.studenttimemanage.task.repository.TaskRepository;
import com.studenttimemanage.task.repository.TaskRepository.InstanceRow;
import com.studenttimemanage.task.repository.TaskRepository.TemplateRow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskGenerateServiceTest {

    @Mock
    TaskRepository taskRepository;
    @Mock
    com.studenttimemanage.reminder.service.ReminderService reminderService;
    @InjectMocks
    TaskGenerateService generateService;

    private TemplateRow weeklyTemplate() {
        return new TemplateRow(1L, 10L, 20L, 30L, "早读", "读英语", CycleType.WEEKLY, "1,3,5",
                LocalTime.of(8, 0), LocalTime.of(8, 30), PointsRule.FULL, 10, null, 5, TemplateStatus.ENABLED);
    }

    @Test
    void weeklyGeneratesOnMatchedWeekdays() {
        when(taskRepository.existsInstance(anyLong(), anyLong(), any(LocalDate.class))).thenReturn(false);
        // 2026-12-28 为周一，展开 7 天，命中周一、周三、周五
        int created = generateService.generateForTemplate(weeklyTemplate(), LocalDate.of(2026, 12, 28), 7);

        assertEquals(3, created);
        ArgumentCaptor<InstanceRow> captor = ArgumentCaptor.forClass(InstanceRow.class);
        verify(taskRepository, org.mockito.Mockito.times(3)).insertInstance(captor.capture());
        List<LocalDate> dates = captor.getAllValues().stream().map(InstanceRow::taskDate).sorted().toList();
        assertEquals(List.of(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 1)), dates);
    }

    @Test
    void existingInstanceIsSkipped() {
        when(taskRepository.existsInstance(anyLong(), anyLong(), any(LocalDate.class))).thenReturn(true);

        int created = generateService.generateForTemplate(weeklyTemplate(), LocalDate.of(2026, 12, 28), 7);

        assertEquals(0, created);
        verify(taskRepository, org.mockito.Mockito.never()).insertInstance(any());
    }

    @Test
    void singleTemplateGeneratesOnlyOnSingleDate() {
        TemplateRow single = new TemplateRow(2L, 10L, 20L, 30L, "考试", null, CycleType.SINGLE, "2027-01-05",
                LocalTime.of(9, 0), LocalTime.of(10, 0), PointsRule.FULL, 20, null, 5, TemplateStatus.ENABLED);
        when(taskRepository.existsInstance(anyLong(), anyLong(), any(LocalDate.class))).thenReturn(false);

        int created = generateService.generateForTemplate(single, LocalDate.of(2027, 1, 1), 7);

        assertEquals(1, created);
    }
}
