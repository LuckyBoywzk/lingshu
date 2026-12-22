package com.xiaokan.rag.core.rewrite;

import com.xiaokan.rag.dao.entity.TermDictDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionMappingCacheManager {

    private final ObjectMapper objectMapper;
    private final RedisTemplate<String, String> redisTemplate;
    private static final String CACHE_KEY = "lingshu:question-term:mapping";

    public List<TermDictDO> getMappingFromCache() {
        try {
            String cache = redisTemplate.opsForValue().get(CACHE_KEY);
            if (cache == null) {
                log.info("redis 缓存为空，没有术语归一化数据");
                return null;
            }
            return objectMapper.readValue(cache, new TypeReference<>() {
            });
        } catch (JacksonException e) {
            log.error("解析 redis 缓存数据失败:{}", e.getMessage());
            return null;
        }
    }

    public void saveMappingToCache(List<TermDictDO> mapperingList) {
        redisTemplate.opsForValue().set(CACHE_KEY, objectMapper.writeValueAsString(mapperingList));
        log.info("保存术语归一化到 redis 缓存");
    }
}
