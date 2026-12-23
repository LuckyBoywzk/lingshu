package com.xiaokan.rag.core.prompt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 提示词加载服务本地实现
 * <p>
 * 从 classpath:prompt/ 读取 Markdown 提示词文件，首次加载后进程内缓存；
 * 提示词运行期只读不变，改写等高频路径不做重复 IO
 */
@Slf4j
@Service
public class LocalPromptLoadService implements PromptLoadService {

    /**
     * key -> 提示词全文缓存
     */
    private final ConcurrentHashMap<String, String> cache = new ConcurrentHashMap<>();

    @Override
    public String load(String key) {
        return cache.computeIfAbsent(key, this::readPrompt);
    }

    @Override
    public String load(String key, Map<String, String> args) {
        String template = load(key);
        if (args == null || args.isEmpty()) {
            return template;
        }
        String result = template;
        for (Map.Entry<String, String> entry : args.entrySet()) {
            result = result.replace(placeholder(entry.getKey()), entry.getValue() == null ? "" : entry.getValue());
        }
        return result;
    }

    /**
     * 读取单个提示词文件；缺失属于部署错误，fail-fast 并带上完整路径便于定位
     */
    private String readPrompt(String key) {
        String path = PromptConstant.PROMPT_DIR + key + PromptConstant.PROMPT_EXT;
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            String content = StreamUtils.copyToString(in, StandardCharsets.UTF_8);
            log.info("提示词加载完成: {} ({} 字符)", path, content.length());
            return content;
        } catch (IOException e) {
            throw new IllegalStateException("找不到提示词文件: " + path, e);
        }
    }

    private String placeholder(String name) {
        return "{{" + name + "}}";
    }
}
