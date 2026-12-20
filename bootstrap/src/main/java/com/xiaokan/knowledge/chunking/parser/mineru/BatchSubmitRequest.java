package com.xiaokan.knowledge.chunking.parser.mineru;

/**
 * MinerU 申请上传链接的请求体（单文件，走官方「本地文件批量上传解析」链路）
 *
 * @param fileName      文件名，必须带正确扩展名，MinerU 靠它识别格式
 * @param dataId        调用方业务标识（文档 ID），从结果里回看
 * @param isOcr         是否强制 OCR
 * @param enableTable   是否提取表格
 * @param enableFormula 是否提取公式
 * @param language      语言代码，遵循 MinerU(PaddleOCR) 规范，如 ch / en
 */
public record BatchSubmitRequest(
        String fileName,
        String dataId,
        boolean isOcr,
        boolean enableTable,
        boolean enableFormula,
        String language
) {
}
