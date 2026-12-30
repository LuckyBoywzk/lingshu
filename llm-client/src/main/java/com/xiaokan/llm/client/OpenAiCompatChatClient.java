package com.xiaokan.llm.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.xiaokan.llm.ChatClient;
import com.xiaokan.llm.exception.LlmException;
import com.xiaokan.llm.model.ChatChunk;
import com.xiaokan.llm.model.ChatMessage;
import com.xiaokan.llm.model.ChatRequest;
import com.xiaokan.llm.model.FinishReason;
import com.xiaokan.llm.model.Usage;
import com.xiaokan.llm.streaming.ChatStreamListener;
import com.xiaokan.llm.streaming.SseEvent;
import com.xiaokan.llm.streaming.SseParser;
import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.BufferedSource;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * OpenAI 兼容协议实现（DeepSeek / Qwen 等均为该格式）
 */
public class OpenAiCompatChatClient implements ChatClient {

    private final LlmProvider provider;
    private final String baseUrl;
    private final String apiKey;

    /**
     * OkHttpClient 内部持有线程池和连接池，必须单例复用，不能每次请求都创建
     */
    private final OkHttpClient httpClient;

    private final OkHttpClient syncHttpClient;

    public OpenAiCompatChatClient(LlmProvider provider, String baseUrl, String apiKey, Duration syncTimeout) {
        this.provider = provider;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                // 流式场景下 readTimeout 是"两次读取之间的最大等待"，
                // 深度思考模型出首 token 可能很慢，放宽到 300 秒
                .readTimeout(300, TimeUnit.SECONDS)
                .build();
        this.syncHttpClient = httpClient.newBuilder().callTimeout(syncTimeout).build();
    }

