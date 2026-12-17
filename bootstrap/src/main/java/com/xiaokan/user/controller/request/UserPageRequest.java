package com.xiaokan.user.controller.request;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

@Data
public class UserPageRequest extends Page {
    private String keyword;
}
