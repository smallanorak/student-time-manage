package com.studenttimemanage.reminder.service;

import com.studenttimemanage.reminder.repository.ReminderRepository;
import com.studenttimemanage.reminder.repository.ReminderRepository.ReminderRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 提醒计划与发送。本期服务端通道仅小程序订阅消息；APNs、厂商推送为后续预留，不产生记录。
 */
@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    private static final String CHANNEL_WECHAT_SUBSCRIBE = "WECHAT_SUBSCRIBE";

    private final ReminderRepository reminderRepository;

    public ReminderService(ReminderRepository reminderRepository) {
        this.reminderRepository = reminderRepository;
    }

    /** 实例生成时按提醒间隔分钟数生成提醒计划；计划时间已过则不生成。 */
    public void scheduleForInstance(long familyId, long instanceId, long studentId, LocalDateTime startAt,
                                    Integer reminderInterval) {
        int interval = reminderInterval == null ? 5 : reminderInterval;
        LocalDateTime planTime = startAt.minusMinutes(interval);
        if (planTime.isBefore(LocalDateTime.now())) {
            return;
        }
        reminderRepository.insertPlan(familyId, instanceId, studentId, planTime, CHANNEL_WECHAT_SUBSCRIBE);
    }

    /** 实例进入终态后终止后续待发提醒。 */
    public void terminate(long instanceId) {
        reminderRepository.terminateByInstance(instanceId);
    }

    /** 定时扫描到点待发送提醒。订阅消息模板接入前，发送动作预留，不改变待发送状态。 */
    @Scheduled(cron = "${smtm.reminder.scan-cron:0 */1 * * * ?}")
    public void scanPending() {
        List<ReminderRow> pending = reminderRepository.listPending(LocalDateTime.now());
        for (ReminderRow reminder : pending) {
            try {
                sendReminder(reminder);
            } catch (Exception e) {
                log.warn("提醒发送失败 instance={}, err={}", reminder.instanceId(), e.getMessage());
                reminderRepository.markFailed(reminder.id());
            }
        }
    }

    /** 订阅消息发送预留：待小程序订阅模板与 openid 绑定后接入。 */
    private void sendReminder(ReminderRow reminder) {
        // 本期不产生真实外呼；通道接入后在此调用小程序订阅消息接口。
    }
}
