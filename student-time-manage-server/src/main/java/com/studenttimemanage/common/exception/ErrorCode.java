package com.studenttimemanage.common.exception;

/**
 * 全局错误码。分段：1xxx 鉴权与权限，2xxx 参数，3xxx 业务约束，4xxx 系统异常。
 * 成功统一为 0。
 */
public enum ErrorCode {

    OK(0, "成功"),

    UNAUTHORIZED(1001, "未登录或登录已过期"),
    AUTH_FAILED(1002, "认证失败"),
    FORBIDDEN(1003, "无权限执行该操作"),

    PARAM_INVALID(2001, "参数校验失败"),

    INVITE_CODE_INVALID(3001, "加入码无效或已过期"),
    POINTS_NOT_ENOUGH(3002, "积分不足"),
    STOCK_NOT_ENOUGH(3003, "库存不足"),

    SYSTEM_ERROR(4001, "系统异常，请稍后重试");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int code() {
        return code;
    }

    public String message() {
        return message;
    }
}
