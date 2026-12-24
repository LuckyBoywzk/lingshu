/**
 * 术语归一化字典接口：管理后台的术语字典页
 * 与后端 com.xiaokan.rag.controller.TermDictController 对齐
 */
import { request } from './request'
import type { PageResult } from './knowledge'

/** 与后端 com.xiaokan.rag.controller.vo.TermDictVO 对齐 */
export interface TermDictVO {
    /** 主键 ID（雪花 ID，字符串存储） */
    id: string
    /** 标准术语（归一化后的目标词） */
    standardTerm: string
    /** 来源词（用户输入中出现的原始词/同义词/缩写/黑话） */
    source: string
    /** 匹配优先级（同一 source 命中多条时按此字段取舍，越大越优先） */
    priority: number
    /** 状态（1 启用 / 0 停用，停用不参与改写） */
    status: number
    /** yyyy-MM-dd HH:mm:ss */
    createTime: string
    /** yyyy-MM-dd HH:mm:ss */
    updateTime: string
}

/** 列表分页查询参数，与后端 TermDictPageRequest（继承 Page）对齐 */
export interface TermDictListParams {
    /** 页码，从 1 开始 */
    current: number
    /** 每页条数 */
    size: number
    /** 搜索关键词，匹配来源词与标准术语；空串表示不过滤 */
    keyword?: string
}

/** 分页查询术语字典列表 */
export function listTermDicts(params: TermDictListParams): Promise<PageResult<TermDictVO>> {
    return request<PageResult<TermDictVO>>('/api/term/dict/list', { params })
}

/** 新增/编辑术语的请求体，与后端 Create/UpdateTermDictRequest 对齐 */
export interface TermDictPayload {
    standardTerm: string
    source: string
    priority: number
    status: number
}

/** 新增术语 */
export function createTermDict(payload: TermDictPayload): Promise<void> {
    return request('/api/term/dict', { method: 'POST', data: payload })
}

/** 编辑术语 */
export function updateTermDict(id: string, payload: TermDictPayload): Promise<void> {
    return request(`/api/term/dict/${encodeURIComponent(id)}`, { method: 'PUT', data: payload })
}

/** 删除术语（后端逻辑删除） */
export function deleteTermDict(id: string): Promise<void> {
    return request(`/api/term/dict/${encodeURIComponent(id)}`, { method: 'DELETE' })
}
