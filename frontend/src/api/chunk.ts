/**
 * 知识库文档分块接口：管理后台的分块列表页
 * 与后端 com.xiaokan.knowledge.controller.KnowledgeChunkController 对齐
 */
import { request } from './request'
import type { PageResult } from './knowledge'

/** 与后端 ChunkVO 对齐 */
export interface ChunkVO {
    id: string
    documentId: string
    knowledgeBaseId: string
    /** 块在文档内的序号（从 0 开始，保序） */
    chunkIndex: number
    /** 块文本（文档原貌展示文本） */
    content: string
    /** 向量文本（章节前缀 + 检索正文，与展示文本不同，重建向量取此列） */
    embeddingText: string
    /** 块 token 数（可空，向量化阶段回填） */
    tokenCount: number | null
    /** yyyy-MM-dd HH:mm:ss */
    createTime: string
}

/** 分块分页查询参数，与后端 ChunkPageRequest（继承 Page）对齐 */
export interface ChunkListParams {
    /** 页码，从 1 开始 */
    current: number
    /** 每页条数 */
    size: number
    /** 搜索关键词，匹配分块内容；空串表示不过滤 */
    keyword?: string
}

/** 分页查询指定文档的分块列表（按 chunkIndex 保序） */
export function listChunks(docId: string, params: ChunkListParams): Promise<PageResult<ChunkVO>> {
    return request<PageResult<ChunkVO>>(`/api/document/chunk/list/${encodeURIComponent(docId)}`, { params })
}
