package com.xiaokan.rag.controller.request;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

@Data
public class IntentNodePageRequest extends Page {
    private String keyword;
}
