package com.studenttimemanage.common.enums;

/** 目标状态：0-未达成，1-已达成待兑现，2-已兑现，3-已取消。 */
public final class GoalStatus {

    public static final int NOT_ACHIEVED = 0;
    public static final int ACHIEVED = 1;
    public static final int FULFILLED = 2;
    public static final int CANCELLED = 3;

    private GoalStatus() {
    }
}
