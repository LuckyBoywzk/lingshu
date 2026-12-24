package com.xiaokan.rag.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.rag.controller.request.CreateTermDictRequest;
import com.xiaokan.rag.controller.request.TermDictPageRequest;
import com.xiaokan.rag.controller.request.UpdateTermDictRequest;
import com.xiaokan.rag.controller.vo.TermDictVO;
import com.xiaokan.rag.service.TermDictService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 术语归一化字典控制器
 */
@RestController
@RequiredArgsConstructor
public class TermDictController {

    private final TermDictService termDictService;

    /**
     * 术语归一化字典列表
     */
    @GetMapping("/term/dict/list")
    public Result<IPage<TermDictVO>> list(TermDictPageRequest request) {
        IPage<TermDictVO> page = termDictService.list(request);
        return Results.success(page);
    }

    /**
     * 术语归一化字典详情
     */
    @GetMapping("/term/dict/{id}")
    public Result<TermDictVO> getTermDictInfo(@PathVariable String id) {
        return Results.success(termDictService.getInfo(id));
    }

    /**
     * 创建术语归一化字典
     */
    @PostMapping("/term/dict")
    public Result<Void> createTermDict(@RequestBody CreateTermDictRequest request) {
        termDictService.create(request);
        return Results.success();
    }

    /**
     * 更新术语归一化字典
     */
    @PutMapping("/term/dict/{id}")
    public Result<Void> updateTermDict(@PathVariable String id, @RequestBody UpdateTermDictRequest request) {
        termDictService.update(id, request);
        return Results.success();
    }

    /**
     * 删除术语归一化字典
     */
    @DeleteMapping("/term/dict/{id}")
    public Result<Void> deleteTermDict(@PathVariable String id) {
        termDictService.delete(id);
        return Results.success();
    }
}
