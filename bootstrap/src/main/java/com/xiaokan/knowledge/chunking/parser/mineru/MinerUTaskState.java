package com.xiaokan.knowledge.chunking.parser.mineru;

/**
 * MinerU 任务状态
 * <p>
 * 与 MinerU 返回的 {@code state} 字段映射：
 * waiting-file / pending / running / converting → RUNNING；done → DONE；failed → FAILED；
 * 无法识别的状态 → UNKNOWN（视为 running 继续轮询）
 */
public enum MinerUTaskState {
    RUNNING,
    DONE,
    FAILED,
    UNKNOWN;

    /**
     * 从 MinerU 字段值映射到枚举
     */
    public static MinerUTaskState parse(String raw) {
        if (raw == null) {
            return UNKNOWN;
        }
        return switch (raw.toLowerCase()) {
            case "done", "success", "succeeded", "completed" -> DONE;
            case "failed", "fail", "error" -> FAILED;
            case "waiting-file", "pending", "running", "converting", "queueing", "queue" -> RUNNING;
            default -> UNKNOWN;
        };
    }
}
