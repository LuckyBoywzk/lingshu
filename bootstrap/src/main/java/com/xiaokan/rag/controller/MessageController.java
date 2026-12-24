package com.xiaokan.rag.controller;

import com.xiaokan.error.ClientException;
import com.xiaokan.error.BaseErrorCode;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.common.UserContext;
import com.xiaokan.rag.controller.vo.MessageVO;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.dao.entity.MessageDO;
import com.xiaokan.rag.service.ConversationService;
import com.xiaokan.rag.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 消息控制器（聊天历史、点赞点踩）
 */
@RestController
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;
    private final ConversationService conversationService;

    /**
     * 会话聊天历史，按创建时间正序
     */
    @GetMapping("/message/list")
    public Result<List<MessageVO>> list(@RequestParam String conversationId) {
        // 校验会话存在且归属当前登录用户（防越权查看别人的聊天记录）
        checkOwnership(conversationId);

        List<MessageDO> messages = messageService.listByConversation(conversationId);
        Map<String, Integer> feedbackMap = messageService.getFeedbackMap(
                messages.stream().map(MessageDO::getId).collect(Collectors.toSet()));

        List<MessageVO> vos = messages.stream()
                .map(messageDO -> MessageVO.builder()
                        .id(messageDO.getId())
                        .role(messageDO.getRole())
                        .content(messageDO.getContent())
                        .reasoningContent(messageDO.getReasoningContent())
                        .reasoningTime(messageDO.getReasoningTime())
                        .finishReason(messageDO.getFinishReason())
                        .feedback(feedbackMap.get(messageDO.getId()))
                        .createTime(messageDO.getCreateTime())
                        .build()
                )
                .collect(Collectors.toList());
        return Results.success(vos);
    }

    /**
     * 消息点赞/取消点赞（再点一次取消，赞踩互斥自动切换）
     */
    @PostMapping("/message/{id}/like")
    public Result<Void> like(@PathVariable String id) {
        messageService.like(id);
        return Results.success();
    }

    /**
     * 消息点踩/取消点踩（再点一次取消，赞踩互斥自动切换）
     */
    @PostMapping("/message/{id}/dislike")
    public Result<Void> dislike(@PathVariable String id) {
        messageService.dislike(id);
        return Results.success();
    }

    /**
     * 校验会话存在且归属当前登录用户
     */
    private void checkOwnership(String conversationId) {
        ConversationDO conversation = conversationService.get(conversationId);
        if (conversation == null) {
            throw new ClientException("会话不存在");
        }
        if (!UserContext.getUserId().equals(conversation.getUserId())) {
            throw new ClientException("无权访问该会话", BaseErrorCode.NO_PERMISSION);
        }
    }
}
