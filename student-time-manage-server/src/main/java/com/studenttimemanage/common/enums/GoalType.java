package com.studenttimemanage.common.enums;

/** 目标类型：0-连续打卡天数，1-完成率，2-无超时次数。 */
public final class GoalType {

    public static final int STREAK = 0;
    public static final int COMPLETION_RATE = 1;
    public static final int NO_OVERTIME = 2;

    private GoalType() {
    }
}
