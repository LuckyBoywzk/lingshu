package com.xiaokan.rag.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.rag.controller.request.CreateIntentTreeRequest;
import com.xiaokan.rag.controller.request.IntentNodePageRequest;
import com.xiaokan.rag.controller.request.UpdateIntentTreeRequest;
import com.xiaokan.rag.controller.vo.IntentNodeVO;
import com.xiaokan.rag.controller.vo.IntentTreeVO;

import java.util.List;

public interface IntentNodeService {
    /**
     * 意图树查询
     */
    List<IntentTreeVO> treeList();

    /**
     * 创建意图树
     *
     * @param request 创建意图树请求
     */
    void createIntentTree(CreateIntentTreeRequest request);

    /**
     * 更新意图树
     *
     * @param id 意图节点id
     * @param request 更新意图树请求
     */
    void updateIntentTree(String id, UpdateIntentTreeRequest request);

    /**
     * 删除意图树
     *
     * @param id 意图节点id
     */
    void deleteIntentTree(String id);

    /**
     * 意图节点列表
     *
     * @param request 意图节点分页查询请求
     * @return 意图节点分页列表
     */
    IPage<IntentNodeVO> page(IntentNodePageRequest request);
}
