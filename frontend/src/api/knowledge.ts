/**
 * 知识库接口：管理后台的知识库列表
 */
import { request } from './request'

/** 与后端 com.xiaokan.knowledge.controller.vo.KnowledgeVO 对齐 */
export interface KnowledgeVO {
    id: string
    name: string
    /** 嵌入模型标识 */
    embeddingModel: string
    /** Collection 名称 */
    collectionName: string
    createBy: string
    updateBy: string
    /** yyyy-MM-dd HH:mm:ss */
    createTime: string
    /** yyyy-MM-dd HH:mm:ss */
    updateTime: string
}

/** 后端 MyBatis-Plus IPage 分页结构 */
export interface PageResult<T> {
    /** 当前页数据 */
    records: T[]
    /** 总条数 */
    total: number
    /** 每页条数 */
    size: number
    /** 当前页码（从 1 开始） */
    current: number
    /** 总页数 */
    pages: number
}

/** 列表分页查询参数，与后端 KnowledgePageRequest（继承 Page）对齐 */
export interface KnowledgeListParams {
    /** 页码，从 1 开始 */
    current: number
    /** 每页条数 */
    size: number
    /** 搜索关键词，匹配名称与 Collection 名称；空串表示不过滤 */
    keyword?: string
}

/** 分页查询知识库列表，按创建时间倒序 */
export function listKnowledgeBases(params: KnowledgeListParams): Promise<PageResult<KnowledgeVO>> {
    return request<PageResult<KnowledgeVO>>('/api/knowledge/list', { params })
}

/** 创建知识库请求体，与后端 CreateKnowledgeRequest 对齐 */
export interface CreateKnowledgePayload {
    name: string
    embeddingModel: string
    collectionName: string
}

/** 创建知识库，返回新知识库 ID */
export function createKnowledgeBase(payload: CreateKnowledgePayload): Promise<string> {
    return request<string>('/api/knowledge', { method: 'POST', data: payload })
}

/** 重命名知识库，与后端 UpdateKnowledgeRequest 对齐 */
export function renameKnowledgeBase(id: string, name: string): Promise<void> {
    return request(`/api/knowledge/${encodeURIComponent(id)}`, {
        method: 'PUT',
        data: { name },
    })
}

/** 删除知识库（后端逻辑删除） */
export function deleteKnowledgeBase(id: string): Promise<void> {
    return request(`/api/knowledge/${encodeURIComponent(id)}`, { method: 'DELETE' })
}
