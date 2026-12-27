package com.studenttimemanage.common.context;

import java.util.UUID;

/**
 * 登录上下文，绑定在当前请求线程。由鉴权过滤器写入，请求结束后清除，避免线程复用串号。
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static Long currentUserId() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.userId();
    }

    public static String currentTraceId() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.traceId();
    }

    public static String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 已登录用户快照。
     *
     * @param userId       用户 id
     * @param familyId     所属家庭 id，未加入家庭可为空
     * @param role         成员角色：PRIMARY_PARENT / GUARDIAN_PARENT / CHILD
     * @param identityType 身份类型：WECHAT_MINIPROGRAM / APP_ANDROID / APP_IOS
     * @param traceId      本次请求追踪号
     */
    public record LoginUser(Long userId, Long familyId, String role, String identityType, String traceId) {
    }
}
