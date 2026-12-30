package com.xiaokan.rag.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaokan.error.ClientException;
import com.xiaokan.rag.core.intent.IntentTreeCacheManager;
import com.xiaokan.rag.controller.request.CreateIntentTreeRequest;
import com.xiaokan.rag.controller.request.IntentNodePageRequest;
import com.xiaokan.rag.controller.request.UpdateIntentTreeRequest;
import com.xiaokan.rag.controller.vo.IntentNodeVO;
import com.xiaokan.rag.controller.vo.IntentTreeVO;
import com.xiaokan.rag.dao.entity.IntentNodeDO;
import com.xiaokan.rag.dao.mapper.IntentNodeMapper;
import com.xiaokan.rag.enums.IntentType;
import com.xiaokan.rag.service.IntentNodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class IntentNodeServiceImpl implements IntentNodeService {

    private final IntentNodeMapper intentNodeMapper;
    private final IntentTreeCacheManager intentTreeCacheManager;

    @Override
    public List<IntentTreeVO> treeList() {
        List<IntentNodeDO> allNodes = intentNodeMapper.selectList(
                Wrappers.lambdaQuery(IntentNodeDO.class)
        );

        Map<String, List<IntentNodeDO>> parentNode = allNodes.stream()
                .collect(Collectors.groupingBy(node -> {
                    return node.getParentCode() == null ? "ROOT" : node.getParentCode();
                }));


        List<IntentNodeDO> rootNode = parentNode.get("ROOT");

        // 递归构建树结构
        List<IntentTreeVO> tree = new ArrayList<>();
        for (IntentNodeDO intentNodeDO : rootNode) {
            tree.add(buildTree(intentNodeDO, parentNode));
        }
        return tree;
    }

    @Override
    public void createIntentTree(CreateIntentTreeRequest request) {
        if (StrUtil.isBlank(request.getIntentCode())) {
            throw new ClientException("意图标识不能为空");
        }
        if (StrUtil.isBlank(request.getName())) {
            throw new ClientException("意图名称不能为空");
        }
        if (request.getLevel() == null) {
            throw new ClientException("意图层级不能为空");
        }
        if (request.getKind() != null && IntentType.fromValue(request.getKind()) == null) {
            throw new ClientException("非法的意图类型：" + request.getKind());
        }
        IntentNodeDO intentNodeDO = IntentNodeDO.builder()
                .intentCode(request.getIntentCode())
                .kind(request.getKind() == null ? IntentType.SYS.getCode() : request.getKind())
                .name(request.getName())
                .level(request.getLevel())
                .parentCode(request.getParentCode())
                .description(request.getDescription())
                .examples(request.getExamples())
                .sortOrder(request.getSortOrder())
                .enabled(request.getEnabled() == null ? 1 : request.getEnabled())
                .build();
        intentNodeMapper.insert(intentNodeDO);
        intentTreeCacheManager.evictIntentTreeCache();
    }

    @Override
    public void updateIntentTree(String id, UpdateIntentTreeRequest request) {
        IntentNodeDO intentNodeDO = intentNodeMapper.selectById(id);
        if (intentNodeDO == null) {
            throw new ClientException("意图节点不存在");
        }
        if (request.getIntentCode() != null) {
            intentNodeDO.setIntentCode(request.getIntentCode());
        }
        if (request.getName() != null) {
            intentNodeDO.setName(request.getName());
        }
        if (request.getLevel() != null) {
            intentNodeDO.setLevel(request.getLevel());
        }
        if (request.getKind() != null) {
            if (IntentType.fromValue(request.getKind()) == null) {
                throw new ClientException("非法的意图类型：" + request.getKind());
            }
            intentNodeDO.setKind(request.getKind());
        }
        intentNodeDO.setParentCode(request.getParentCode());
        intentNodeDO.setDescription(request.getDescription());
        intentNodeDO.setExamples(request.getExamples());
        intentNodeDO.setSortOrder(request.getSortOrder());
        intentNodeDO.setEnabled(request.getEnabled());

        intentNodeMapper.updateById(intentNodeDO);
        intentTreeCacheManager.evictIntentTreeCache();
    }

    @Override
    public void deleteIntentTree(String id) {
        intentNodeMapper.deleteById(id);
        intentTreeCacheManager.evictIntentTreeCache();
    }

    @Override
    public IPage<IntentNodeVO> page(IntentNodePageRequest request) {
        Page<IntentNodeDO> page = new Page<>(request.getCurrent(), request.getSize());

        Page<IntentNodeDO> pageResult = intentNodeMapper.selectPage(page,
                Wrappers.lambdaQuery(IntentNodeDO.class)
                        .and(request.getKeyword() != null, wrapper -> {
                            wrapper.like(IntentNodeDO::getName, request.getKeyword())
                                    .or()
                                    .like(IntentNodeDO::getDescription, request.getKeyword())
                                    .or()
                                    .like(IntentNodeDO::getExamples, request.getKeyword())
                                    .or()
                                    .like(IntentNodeDO::getIntentCode, request.getKeyword());
                        })
                        .orderByDesc(IntentNodeDO::getCreateTime)
        );
        return pageResult.convert(intentNodeDO -> IntentNodeVO.builder()
                .id(intentNodeDO.getId())
                .intentCode(intentNodeDO.getIntentCode())
                .kind(intentNodeDO.getKind())
                .name(intentNodeDO.getName())
                .level(intentNodeDO.getLevel())
                .parentCode(intentNodeDO.getParentCode())
                .description(intentNodeDO.getDescription())
                .examples(intentNodeDO.getExamples())
                .sortOrder(intentNodeDO.getSortOrder())
                .enabled(intentNodeDO.getEnabled())
                .createTime(intentNodeDO.getCreateTime())
                .updateTime(intentNodeDO.getUpdateTime())
                .build());
    }

    private IntentTreeVO buildTree(IntentNodeDO intentNodeDO, Map<String, List<IntentNodeDO>> parentNode) {
        IntentTreeVO intentTreeVO = BeanUtil.toBean(intentNodeDO, IntentTreeVO.class);

        List<IntentNodeDO> childNode = parentNode.get(intentNodeDO.getIntentCode());
        if (childNode != null && !childNode.isEmpty()) {
            intentTreeVO.setChildren(childNode.stream()
                    .map(node -> buildTree(node, parentNode))
                    .collect(Collectors.toList())
            );
        }
        return intentTreeVO;
    }
}
