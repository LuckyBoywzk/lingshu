package com.xiaokan.user.domain.dto;

import lombok.Data;

@Data
public class AddUserDTO {

    private String username;

    private String password;

    private String role;

    private String avatar;
}
