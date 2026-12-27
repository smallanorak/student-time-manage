package com.studenttimemanage.common.enums;

/** 积分变动类型：0-任务完成，1-超时完成，2-目标奖励，3-商品兑换，4-家长调整。 */
public final class PointsChangeType {

    public static final int TASK_COMPLETE = 0;
    public static final int TASK_OVERTIME = 1;
    public static final int GOAL_REWARD = 2;
    public static final int GOODS_EXCHANGE = 3;
    public static final int PARENT_ADJUST = 4;

    private PointsChangeType() {
    }
}
