package com.xiaokan.user.domain.dto;

import cn.hutool.db.Page;
import lombok.Data;

@Data
public class UserPageDTO extends Page {
    private String keyword;
}