    @Override
    public void streamChat(ChatRequest request, ChatStreamListener listener) {
        Request httpRequest = buildRequest(request);

        // 把取消动作回传给业务层，用于"停止生成"场景中断上游请求
        Call call = httpClient.newCall(httpRequest);
        listener.onReady(call::cancel);

        try (Response response = call.execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful()) {
                String errorBody = body == null ? "" : body.string();
                throw new LlmException("HTTP " + response.code() + ": " + truncate(errorBody, 500));
            }
            if (body == null) {
                throw new LlmException("响应缺少 body");
            }
            readStream(body, listener);
        } catch (IOException | JsonParseException e) {
            // 流的问题统一走 onError，方法本身不往外抛
            listener.onError(new LlmException("流式请求异常: " + e.getMessage(), e));
        } catch (LlmException e) {
            listener.onError(e);
        }
    }

    /**
     * 构建上游 HTTP 请求（流式与同步共用）
     */
    private Request buildRequest(ChatRequest chatRequest) {
        return new Request.Builder()
                .url(baseUrl)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(buildRequestBody(chatRequest).toString(), MediaType.get("application/json")))
                .build();
    }

    @Override
    public String complete(ChatRequest request) {
        return complete(request, cancelAction -> {
        });
    }

    @Override
    public String complete(ChatRequest request, Consumer<Runnable> cancelCallback) {
        Request httpRequest = buildRequest(request);
        // 同步路径用独立派生 client：callTimeout 限定整请求时长
        // （readTimeout 只限制"两次读取之间"，不限制总时长）
        Call call = syncHttpClient.newCall(httpRequest);
        // 请求发出前回传取消动作，业务侧收到取消信号时调用以中断阻塞中的请求
        cancelCallback.accept(call::cancel);

        StringBuilder content = new StringBuilder();
        try (Response response = call.execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful()) {
                String errorBody = body == null ? "" : body.string();
                throw new LlmException("HTTP " + response.code() + ": " + truncate(errorBody, 500));
            }
            if (body == null) {
                throw new LlmException("响应缺少 body");
            }
            readStream(body, new ChatStreamListener() {
                @Override
                public void onChunk(ChatChunk chunk) {
                    if (chunk.getContent() != null) {
                        content.append(chunk.getContent());
                    }
                }

                @Override
                public void onComplete() {
                }

                @Override
                public void onError(Throwable e) {
                }
            });
        } catch (IOException | JsonParseException e) {
            // 取消与超时在 OkHttp 中都表现为 IOException，由上层按取消标志区分
            throw new LlmException("同步请求异常: " + e.getMessage(), e);
        }
        return content.toString();
    }

    /**
     * 构建 OpenAI 兼容格式的请求体。
     * 手动拼 JsonObject 而不是直接序列化对象，避免枚举格式错误和多余内部字段；
     * 值为 null 的可选字段不放进请求体，避免服务端校验失败。
     */
    private JsonObject buildRequestBody(ChatRequest request) {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", request.getModel());
        requestBody.addProperty("stream", request.isStream());

        JsonArray messages = new JsonArray();
        for (ChatMessage message : request.getMessages()) {
            JsonObject messageObj = new JsonObject();
            messageObj.addProperty("role", message.getRole().getValue());
            messageObj.addProperty("content", message.getContent());
            messages.add(messageObj);
        }
        requestBody.add("messages", messages);

        // 思考开关的参数格式各家不同，由 provider 翻译成对应格式
        provider.applyThinkingParams(requestBody, request.getEnableThinking());
        if (request.getTemperature() != null) {
            requestBody.addProperty("temperature", request.getTemperature());
        }
        return requestBody;
    }

    /**
     * 逐行读取 SSE 流，解析后回调 listener
     */
    private void readStream(ResponseBody body, ChatStreamListener listener) throws IOException {
        // SseParser 有跨行状态，不是线程安全的，每次调用新建
        SseParser parser = new SseParser();
        BufferedSource source = body.source();
        while (true) {
            String line = source.readUtf8Line();
            if (line == null) {
                // 服务端未发送 [DONE] 就断开连接，视为正常结束
                listener.onComplete();
                return;
            }
            for (SseEvent event : parser.parse(line)) {
                if ("[DONE]".equals(event.getData())) {
                    listener.onComplete();
                    return;
                }
                ChatChunk chunk = mapToChunk(event.getData());
                if (chunk != null) {
                    listener.onChunk(chunk);
                }
            }
        }
    }

    /**
     * 把 OpenAI 格式的 chunk JSON 映射成 ChatChunk，无有效内容的帧返回 null（由上层过滤）
     */
    private ChatChunk mapToChunk(String data) {
        JsonObject obj = JsonParser.parseString(data).getAsJsonObject();
        ChatChunk.ChatChunkBuilder builder = ChatChunk.builder();

        // 顶层 usage，通常只有最后一帧携带
        JsonElement usageElement = obj.get("usage");
        if (usageElement != null && usageElement.isJsonObject()) {
            JsonObject usage = usageElement.getAsJsonObject();
            builder.usage(Usage.builder()
                    .promptTokens(getInt(usage, "prompt_tokens"))
                    .completionTokens(getInt(usage, "completion_tokens"))
                    .totalTokens(getInt(usage, "total_tokens"))
                    .build());
        }

        JsonElement choicesElement = obj.get("choices");
        if (choicesElement != null && choicesElement.isJsonArray()) {
            JsonArray choices = choicesElement.getAsJsonArray();
            if (!choices.isEmpty()) {
                JsonObject choice = choices.get(0).getAsJsonObject();

                JsonElement deltaElement = choice.get("delta");
                if (deltaElement != null && deltaElement.isJsonObject()) {
                    JsonObject delta = deltaElement.getAsJsonObject();
                    builder.content(getString(delta, "content"));
                    // DeepSeek 的思考内容字段名
                    builder.reasoningContent(getString(delta, "reasoning_content"));
                }

                // finish_reason 只在最后一帧出现，为 null 时不要兜底成 UNKNOWN，
                // 否则空帧过滤会失效
                String finishReason = getString(choice, "finish_reason");
                if (finishReason != null) {
                    builder.finishReason(FinishReason.from(finishReason));
                }
            }
        }

        ChatChunk chunk = builder.build();
        boolean empty = chunk.getContent() == null
                && chunk.getReasoningContent() == null
                && chunk.getFinishReason() == null
                && chunk.getUsage() == null;
        return empty ? null : chunk;
    }

    private String getString(JsonObject obj, String key) {
        JsonElement element = obj.get(key);
        return element == null || element.isJsonNull() ? null : element.getAsString();
    }

    private Integer getInt(JsonObject obj, String key) {
        JsonElement element = obj.get(key);
        return element == null || element.isJsonNull() ? null : element.getAsInt();
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}