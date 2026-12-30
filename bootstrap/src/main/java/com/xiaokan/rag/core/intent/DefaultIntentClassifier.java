package com.xiaokan.rag.core.intent;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.rag.core.prompt.PromptConstant;
import com.xiaokan.rag.core.prompt.PromptLoadService;
import com.xiaokan.rag.dao.entity.IntentNodeDO;
import com.xiaokan.rag.dao.mapper.IntentNodeMapper;
import com.xiaokan.rag.enums.IntentType;
import com.xiaokan.rag.properties.ChatProperties;
import com.xiaokan.rag.task.Cancelable;
import com.xiaokan.rag.task.GenerationCanceledException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 默认意图分类器（rag.intent.type=llm 时启用）
 * <p>
 * 流程：加载意图树（redis 缓存兜底 DB）→ 渲染进分类提示词 → LLM 非流式打分 →
 * 解析 {"intents":[{"code":"...","score":0.9}]} 并映射回意图节点。
 * 打分对象为全部启用节点，命中子意图输出子意图、定位不到子意图才输出父意图（规则约束在提示词内）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "rag.intent", name = "type", havingValue = "llm", matchIfMissing = true)
public class DefaultIntentClassifier implements IntentClassifier {

    /**
     * 顶层分组键：parentCode 为空的根节点挂在此虚拟键下
     */
    private static final String ROOT = "ROOT";

    private final ChatClient chatClient;
    private final ChatProperties chatProperties;
    private final PromptLoadService promptLoadService;
    private final IntentTreeCacheManager cacheManager;
    private final IntentNodeMapper intentNodeMapper;

    @Override
    public List<NodeScore> classify(String question, Cancelable cancelable) {
        // 覆盖"取消发生在调用开始前"的窗口
        if (cancelable.canceled()) {
            throw new GenerationCanceledException();
        }
        List<IntentNode> intentNodes = loadIntentNodeData();
        if (CollUtil.isEmpty(intentNodes)) {
            log.warn("启用状态的意图树为空，跳过意图识别");
            return List.of();
        }
        String sysPrompt = buildPrompt(intentNodes);
        ChatRequest request = buildRequest(sysPrompt, question);
        String response;
        try {
            response = chatClient.complete(request, cancelable::onCancel);
        } catch (Exception e) {
            // 取消导致的中断优先于失败降级：中断向上传播，由编排器静默停止
            if (cancelable.canceled()) {
                throw new GenerationCanceledException(e);
            }
            log.error("llm 意图解析异常, reason:{}", e.getMessage(), e);
            return List.of();
        }
        List<NodeScore> result;
        try {
            result = parseResponse(response, intentNodes);
        } catch (Exception e) {
            if (cancelable.canceled()) {
                throw new GenerationCanceledException(e);
            }
            log.error("llm 意图格式解析异常, reason:{}", e.getMessage(), e);
            return List.of();
        }
        return result;
    }

    /**
     * 解析 LLM 输出的意图打分 JSON，code 映射回意图节点，未识别的 code 丢弃，
     * 结果按 score 降序（阈值与条数截断由 IntentResolveService 统一处理）
     */
    private List<NodeScore> parseResponse(String response, List<IntentNode> intentNodes) {
        String content = extractJson(response);
        if (StrUtil.isBlank(content)) {
            log.warn("llm 意图输出为空");
            return List.of();
        }
        JSONObject obj = JSONUtil.parseObj(content);
        JSONArray intents = obj.getJSONArray("intents");
        if (intents == null || intents.isEmpty()) {
            return List.of();
        }
        Map<String, IntentNode> nodeMap = new HashMap<>();
        intentNodes.forEach(node -> flatten(node, nodeMap));

        List<NodeScore> scores = new ArrayList<>();
        for (Object item : intents) {
            if (!(item instanceof JSONObject entry)) {
                continue;
            }
            String code = entry.getStr("code");
            double score = entry.getDouble("score", 0.0);
            IntentNode node = code == null ? null : nodeMap.get(code);
            if (node == null) {
                log.warn("llm 意图输出包含未定义的 intentCode: {}，已跳过", code);
                continue;
            }
            if (score > 0) {
                scores.add(new NodeScore(node, score));
            }
        }
        scores.sort(Comparator.comparingDouble(NodeScore::score).reversed());
        return scores;
    }

