package com.xiaokan.rag.controller.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AgentPromptVO {

    /**
     * 主键ID（雪花算法生成）
     */
    private String id;

    /**
     * 智能体类型
     */
    private Integer kind;

    /**
     * 智能体提示词名称
     */
    private String name;

    /**
     * 提示词正文
     */
    private String content;

    /**
     * 创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;
}
