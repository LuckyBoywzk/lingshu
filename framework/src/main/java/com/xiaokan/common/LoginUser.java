package com.xiaokan.common;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LoginUser {

    /**
     * 用户 ID
     */
    private String userId;

    /**
     * 用户名
     */
    private String username;
}
