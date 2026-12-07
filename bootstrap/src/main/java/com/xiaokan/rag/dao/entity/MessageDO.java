package com.xiaokan.rag.dao.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_message")
public class MessageDO {

    /**
     * 主键 ID（雪花算法生成）
     */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /**
     * 所属会话 ID
     */
    private String conversationId;

    /**
     * 角色（user/assistant）
     */
    private String role;

    /**
     * 消息正文
     */
    private String content;

    /**
     * 思考内容（仅 assistant，开启思考时才有）
     */
    private String reasoningContent;

    /**
     * 思考时间（仅 assistant，单位秒）
     */
    private Integer reasoningTime;

    /**
     * 结束原因（仅 assistant，stop/length/stopped）
     */
    private String finishReason;

    /**
     * token 总用量（仅 assistant）
     */
    private Integer totalTokens;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
