package com.xiaokan.knowledge.controller.request;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

@Data
public class KnowledgePageRequest extends Page {

    /**
     * 搜索关键词
     */
    private String keyword;
}
