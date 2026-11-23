package com.xiaokan.user.controller.request;

import cn.hutool.db.Page;
import lombok.Data;

@Data
public class UserPageRequest extends Page {
    private String keyword;
}