    /**
     * 加载启用节点的意图树（按 sortOrder 排序），返回根节点列表，子节点挂在 children 上
     */
    private List<IntentNode> loadIntentNodeData() {
        List<IntentNodeDO> nodeDOS = new ArrayList<>(loadData());
        nodeDOS.removeIf(node -> !Integer.valueOf(1).equals(node.getEnabled()));
        nodeDOS.sort(Comparator.comparing(IntentNodeDO::getSortOrder, Comparator.nullsLast(Comparator.naturalOrder())));
        if (nodeDOS.isEmpty()) {
            return List.of();
        }

        Map<String, List<IntentNodeDO>> childrenMap = nodeDOS.stream()
                .collect(Collectors.groupingBy(node -> StrUtil.isBlank(node.getParentCode()) ? ROOT : node.getParentCode()));

        return childrenMap.getOrDefault(ROOT, List.of()).stream()
                .map(root -> buildNode(root, childrenMap))
                .toList();
    }

    private IntentNode buildNode(IntentNodeDO nodeDO, Map<String, List<IntentNodeDO>> childrenMap) {
        IntentNode node = new IntentNode();
        node.setIntentCode(nodeDO.getIntentCode());
        node.setKind(IntentType.fromValue(nodeDO.getKind()));
        node.setName(nodeDO.getName());
        node.setParentCode(nodeDO.getParentCode());
        node.setDescription(nodeDO.getDescription());
        node.setExamples(nodeDO.getExamples());
        List<IntentNodeDO> children = childrenMap.get(nodeDO.getIntentCode());
        if (CollUtil.isNotEmpty(children)) {
            node.setChildren(children.stream()
                    .map(child -> buildNode(child, childrenMap))
                    .toList());
        }
        return node;
    }

    private void flatten(IntentNode node, Map<String, IntentNode> nodeMap) {
        nodeMap.put(node.getIntentCode(), node);
        if (CollUtil.isNotEmpty(node.getChildren())) {
            node.getChildren().forEach(child -> flatten(child, nodeMap));
        }
    }

    private List<IntentNodeDO> loadData() {
        List<IntentNodeDO> cache = cacheManager.getIntentTreeFromCache();
        if (cache != null) {
            return cache;
        }
        List<IntentNodeDO> nodeDOS = intentNodeMapper.selectList(
                Wrappers.lambdaQuery(IntentNodeDO.class)
        );

        if (CollUtil.isEmpty(nodeDOS)) {
            return List.of();
        }

        // 保持缓存到redis
        cacheManager.saveIntentTreeToCache(nodeDOS);
        return nodeDOS;
    }

    /**
     * 意图树渲染进提示词的 intentTree 占位符；用户问题作为 user message 单独发送
     */
    private String buildPrompt(List<IntentNode> intentNodes) {
        return promptLoadService.load(PromptConstant.INTENT_CLASSIFY, Map.of(
                "intentTree", renderIntentTree(intentNodes)
        ));
    }

    private String renderIntentTree(List<IntentNode> intentNodes) {
        StringBuilder sb = new StringBuilder();
        renderNodes(intentNodes, 0, sb);
        return sb.toString();
    }

    private void renderNodes(List<IntentNode> nodes, int depth, StringBuilder sb) {
        for (IntentNode node : nodes) {
            sb.append("  ".repeat(depth))
                    .append("- intentCode: ").append(node.getIntentCode())
                    .append("，名称: ").append(node.getName())
                    .append("，说明: ").append(node.getDescription());
            if (StrUtil.isNotBlank(node.getExamples())) {
                sb.append("，示例: ").append(node.getExamples());
            }
            sb.append('\n');
            if (CollUtil.isNotEmpty(node.getChildren())) {
                renderNodes(node.getChildren(), depth + 1, sb);
            }
        }
    }

    private ChatRequest buildRequest(String sysPrompt, String question) {
        return ChatRequest.builder()
                .model(chatProperties.getModel())
                .messages(List.of(
                        ChatMessage.system(sysPrompt),
                        ChatMessage.user(question)
                ))
                .enableThinking(false)
                .temperature(0.3)
                .build();
    }

    /**
     * 截取首个 { 到末个 } 之间的内容，剥掉代码块围栏或模型附带的多余说明文字
     */
    private String extractJson(String json) {
        if (StrUtil.isBlank(json)) {
            return "";
        }
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        return start >= 0 && end > start ? json.substring(start, end + 1) : "";
    }
}
