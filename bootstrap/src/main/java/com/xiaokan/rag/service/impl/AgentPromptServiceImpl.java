package com.xiaokan.rag.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.error.ClientException;
import com.xiaokan.rag.controller.vo.AgentPromptVO;
import com.xiaokan.rag.dao.entity.AgentPromptDO;
import com.xiaokan.rag.dao.mapper.AgentPromptMapper;
import com.xiaokan.rag.enums.AgentPromptType;
import com.xiaokan.rag.service.AgentPromptService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AgentPromptServiceImpl implements AgentPromptService {

    private final AgentPromptMapper agentPromptMapper;

    @Override
    public List<AgentPromptVO> list() {
        List<AgentPromptDO> agentPromptDOS = agentPromptMapper.selectList(
                Wrappers.lambdaQuery(AgentPromptDO.class)
                        .orderByAsc(AgentPromptDO::getCreateTime)
        );
        return agentPromptDOS.stream()
                .map(promptDO -> {
                    return AgentPromptVO.builder()
                            .id(promptDO.getId())
                            .kind(promptDO.getKind())
                            .name(promptDO.getName())
                            .content(promptDO.getContent())
                            .createTime(promptDO.getCreateTime())
                            .updateTime(promptDO.getUpdateTime())
                            .build();
                })
                .toList();
    }

    @Override
    public AgentPromptVO getInfo(String id) {
        AgentPromptDO agentPromptDO = agentPromptMapper.selectById(id);
        if (agentPromptDO == null) {
            throw new ClientException("没有该提示词");
        }
        return AgentPromptVO.builder()
                .id(agentPromptDO.getId())
                .kind(agentPromptDO.getKind())
                .name(agentPromptDO.getName())
                .content(agentPromptDO.getContent())
                .createTime(agentPromptDO.getCreateTime())
                .updateTime(agentPromptDO.getUpdateTime())
                .build();
    }

    @Override
    public String load(AgentPromptType agentPromptType) {
        AgentPromptDO agentPromptDO = agentPromptMapper.selectOne(
                Wrappers.lambdaQuery(AgentPromptDO.class)
                        .eq(AgentPromptDO::getKind, agentPromptType.getCode())
        );
        return agentPromptDO.getContent();
    }
}
