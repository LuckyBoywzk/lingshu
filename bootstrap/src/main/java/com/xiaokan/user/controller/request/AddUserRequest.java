package com.xiaokan.user.controller.request;

import lombok.Data;

@Data
public class AddUserRequest {

    private String username;

    private String password;

    private String role;

    private String avatar;
}
