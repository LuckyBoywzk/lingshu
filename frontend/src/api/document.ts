/**
 * 知识库文档接口：管理后台的文档管理页
 * 与后端 com.xiaokan.knowledge.controller.KnowledgeDocumentController 对齐
 */
import { request } from './request'
import type { PageResult } from './knowledge'

/** 分块配置，与后端 ChunkConfigVO / DocumentDO.ChunkConfig 对齐 */
export interface ChunkConfig {
    /** 块大小 */
    chunkSize: number
    /** 重叠度 */
    overlap: number
    /** 可容忍倍数：最大容忍度 = chunkSize × tolerance */
    tolerance: number
    /** 表格每块数据行上限（仅 chunk-config 接口返回） */
    rowsPerChunk?: number
}

/** 文档状态，与后端 ChunkStatus 枚举对齐 */
export type DocumentStatus = 'pending' | 'processing' | 'completed' | 'failed'

/** 与后端 DocumentVO 对齐 */
export interface DocumentVO {
    id: string
    knowledgeBaseId: string
    /** 文件名 */
    name: string
    /** 存储对象 key（对象存储中的唯一标识） */
    storageKey: string
    /** 文件类型(pdf/md/txt/docx/xlsx/csv) */
    fileType: string
    /** 文件大小（字节） */
    fileSize: number
    /** 分块配置 */
    chunkConfig: ChunkConfig | null
    /** 分块数量（分块完成后回填） */
    chunkCount: number | null
    /** 处理状态 */
    status: DocumentStatus
    /** 失败原因 */
    errorMsg: string | null
    /** yyyy-MM-dd HH:mm:ss */
    createTime: string
    /** yyyy-MM-dd HH:mm:ss */
    updateTime: string
}

/** 列表分页查询参数，与后端 DocumentPageRequest（继承 Page）对齐 */
export interface DocumentListParams {
    /** 页码，从 1 开始 */
    current: number
    /** 每页条数 */
    size: number
    /** 搜索关键词，匹配文档名称；空串表示不过滤 */
    keyword?: string
}

/** 分页查询指定知识库的文档列表（按创建时间倒序） */
export function listDocuments(kbId: string, params: DocumentListParams): Promise<PageResult<DocumentVO>> {
    return request<PageResult<DocumentVO>>(`/api/knowledge/doc/list/${encodeURIComponent(kbId)}`, { params })
}

/** 获取文档上传默认分块配置 */
export function getChunkConfig(): Promise<ChunkConfig> {
    return request<ChunkConfig>('/api/knowledge/doc/chunk-config')
}

/**
 * 上传知识库文档（multipart：file + 分块配置表单字段）
 * 后端通过 Tika 检测真实 MIME，仅支持 pdf/md/txt/docx/xlsx/csv，单文件最大 50MB
 */
export function uploadDocument(kbId: string, file: File, config: ChunkConfig): Promise<DocumentVO> {
    const form = new FormData()
    form.append('file', file)
    form.append('chunkSize', String(config.chunkSize))
    form.append('overlap', String(config.overlap))
    form.append('tolerance', String(config.tolerance))
    return request<DocumentVO>(`/api/knowledge/doc/upload/${encodeURIComponent(kbId)}`, {
        method: 'POST',
        data: form,
        timeout: 120000,
    })
}

/**
 * 触发文档分块（异步处理：后端投递 RocketMQ 消息，由消费者解析、分块并回填状态）
 */
export function startChunk(id: string): Promise<void> {
    return request(`/api/knowledge/doc/startChunk/${encodeURIComponent(id)}`, { method: 'POST' })
}

/** 删除知识库文档（含分块与向量数据的清理预期） */
export function deleteDocument(id: string): Promise<void> {
    return request(`/api/knowledge/doc/${encodeURIComponent(id)}`, { method: 'DELETE' })
}
