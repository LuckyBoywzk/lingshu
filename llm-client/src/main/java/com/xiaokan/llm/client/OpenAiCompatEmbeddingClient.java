package com.xiaokan.llm.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.xiaokan.llm.EmbeddingClient;
import com.xiaokan.llm.exception.LlmException;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * OpenAI 兼容协议的向量化实现（/embeddings 端点）
 * <p>
 * 请求体 {@code {"model":..., "input":[...], "dimensions":...}}，dimensions 仅在服务端支持
 * 可控维度时生效（不支持该参数的服务端会忽略或报错，由调用方保证模型兼容）
 */
public class OpenAiCompatEmbeddingClient implements EmbeddingClient {

    private static final MediaType JSON_MEDIA = MediaType.get("application/json; charset=utf-8");

    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final Integer dimensions;

    /**
     * OkHttpClient 内部持有线程池和连接池，必须单例复用，不能每次请求都创建
     */
    private final OkHttpClient httpClient;

    public OpenAiCompatEmbeddingClient(String baseUrl, String apiKey, String model, Integer dimensions) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.model = model;
        this.dimensions = dimensions;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .build();
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }

        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", model);
        JsonArray input = new JsonArray();
        for (String text : texts) {
            input.add(text);
        }
        requestBody.add("input", input);
        if (dimensions != null) {
            requestBody.addProperty("dimensions", dimensions);
        }

        Request httpRequest = new Request.Builder()
                .url(baseUrl)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(requestBody.toString(), JSON_MEDIA))
                .build();

        JsonObject root = execute(httpRequest);
        JsonArray data = root.getAsJsonArray("data");
        if (data == null || data.size() != texts.size()) {
            throw new LlmException("embeddings 返回条数与输入不一致: 期望 " + texts.size()
                    + " 实际 " + (data == null ? 0 : data.size()));
        }

        // 按服务端给的 index 归位，兼容乱序返回
        float[][] result = new float[texts.size()][];
        for (JsonElement element : data) {
            JsonObject item = element.getAsJsonObject();
            int index = item.has("index") ? item.get("index").getAsInt() : -1;
            JsonArray vector = item.getAsJsonArray("embedding");
            if (index < 0 || index >= result.length || vector == null) {
                throw new LlmException("embeddings 返回缺少有效的 index/embedding 字段");
            }
            float[] vec = new float[vector.size()];
            for (int i = 0; i < vector.size(); i++) {
                vec[i] = vector.get(i).getAsFloat();
            }
            result[index] = vec;
        }

        List<float[]> ordered = new ArrayList<>(texts.size());
        for (float[] vec : result) {
            if (vec == null) {
                throw new LlmException("embeddings 返回存在缺失的向量");
            }
            ordered.add(vec);
        }
        return ordered;
    }

    private JsonObject execute(Request httpRequest) {
        try (Response response = httpClient.newCall(httpRequest).execute()) {
            ResponseBody body = response.body();
            String bodyText = body == null ? "" : body.string();
            if (!response.isSuccessful()) {
                throw new LlmException("HTTP " + response.code() + ": " + truncate(bodyText, 500));
            }
            try {
                return JsonParser.parseString(bodyText).getAsJsonObject();
            } catch (Exception e) {
                throw new LlmException("embeddings 响应非 JSON: " + truncate(bodyText, 500), e);
            }
        } catch (IOException e) {
            throw new LlmException("embeddings 请求异常: " + e.getMessage(), e);
        }
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
