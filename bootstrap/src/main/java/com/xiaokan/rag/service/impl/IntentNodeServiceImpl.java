package com.xiaokan.rag.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.error.ClientException;
import com.xiaokan.rag.controller.request.CreateIntentTreeRequest;
import com.xiaokan.rag.controller.vo.IntentTreeVO;
import com.xiaokan.rag.dao.entity.IntentNodeDO;
import com.xiaokan.rag.dao.mapper.IntentNodeMapper;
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

    @Override
    public List<IntentTreeVO> treeList() {
        List<IntentNodeDO> allNodes = intentNodeMapper.selectList(
                Wrappers.lambdaQuery(IntentNodeDO.class)
        );

        Map<String, List<IntentNodeDO>> parentNode = allNodes.stream()
                .collect(Collectors.groupingBy(node -> {
                    return node.getParentCode() == null ? "ROOT" : node.getParentCode();
                }));

        List<IntentTreeVO> tree = new ArrayList<>();

        List<IntentNodeDO> rootNode = parentNode.get("ROOT");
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
        IntentNodeDO intentNodeDO = IntentNodeDO.builder()
                .intentCode(request.getIntentCode())
                .name(request.getName())
                .level(request.getLevel())
                .parentCode(request.getParentCode())
                .description(request.getDescription())
                .examples(request.getExamples())
                .sortOrder(request.getSortOrder())
                .enabled(request.getEnabled() == null ? 1 : request.getEnabled())
                .build();
        intentNodeMapper.insert(intentNodeDO);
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
