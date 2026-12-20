package com.xiaokan.knowledge.chunking.parser.mineru;

/**
 * MinerU 申请上传链接接口的返回凭证（单文件）
 *
 * @param batchId   MinerU 分配的 batch_id，轮询/下载凭据
 * @param uploadUrl 文件上传目标 URL（预签名 PUT 链接，24h 有效），PUT 原始字节，无须鉴权头
 */
public record BatchUploadTicket(
        String batchId,
        String uploadUrl
) {
}
