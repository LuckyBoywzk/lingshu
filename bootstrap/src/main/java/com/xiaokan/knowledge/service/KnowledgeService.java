package com.xiaokan.knowledge.service;

import com.xiaokan.knowledge.controller.request.CreateKnowledgeRequest;
import com.xiaokan.knowledge.controller.request.UpdateKnowledgeRequest;
import com.xiaokan.knowledge.controller.vo.KnowledgeVO;

public interface KnowledgeService {

    /**
     * 创建知识库
     *
     * @param request 创建知识库请求
     * @return 知识库 ID
     */
    String create(CreateKnowledgeRequest request);

    /**
     * 获取知识库信息
     *
     * @param id 知识库 ID
     * @return 知识库信息
     */
    KnowledgeVO getInfo(String id);

    /**
     * 更新知识库名称
     *
     * @param id 知识库 ID
     * @param request 更新知识库请求
     */
    void rename(String id, UpdateKnowledgeRequest request);

    /**
     * 删除知识库
     *
     * @param id 知识库 ID
     */
    void delete(String id);
}
