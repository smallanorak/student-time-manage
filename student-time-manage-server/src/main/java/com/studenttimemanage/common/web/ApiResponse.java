package com.studenttimemanage.common.web;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.ErrorCode;

/**
 * 统一返回体。所有 HTTP 接口（含错误分支）都返回该结构。
 */
public record ApiResponse<T>(int code, String message, T data, String traceId) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ErrorCode.OK.code(), ErrorCode.OK.message(), data, UserContext.currentTraceId());
    }

    public static ApiResponse<Void> fail(ErrorCode errorCode, String message) {
        return new ApiResponse<>(errorCode.code(), message, null, UserContext.currentTraceId());
    }
}
