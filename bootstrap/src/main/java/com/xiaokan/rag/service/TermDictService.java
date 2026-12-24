package com.xiaokan.rag.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.rag.controller.request.CreateTermDictRequest;
import com.xiaokan.rag.controller.request.TermDictPageRequest;
import com.xiaokan.rag.controller.request.UpdateTermDictRequest;
import com.xiaokan.rag.controller.vo.TermDictVO;

/**
 * 术语归一化字典服务
 */
public interface TermDictService {
    /**
     * 术语归一化字典列表
     *
     * @param request 请求参数
     * @return 术语归一化字典列表
     */
    IPage<TermDictVO> list(TermDictPageRequest request);

    /**
     * 术语归一化字典详情
     *
     * @param id 术语归一化字典ID
     * @return 术语归一化字典详情
     */
    TermDictVO getInfo(String id);

    /**
     * 创建术语归一化字典
     *
     * @param request 请求参数
     */
    void create(CreateTermDictRequest request);

    /**
     * 更新术语归一化字典
     *
     * @param id 术语归一化字典ID
     * @param request 请求参数
     */
    void update(String id, UpdateTermDictRequest request);

    /**
     * 删除术语归一化字典
     *
     * @param id 术语归一化字典ID
     */
    void delete(String id);
}
