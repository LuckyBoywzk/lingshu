package com.xiaokan.knowledge.chunking.parser.mineru;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * MinerU HTTP 客户端
 * <p>
 * 走「本地文件批量上传解析」链路，四个核心方法：
 * <ul>
 *   <li>{@link #requestUpload} 申请上传链接，返回 batch_id + 上传 URL</li>
 *   <li>{@link #uploadFile} 把文件字节 PUT 上传到 MinerU OSS</li>
 *   <li>{@link #queryResult} 查询任务状态（轮询用）</li>
 *   <li>{@link #downloadZip} 下载结果 zip 字节流</li>
 * </ul>
 * <p>
 * 鉴权：HTTP header {@code Authorization: Bearer <api-key>}（上传/下载用预签名 URL，无须鉴权头）
 */
@Slf4j
@Component
public class MinerUClient {

    private static final MediaType JSON_MEDIA = MediaType.parse("application/json; charset=utf-8");

    private final OkHttpClient httpClient = new OkHttpClient.Builder().build();
    private final MinerUProperties properties;

    public MinerUClient(MinerUProperties properties) {
        this.properties = properties;
    }

    /**
     * 申请上传链接（本地文件批量上传解析的第一步）
     * <p>
     * 只提交文件元信息（不带 url），MinerU 返回 batch_id 与预签名上传 URL；
     * 拿到 URL 后须调 {@link #uploadFile} 把文件字节 PUT 上去，MinerU 才会自动提交解析
     */
    public BatchUploadTicket requestUpload(BatchSubmitRequest request) {
        requireApiKey();

        JSONObject body = new JSONObject();
        body.set("enable_formula", request.enableFormula());
        body.set("enable_table", request.enableTable());
        body.set("language", request.language() == null ? "ch" : request.language());
        JSONObject file = new JSONObject();
        file.set("name", request.fileName());
        file.set("is_ocr", request.isOcr());
        file.set("data_id", request.dataId());
        body.set("files", JSONUtil.createArray().set(file));

        String url = properties.getApiUrl() + "/file-urls/batch";
        Request httpRequest = newJsonPost(url, body.toString());

        JSONObject root = executeAndParse(httpRequest, "requestUpload");
        ensureSuccess(root, "requestUpload");

        JSONObject data = root.getJSONObject("data");
        String batchId = data == null ? null : data.getStr("batch_id");
        if (batchId == null || batchId.isBlank()) {
            throw parseError("requestUpload 返回缺少 batch_id", root);
        }
        JSONArray fileUrls = data == null ? null : data.getJSONArray("file_urls");
        if (fileUrls == null || fileUrls.isEmpty()) {
            throw parseError("requestUpload 返回缺少 file_urls", root);
        }
        String uploadUrl = fileUrls.getStr(0);
        if (uploadUrl == null || uploadUrl.isBlank()) {
            throw parseError("requestUpload 返回的 file_urls[0] 为空", root);
        }

        log.info("MinerU 申请上传链接成功 batchId={} fileName={}", batchId, request.fileName());
        return new BatchUploadTicket(batchId, uploadUrl);
    }

    /**
     * 上传文件字节到 MinerU 预签名 URL（第二步）
     * <p>
     * 目标是 OSS 预签名 PUT 链接，按 MinerU 官方要求<b>不设 Content-Type、不带 Authorization</b>；
     * 上传成功后 MinerU 自动探测并提交解析任务，随后即可 {@link #queryResult} 轮询
     */
    public void uploadFile(String uploadUrl, byte[] content) {
        if (uploadUrl == null || uploadUrl.isBlank()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "uploadUrl 不能为空");
        }
        if (content == null || content.length == 0) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "上传字节不能为空");
        }
        // 预签名 PUT：body 无 Content-Type，不加 Authorization
        Request httpRequest = new Request.Builder()
                .url(uploadUrl)
                .put(RequestBody.create(content, (MediaType) null))
                .build();
        try (Response response = httpClient.newCall(httpRequest).execute()) {
            if (!response.isSuccessful()) {
                String body = readBodySafe(response);
                throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                        "MinerU uploadFile 失败 code=" + response.code() + " body=" + body);
            }
            log.info("MinerU 文件上传成功 size={}", content.length);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "MinerU uploadFile 网络异常: " + e.getMessage());
        }
    }

    /**
     * 查询任务状态
     */
    public MinerUStatus queryResult(String batchId) {
        requireApiKey();
        if (batchId == null || batchId.isBlank()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "batchId 不能为空");
        }

        // MinerU v4 按 batch_id 查询结果：batch_id 是路径段（/extract-results/batch/{batch_id}），不是查询参数
        String url = properties.getApiUrl() + "/extract-results/batch/" + batchId;
        Request httpRequest = newGet(url);

        JSONObject root = executeAndParse(httpRequest, "queryResult");
        ensureSuccess(root, "queryResult");

        JSONObject data = root.getJSONObject("data");
        JSONArray extractResult = data == null ? null : data.getJSONArray("extract_result");
        if (extractResult == null || extractResult.isEmpty()) {
            // 任务可能仍在排队，暂无 extract_result
            return new MinerUStatus(MinerUTaskState.RUNNING, null, null);
        }

        // 单文件提交，只取第一个
        JSONObject item = extractResult.getJSONObject(0);
        MinerUTaskState state = MinerUTaskState.parse(item.getStr("state"));
        String zipUrl = item.getStr("full_zip_url");
        String errMsg = item.getStr("err_msg");

        return new MinerUStatus(state, zipUrl, errMsg);
    }

    /**
     * 下载结果 zip 字节流
     * <p>
     * 此 URL 通常是一次性预签名 URL，有时效；拿到 {@link MinerUStatus#zipUrl()} 后立即下载
     */
    public byte[] downloadZip(String zipUrl) {
        if (zipUrl == null || zipUrl.isBlank()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "zipUrl 不能为空");
        }
        Request httpRequest = new Request.Builder().url(zipUrl).get().build();
        try (Response response = httpClient.newCall(httpRequest).execute()) {
            if (!response.isSuccessful()) {
                String body = readBodySafe(response);
                throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                        "MinerU downloadZip 失败 code=" + response.code() + " body=" + body);
            }
            ResponseBody body = response.body();
            if (body == null) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "MinerU downloadZip 响应体为空");
            }
            return body.bytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "MinerU downloadZip 网络异常: " + e.getMessage());
        }
    }

    // ============== private helpers ==============

    private void requireApiKey() {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                    "MinerU api-key 未配置，请设置 mineru.api-key 或环境变量 MINERU_API_KEY");
        }
    }

    private Request newJsonPost(String url, String jsonBody) {
        return new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + properties.getApiKey())
                .header("Content-Type", "application/json")
                .post(RequestBody.create(jsonBody, JSON_MEDIA))
                .build();
    }

    private Request newGet(String url) {
        return new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + properties.getApiKey())
                .get()
                .build();
    }

    private JSONObject executeAndParse(Request request, String opName) {
        try (Response response = httpClient.newCall(request).execute()) {
            String body = readBodySafe(response);
            if (!response.isSuccessful()) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                        String.format("MinerU %s HTTP 异常 code=%d, body=%s", opName, response.code(), body));
            }
            try {
                return JSONUtil.parseObj(body);
            } catch (Exception e) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                        "MinerU " + opName + " 响应非 JSON: " + body);
            }
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                    "MinerU " + opName + " 网络异常: " + e.getMessage());
        }
    }

    /**
     * 检查 MinerU 业务码，非 0 抛错
     * <p>
     * MinerU 标准响应格式 {@code {"code":0,"msg":"ok","data":{...}}}
     */
    private void ensureSuccess(JSONObject root, String opName) {
        int code = root.getInt("code", -1);
        if (code != 0) {
            String msg = root.getStr("msg", "unknown");
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                    String.format("MinerU %s 业务异常 code=%d msg=%s", opName, code, msg));
        }
    }

    private BusinessException parseError(String detail, JSONObject root) {
        return new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(),
                "MinerU " + detail + ", body=" + root);
    }

    private String readBodySafe(Response response) {
        try {
            ResponseBody body = response.body();
            return body == null ? "" : body.string();
        } catch (IOException e) {
            return "";
        }
    }
}
