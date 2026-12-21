package com.xiaokan.knowledge.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.knowledge.controller.request.CreateKnowledgeRequest;
import com.xiaokan.knowledge.controller.request.KnowledgePageRequest;
import com.xiaokan.knowledge.controller.request.UpdateKnowledgeRequest;
import com.xiaokan.knowledge.controller.vo.KnowledgeVO;
import com.xiaokan.knowledge.service.KnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 知识库控制器
 */
@RestController
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    /**
     * 创建知识库
     */
    @PostMapping("/knowledge")
    public Result<String> createKnowledgeBase(@RequestBody CreateKnowledgeRequest request) {
        return Results.success(knowledgeService.create(request));
    }

    /**
     * 知识库列表查询
     */
    @GetMapping("/knowledge/list")
    public Result<IPage<KnowledgeVO>> listKnowledgeBases(KnowledgePageRequest request) {
        IPage<KnowledgeVO> page = knowledgeService.list(request);
        return Results.success(page);
    }

    /**
     * 查询知识库详情
     */
    @GetMapping("/knowledge/{id}")
    public Result<KnowledgeVO> getKnowledgeInfo(@PathVariable String id) {
        return Results.success(knowledgeService.getInfo(id));
    }

    /**
     * 知识库重命名
     */
    @PutMapping("/knowledge/{id}")
    public Result<Void> knowledgeRename(@PathVariable String id, @RequestBody UpdateKnowledgeRequest request) {
        knowledgeService.rename(id, request);
        return Results.success();
    }

    /**
     * 删除知识库
     */
    @DeleteMapping("/knowledge/{id}")
    public Result<Void> deleteKnowledge(@PathVariable String id) {
        knowledgeService.delete(id);
        return Results.success();
    }
}
