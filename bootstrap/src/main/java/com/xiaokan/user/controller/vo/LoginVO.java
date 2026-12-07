package com.xiaokan.user.controller.vo;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LoginVO {

    /**
     * 用户名
     */
    private String username;

    /**
     * token
     */
    private String token;

    /**
     * 头像
     */
    private String avatar;
}
