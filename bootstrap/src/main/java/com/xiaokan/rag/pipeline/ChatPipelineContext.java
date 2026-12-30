package com.xiaokan.rag.pipeline;

import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.rag.core.intent.SubQuestionIntent;
import com.xiaokan.rag.core.rewrite.QueryRewriteResult;
import com.xiaokan.rag.sse.ChatSseSender;
import com.xiaokan.rag.task.Cancelable;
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

    /**
     * 对话id
     */
    private final String conversationId;

    /**
     * 用户id
     */
    private final String userId;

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
     * 请求级固定参数构造器
     */
    @Builder
    ChatPipelineContext(String conversationId, String userId, String userMessage,
                        Boolean isThinking, ChatSseSender sender) {
        this.conversationId = conversationId;
        this.userId = userId;
        this.userMessage = userMessage;
        this.isThinking = isThinking;
        this.sender = sender;
    }

    /**
     * 取消探针：供阶段传入业务层，使阻塞中的同步调用可被取消；无任务时返回空对象
     */
    public Cancelable cancelable() {
        return task != null ? task : Cancelable.NONE;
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
     * 查询重写结果（QueryRewriteStage 产出）
     */
    @Setter
    private QueryRewriteResult queryRewriteResult;

    /**
     * 意图识别结果（IntentStage 产出）
     */
    @Setter
    private List<SubQuestionIntent> intent;

    /**
     * 系统意图直答标志：HandleSystemStage 命中后置位；
     * PromptAssemblyStage 据此选 SYS 提示词，RetrievalStage 据此跳过检索
     */
    @Setter
    private boolean systemDirect;

    /**
     * 组装完成的最终请求（PromptAssemblyStage 产出，LlmStreamingStage 消费）
     */
    @Setter
    private ChatRequest chatRequest;
}
