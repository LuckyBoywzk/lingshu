package com.xiaokan.common;

/**
 * 用户上下文
 */
public class UserContext {

    private static final ThreadLocal<LoginUser> USER_CONTEXT = new ThreadLocal<>();

    public static String getUserId() {
        return USER_CONTEXT.get().getUserId();
    }

    public static void set(LoginUser user) {
        USER_CONTEXT.set(user);
    }

    public static LoginUser get() {
        return USER_CONTEXT.get();
    }

    public static void remove() {
        USER_CONTEXT.remove();
    }
}
