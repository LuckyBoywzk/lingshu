package com.xiaokan.user.controller.request;

import lombok.Data;

@Data
public class UpdateUserRequest {

    private String password;

    private String role;

    private String avatar;
}
