package com.xiaokan.knowledge.chunking.parser.mineru;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * MinerU 解析服务配置，绑定到 application.yml 的 {@code mineru.*} 节
 */
@Configuration
@ConfigurationProperties("mineru")
@Data
public class MinerUProperties {

    /**
     * MinerU API 根地址（官方 SaaS 为 https://mineru.net/api/v4）
     */
    private String apiUrl = "https://mineru.net/api/v4";

    /**
     * API token，建议从环境变量 MINERU_API_KEY 注入
     */
    private String apiKey;

    /**
     * 轮询间隔（秒）
     */
    private int pollIntervalSeconds = 5;

    /**
     * 单任务超时（秒）
     */
    private int timeoutSeconds = 300;

    /**
     * 是否提取表格
     */
    private boolean enableTable = true;

    /**
     * 是否提取公式
     */
    private boolean enableFormula = true;

    /**
     * 是否强制 OCR（原生文本 PDF 不需要）
     * <p>
     * yaml 配置键为 {@code ocr} 而非 {@code is-ocr}（Lombok boolean 字段 getter 自动加 is 前缀）
     */
    private boolean ocr = false;

    /**
     * 语言代码，遵循 MinerU(PaddleOCR) 规范，默认 ch（中英文）
     */
    private String language = "ch";

    /**
     * 同时在跑的解析任务上限（本机信号量），防止打爆 MinerU
     */
    private int concurrencyLimit = 8;

    /**
     * 获取解析许可的最大等待时间（秒），超过即拒绝任务
     */
    private int maxWaitSeconds = 30;
}
