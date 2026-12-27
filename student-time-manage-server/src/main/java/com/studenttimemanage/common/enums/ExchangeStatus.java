package com.studenttimemanage.common.enums;

/** 兑换记录状态：0-待发放，1-已发放，2-已取消。 */
public final class ExchangeStatus {

    public static final int PENDING = 0;
    public static final int DELIVERED = 1;
    public static final int CANCELLED = 2;

    private ExchangeStatus() {
    }
}
