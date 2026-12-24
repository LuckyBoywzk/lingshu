package com.xiaokan.rag.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaokan.error.ClientException;
import com.xiaokan.rag.controller.request.CreateTermDictRequest;
import com.xiaokan.rag.controller.request.TermDictPageRequest;
import com.xiaokan.rag.controller.request.UpdateTermDictRequest;
import com.xiaokan.rag.controller.vo.TermDictVO;
import com.xiaokan.rag.dao.entity.TermDictDO;
import com.xiaokan.rag.dao.mapper.TermDictMapper;
import com.xiaokan.rag.service.TermDictService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TermDictServiceImpl implements TermDictService {
    
    private final TermDictMapper termDictMapper;
    
    @Override
    public IPage<TermDictVO> list(TermDictPageRequest request) {
        Page<TermDictDO> page = new Page<>(request.getCurrent(), request.getSize());
        Page<TermDictDO> pageResult = termDictMapper.selectPage(page,
                Wrappers.lambdaQuery(TermDictDO.class)
                        .and(request.getKeyword() != null, wrapper -> {
                            wrapper.like(TermDictDO::getSource, request.getKeyword())
                                    .or()
                                    .like(TermDictDO::getStandardTerm, request.getKeyword());
                        })
                        .orderByDesc(TermDictDO::getCreateTime)
        );
        return pageResult.convert(termDictDO -> {
            TermDictVO termDictVO = new TermDictVO();
            termDictVO.setId(termDictDO.getId());
            termDictVO.setStandardTerm(termDictDO.getStandardTerm());
            termDictVO.setSource(termDictDO.getSource());
            termDictVO.setPriority(termDictDO.getPriority());
            termDictVO.setStatus(termDictDO.getStatus());
            termDictVO.setCreateTime(termDictDO.getCreateTime());
            termDictVO.setUpdateTime(termDictDO.getUpdateTime());
            return termDictVO;
        });
    }

    @Override
    public TermDictVO getInfo(String id) {
        TermDictDO termDictDO = termDictMapper.selectById(id);
        if (termDictDO == null) {
            throw new ClientException("术语归一化字典不存在");
        }
        TermDictVO termDictVO = new TermDictVO();
        BeanUtil.copyProperties(termDictDO, termDictVO);
        return termDictVO;
    }

    @Override
    public void create(CreateTermDictRequest request) {
        if (StrUtil.isBlank(request.getSource())) {
            throw new ClientException("源术语不能为空");
        }
        if (StrUtil.isBlank(request.getStandardTerm())) {
            throw new ClientException("标准术语不能为空");
        }
        if (request.getPriority() == null) {
            throw new ClientException("优先级不能为空");
        }
        if (request.getStatus() == null) {
            throw new ClientException("状态不能为空");
        }
        termDictMapper.insert(BeanUtil.toBean(request, TermDictDO.class));
    }

    @Override
    public void update(String id, UpdateTermDictRequest request) {
        if (StrUtil.isBlank(request.getSource())) {
            throw new ClientException("源术语不能为空");
        }
        if (StrUtil.isBlank(request.getStandardTerm())) {
            throw new ClientException("标准术语不能为空");
        }
        if (request.getPriority() == null) {
            throw new ClientException("优先级不能为空");
        }
        if (request.getStatus() == null) {
            throw new ClientException("状态不能为空");
        }
        TermDictDO termDictDO = termDictMapper.selectById(id);
        if (termDictDO == null) {
            throw new ClientException("术语归一化字典不存在");
        }
        termDictDO.setSource(request.getSource());
        termDictDO.setStandardTerm(request.getStandardTerm());
        termDictDO.setPriority(request.getPriority());
        termDictDO.setStatus(request.getStatus());
        termDictMapper.updateById(termDictDO);
    }

    @Override
    public void delete(String id) {
        termDictMapper.deleteById(id);
    }

}
