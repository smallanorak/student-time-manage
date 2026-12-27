package com.studenttimemanage.common.enums;

/** 任务周期类型：0-单次，1-每周指定天数，2-固定日期。 */
public final class CycleType {

    public static final int SINGLE = 0;
    public static final int WEEKLY = 1;
    public static final int FIXED_DATE = 2;

    private CycleType() {
    }
}
