package com.xiaokan.rag.service;

import com.xiaokan.rag.controller.request.CreateIntentTreeRequest;
import com.xiaokan.rag.controller.vo.IntentTreeVO;

import java.util.List;

public interface IntentNodeService {
    /**
     * 意图树查询
     */
    List<IntentTreeVO> treeList();

    /**
     * 创建意图树
     * @param request 创建意图树请求
     */
    void createIntentTree(CreateIntentTreeRequest request);
}
