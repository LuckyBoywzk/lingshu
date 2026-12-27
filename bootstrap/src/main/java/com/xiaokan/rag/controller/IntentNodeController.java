package com.xiaokan.rag.controller;

import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.rag.controller.request.CreateIntentTreeRequest;
import com.xiaokan.rag.controller.vo.IntentTreeVO;
import com.xiaokan.rag.service.IntentNodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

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
}
