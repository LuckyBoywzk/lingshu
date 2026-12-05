package com.xiaokan.rag.task;

import com.xiaokan.llm.model.FinishReason;
import com.xiaokan.llm.model.Usage;
import lombok.Getter;
import lombok.Setter;

/**
 * 一次生成的可变上下文。
 * 匿名类/lambda 里无法给局部变量重新赋值，所有在回调中累积的状态都收编到这里。
 */
public class ConversationContext {

    private final StringBuilder answer = new StringBuilder();

    private final StringBuilder reasoning = new StringBuilder();

    /**
     * 结束原因，仅最后一个 chunk 携带
     */
    @Getter
    @Setter
    private FinishReason finishReason;

    /**
     * token 用量，仅最后一个 chunk 携带（可能为 null，需服务端开启相关配置）
     */
    @Getter
    @Setter
    private Usage usage;

    public void appendAnswer(String delta) {
        answer.append(delta);
    }

    public void appendReasoning(String delta) {
        reasoning.append(delta);
    }

    public String getAnswerText() {
        return answer.toString();
    }

    public String getReasoningText() {
        return reasoning.toString();
    }
}
