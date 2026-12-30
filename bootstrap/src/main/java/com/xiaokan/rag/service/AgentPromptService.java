package com.xiaokan.rag.service;

import com.xiaokan.rag.controller.vo.AgentPromptVO;
import com.xiaokan.rag.enums.AgentPromptType;

import java.util.List;

public interface AgentPromptService {
    /**
     * 获取提示词列表
     *
     * @return 响应内容
     */
    List<AgentPromptVO> list();

    /**
     * 获取提示词详情
     *
     * @param id 提示词id
     * @return 响应内容
     */
    AgentPromptVO getInfo(String id);

    /**
     * 加载系统提示词
     *
     * @param agentPromptType 提示词类型
     * @return 提示词
     */
    String load(AgentPromptType agentPromptType);
}
