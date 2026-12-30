/**
 * 智能体提示词接口：AI 管理页
 * 与后端 com.xiaokan.rag.controller.AgentPromptController 对齐
 */
import { request } from './request'

/** 智能体类型，与后端 com.xiaokan.rag.enums.AgentPromptType 枚举对齐（0 系统内置 / 1 知识库） */
export type AgentKind = 0 | 1

/** 与后端 com.xiaokan.rag.controller.vo.AgentPromptVO 对齐 */
export interface AgentPromptVO {
    /** 主键 ID（雪花 ID，字符串存储） */
    id: string
    /** 智能体类型（0 系统内置智能体 / 1 知识库智能体） */
    kind: AgentKind
    /** 智能体提示词名称 */
    name: string
    /** 提示词正文 */
    content: string
    /** yyyy-MM-dd HH:mm:ss */
    createTime: string
    /** yyyy-MM-dd HH:mm:ss */
    updateTime: string
}

/** 智能体列表（全量，无分页） */
export function listAgentPrompts(): Promise<AgentPromptVO[]> {
    return request<AgentPromptVO[]>('/api/agent/prompt/list', { method: 'GET' })
}

/** 智能体详情 */
export function getAgentPrompt(id: string): Promise<AgentPromptVO> {
    return request<AgentPromptVO>(`/api/agent/prompt/${encodeURIComponent(id)}`, { method: 'GET' })
}
