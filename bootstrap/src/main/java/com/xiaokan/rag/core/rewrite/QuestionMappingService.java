package com.xiaokan.rag.core.rewrite;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.rag.dao.entity.TermDictDO;
import com.xiaokan.rag.dao.mapper.TermDictMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class QuestionMappingService {

    private final TermDictMapper termDictMapper;
    private final QuestionMappingCacheManager cacheManager;

    public String rewrite(String userMessage) {
        if (userMessage == null || userMessage.isEmpty()) {
            return userMessage;
        }

        List<TermDictDO> mapping = loadingMapping();
        if (mapping.isEmpty()) {
            return userMessage;
        }

        String result = null;
        for (TermDictDO termDictDO : mapping) {
            if (StrUtil.isBlank(termDictDO.getStandardTerm())) {
                continue;
            }
            if (StrUtil.isBlank(termDictDO.getSource())) {
                continue;
            }

            result = TermReplacerUtil.replaceAll(userMessage, termDictDO.getSource(), termDictDO.getStandardTerm());
        }

        return result;
    }

    private List<TermDictDO> loadingMapping() {
        List<TermDictDO> cacheMapping = cacheManager.getMappingFromCache();
        if (cacheMapping != null) {
            return cacheMapping;
        }

        // redis 查询失败，从数据库拉取数据
        List<TermDictDO> mapperingList = termDictMapper.selectList(
                Wrappers.lambdaQuery(TermDictDO.class)
                        .eq(TermDictDO::getStatus, 1)
                        .orderByAsc(TermDictDO::getPriority)
        );
        if (mapperingList == null || mapperingList.isEmpty()) {
            return List.of();
        }
        // 写入缓存
        cacheManager.saveMappingToCache(mapperingList);

        return mapperingList;
    }
}
