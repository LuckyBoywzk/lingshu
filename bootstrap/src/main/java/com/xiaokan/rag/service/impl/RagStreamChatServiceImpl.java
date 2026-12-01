package com.xiaokan.rag.service.impl;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.xiaokan.rag.properties.ChatProperties;
import com.xiaokan.rag.service.RagStreamChatService;
import lombok.RequiredArgsConstructor;
import okhttp3.*;
import okio.BufferedSource;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RagStreamChatServiceImpl implements RagStreamChatService {

    private final ChatProperties chatProperties;

    @Override
    public void streamChat(String conversationId, Boolean isThinking, String message, SseEmitter sseEmitter) {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", chatProperties.getModel());
        JsonArray arr = new JsonArray();
        JsonObject messageObj = new JsonObject();
        messageObj.addProperty("role", "user");
        messageObj.addProperty("content", message);
        arr.add(messageObj);
        requestBody.add("messages", arr);
        requestBody.addProperty("stream", true);
        requestBody.addProperty("enable_thinking", isThinking);
        requestBody.addProperty("temperature", 0.5);
        requestBody.addProperty("apiKey", chatProperties.getApiKey());

        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.MINUTES)
                .build();

        Request request = new Request.Builder()
                .url(chatProperties.getUrl())
                .addHeader("Authorization", "Bearer " + chatProperties.getApiKey())
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(requestBody.toString(), MediaType.get("application/json")))
                .build();

        try {
            Response response = client.newCall(request).execute();
            ResponseBody body = response.body();
            BufferedSource source = body.source();
            while (true) {
                String line = source.readUtf8Line();
                if (line == null) {
                    break;
                }
                sseEmitter.send(line);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
