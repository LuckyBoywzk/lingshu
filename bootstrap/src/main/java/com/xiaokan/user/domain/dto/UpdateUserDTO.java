package com.xiaokan.user.domain.dto;

import lombok.Data;

@Data
public class UpdateUserDTO {

    private String password;

    private String role;

    private String avatar;
}
