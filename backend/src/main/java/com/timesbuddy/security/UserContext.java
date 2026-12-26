package com.timesbuddy.security;

/**
 * 当前登录用户上下文（由 JwtAuthFilter 写入，请求结束清理）。
 * 所有"数据归属校验"都从这里取 userId。
 */
public final class UserContext {

    private static final ThreadLocal<Long> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(Long userId) {
        HOLDER.set(userId);
    }

    public static Long get() {
        Long userId = HOLDER.get();
        if (userId == null) {
            throw new com.timesbuddy.common.BusinessException(com.timesbuddy.common.ResultCode.UNAUTHORIZED);
        }
        return userId;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
