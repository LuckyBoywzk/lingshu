package com.xiaokan.knowledge.controller.request;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

@Data
public class ChunkPageRequest extends Page {
    private String keyword;
}
