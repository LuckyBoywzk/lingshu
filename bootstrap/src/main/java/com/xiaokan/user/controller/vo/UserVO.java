package com.xiaokan.user.controller.vo;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserVO {

    private String username;

    private String role;

    private String avatar;
}
