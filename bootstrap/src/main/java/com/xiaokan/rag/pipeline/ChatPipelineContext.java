package com.xiaokan.rag.pipeline;

import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.rag.dao.entity.ConversationDO;
import com.xiaokan.rag.sse.ChatSseSender;
import com.xiaokan.rag.task.GenerationTask;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 一次 chat 请求的管道上下文：请求级固定参数 + 各阶段中间产物。
 * 阶段之间零直接依赖，统一通过上下文读写中间产物（记忆、改写结果、意图、检索块等）。
 *
 * @Builder 放在请求级固定参数构造器上：builder 只暴露这 6 个入口字段，
 * 中间产物字段不进 builder，仍由各阶段通过 setter 写入。
 */
@Getter
public class ChatPipelineContext {

    // ==================== 请求级固定参数（管道入口写入，全程只读） ====================

    private final ConversationDO conversation;

    /**
     * 是否为新会话的第一条消息（只有此时才生成 LLM 标题）
     */
    private final boolean newConversation;

    /**
     * 用户消息 ID（落库后生成，记忆加载时排除当前消息用）
     */
    private final String messageId;

    /**
     * 用户原始输入
     */
    private final String userMessage;

    /**
     * 是否开启思考模式
     */
    private final Boolean isThinking;

    private final ChatSseSender sender;

    /**
     * 请求级固定参数构造器：仅这 6 个字段进入 builder
     */
    @Builder
    ChatPipelineContext(ConversationDO conversation, boolean newConversation,
                        String messageId, String userMessage, Boolean isThinking,
                        ChatSseSender sender) {
        this.conversation = conversation;
        this.newConversation = newConversation;
        this.messageId = messageId;
        this.userMessage = userMessage;
        this.isThinking = isThinking;
        this.sender = sender;
    }
    // ==================== 请求级设施 ====================

    /**
     * 可取消任务，由 MetaEmitStage 注册后写入；后续阶段据此感知用户取消
     */
    @Setter
    private GenerationTask task;

    /**
     * 管道提前终止标志（非异常路径，如 meta 发送失败前端已断开），编排器看到后停止后续阶段
     */
    @Setter
    private boolean terminated;

    // ==================== 各阶段中间产物（前置阶段写入，后续阶段读取） ====================

    /**
     * 对话记忆（MemoryLoadStage 产出）
     */
    @Setter
    private List<ChatMessage> memory;

    /**
     * 查询改写结果（QueryRewriteStage 产出）
     */
    @Setter
    private String rewrittenQuery;

    /**
     * 子问题分割结果（QueryRewriteStage 产出）
     */
    @Setter
    private List<String> subQuestions;

    /**
     * 意图识别结果（IntentStage 产出）
     */
    @Setter
    private String intent;

    /**
     * 组装完成的最终请求（PromptAssemblyStage 产出，LlmStreamingStage 消费）
     */
    @Setter
    private ChatRequest chatRequest;
}
