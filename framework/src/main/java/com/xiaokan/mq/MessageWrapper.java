package com.xiaokan.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息包装类
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageWrapper {
    private String message;
}
