package com.xiaokan.knowledge.controller.request;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaokan.knowledge.dao.entity.DocumentDO;
import lombok.Data;

@Data
public class DocumentPageRequest extends Page<DocumentDO> {
    private String keyword;
}
