package com.xiaokan.rag.controller;

import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.rag.controller.vo.AgentPromptVO;
import com.xiaokan.rag.service.AgentPromptService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 智能体提示词控制器
 */
@RestController
@RequiredArgsConstructor
public class AgentPromptController {

    private final AgentPromptService agentPromptService;

    /**
     * 智能体列表
     */
    @GetMapping("/agent/prompt/list")
    public Result<List<AgentPromptVO>> promptList() {
        return Results.success(agentPromptService.list());
    }

    /**
     * 智能体详情
     */
    @GetMapping("/agent/prompt/{id}")
    public Result<AgentPromptVO> getInfo(@PathVariable String id) {
        return Results.success(agentPromptService.getInfo(id));
    }
}
