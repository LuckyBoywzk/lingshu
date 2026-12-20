package com.xiaokan.llm;

import java.util.List;

/**
 * 文本向量化客户端统一接口
 * <p>
 * 实现负责把输入文本按顺序转为向量，返回顺序与输入一一对应
 */
public interface EmbeddingClient {

    /**
     * 批量向量化
     *
     * @param texts 输入文本列表，非空
     * @return 向量列表，顺序与输入一致
     */
    List<float[]> embed(List<String> texts);
}
