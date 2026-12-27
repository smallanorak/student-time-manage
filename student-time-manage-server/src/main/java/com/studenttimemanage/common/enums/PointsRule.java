package com.studenttimemanage.common.enums;

/** 积分规则：0-按时全额，1-超时打折，2-超时不计。 */
public final class PointsRule {

    public static final int FULL = 0;
    public static final int OVERTIME_DISCOUNT = 1;
    public static final int OVERTIME_NONE = 2;

    private PointsRule() {
    }
}
