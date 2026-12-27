package com.studenttimemanage.common.enums;

/** 成员关系状态：0-待确认，1-正常，2-已移除。 */
public final class MemberStatus {

    public static final int PENDING = 0;
    public static final int ACTIVE = 1;
    public static final int REMOVED = 2;

    private MemberStatus() {
    }
}
