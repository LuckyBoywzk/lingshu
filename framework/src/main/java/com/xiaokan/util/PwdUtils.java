package com.xiaokan.util;

import org.springframework.util.DigestUtils;

public class PwdUtils {

    private static final String SLAT = "lingshu";

    /**
     * 对密码进行加盐处理
     * @param password 密码
     *
     * @return 加盐处理后的密码
     */
    public static String slatPassword(String password) {
        return DigestUtils.md5DigestAsHex((SLAT + password).getBytes());
    }
}
