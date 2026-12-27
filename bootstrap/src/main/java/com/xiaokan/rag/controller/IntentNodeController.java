package com.xiaokan.rag.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.rag.controller.request.CreateIntentTreeRequest;
import com.xiaokan.rag.controller.request.IntentNodePageRequest;
import com.xiaokan.rag.controller.request.UpdateIntentTreeRequest;
import com.xiaokan.rag.controller.vo.IntentNodeVO;
import com.xiaokan.rag.controller.vo.IntentTreeVO;
import com.xiaokan.rag.service.IntentNodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 意图节点控制器
 */
@RestController
@RequiredArgsConstructor
public class IntentNodeController {

    private final IntentNodeService intentNodeService;

    /**
     * 意图树查询
     */
    @GetMapping("/intent/tree")
    public Result<List<IntentTreeVO>> getIntentTree() {
        List<IntentTreeVO> tree = intentNodeService.treeList();
        return Results.success(tree);
    }

    /**
     * 创建意图树
     */
    @PostMapping("/intent/tree")
    public Result<Void> createIntentTree(@RequestBody CreateIntentTreeRequest request) {
        intentNodeService.createIntentTree(request);
        return Results.success();
    }

    /**
     * 更新意图树
     */
    @PutMapping("/intent/tree/{id}")
    public Result<Void> updateIntentTree(@PathVariable String id, @RequestBody UpdateIntentTreeRequest request) {
        intentNodeService.updateIntentTree(id, request);
        return Results.success();
    }

    /**
     * 删除意图树
     */
    @DeleteMapping("/intent/tree/{id}")
    public Result<Void> deleteIntentTree(@PathVariable String id) {
        intentNodeService.deleteIntentTree(id);
        return Results.success();
    }

    /**
     * 意图节点列表
     */
    @GetMapping("/intent/node/list")
    public Result<IPage<IntentNodeVO>> getIntentList(IntentNodePageRequest request) {
        IPage<IntentNodeVO> page = intentNodeService.page(request);
        return Results.success(page);
    }
}
