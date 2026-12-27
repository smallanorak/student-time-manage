package com.studenttimemanage.common.enums;

/** 任务实例状态：0-待开始，1-待审核，2-已完成，3-已驳回，4-未完成，5-请假，6-跳过，7-已取消。 */
public final class InstanceStatus {

    public static final int NOT_STARTED = 0;
    public static final int REVIEWING = 1;
    public static final int DONE = 2;
    public static final int REJECTED = 3;
    public static final int UNFINISHED = 4;
    public static final int LEAVE = 5;
    public static final int SKIP = 6;
    public static final int CANCELLED = 7;

    private InstanceStatus() {
    }
}
