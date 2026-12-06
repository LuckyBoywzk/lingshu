package com.xiaokan.rag.controller;

import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.rag.controller.request.UpdateConversationRequest;
import com.xiaokan.rag.controller.vo.ConversationVO;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.service.ConversationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 会话控制器（左侧对话栏）
 */
@RestController
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationService conversationService;

    /**
     * 当前用户的会话列表，按更新时间倒序
     */
    @GetMapping("/conversation/list")
    public Result<List<ConversationVO>> list() {
        List<ConversationDO> conversations = conversationService.listOwned();

        List<ConversationVO> collect = conversations.stream()
                .map(conversationDO -> ConversationVO.builder()
                        .id(conversationDO.getId())
                        .title(conversationDO.getTitle())
                        .status(conversationDO.getStatus())
                        .createTime(conversationDO.getCreateTime())
                        .build()
                )
                .collect(Collectors.toList());
        return Results.success(collect);
    }

    /**
     * 会话重命名
     */
    @PutMapping("/conversation/{id}")
    public Result<Void> rename(@PathVariable String id, @RequestBody UpdateConversationRequest request) {
        conversationService.rename(id, request.getTitle());
        return Results.success();
    }

    /**
     * 删除会话（逻辑删除）
     */
    @DeleteMapping("/conversation/{id}")
    public Result<Void> delete(@PathVariable String id) {
        conversationService.delete(id);
        return Results.success();
    }
}
