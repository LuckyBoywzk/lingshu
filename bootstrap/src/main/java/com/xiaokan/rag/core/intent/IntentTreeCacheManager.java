package com.xiaokan.rag.core.intent;

import com.xiaokan.rag.dao.entity.IntentNodeDO;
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
public class IntentTreeCacheManager {

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String INTENT_TREE_CACHE_KEY = "lingshu:intent-tree";

    public List<IntentNodeDO> getIntentTreeFromCache() {
        try {
            String intentTree = redisTemplate.opsForValue().get(INTENT_TREE_CACHE_KEY);
            if (intentTree == null) {
                log.info("redis 数据为空，无法获取意图树");
                return null;
            }
            return objectMapper.readValue(intentTree, new TypeReference<List<IntentNodeDO>>() {
            });
        } catch (JacksonException e) {
            log.error("redis 意图树缓存解析出错:{}", e.getMessage());
            return null;
        }
    }

    public void saveIntentTreeToCache(List<IntentNodeDO> nodeDOS) {
        redisTemplate.opsForValue().set(INTENT_TREE_CACHE_KEY, objectMapper.writeValueAsString(nodeDOS));
        log.info("保存意图树到 redis 缓存");
    }

    /**
     * 意图树增删改后清除缓存，下次识别重新加载最新树
     */
    public void evictIntentTreeCache() {
        redisTemplate.delete(INTENT_TREE_CACHE_KEY);
        log.info("清除意图树 redis 缓存");
    }
}
