package com.xiaokan.knowledge.chunking.parser.mineru;

/**
 * MinerU 任务状态快照
 *
 * @param state        当前状态
 * @param zipUrl       结果 zip 下载 URL，仅 DONE 时非空（一次性预签名 URL，有时效，拿到立即下载）
 * @param errorMessage 失败原因，仅 FAILED 时非空
 */
public record MinerUStatus(
        MinerUTaskState state,
        String zipUrl,
        String errorMessage
) {

    public boolean completed() {
        return state == MinerUTaskState.DONE;
    }

    public boolean failed() {
        return state == MinerUTaskState.FAILED;
    }
}
