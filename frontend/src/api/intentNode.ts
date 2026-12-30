/**
 * 意图树接口：管理后台的意图节点页
 * 与后端 com.xiaokan.rag.controller.IntentNodeController 对齐
 */
import { request } from './request'
import type { PageResult } from './knowledge'

/** 意图类型，与后端 com.xiaokan.rag.enums.IntentType 枚举对齐（0 系统内置 / 1 知识库） */
export type IntentKind = 0 | 1

/** 意图类型下拉选项（CommonSelect 取字符串值，提交时转数字） */
export const INTENT_KIND_OPTIONS: { value: string; label: string }[] = [
    { value: '0', label: '系统内置意图' },
    { value: '1', label: '知识库意图' },
]

/** 意图类型展示文案：未知值按系统内置兜底 */
export function intentKindText(kind: number | null | undefined): string {
    return kind === 1 ? '知识库意图' : '系统内置意图'
}

/** 与后端 com.xiaokan.rag.controller.vo.IntentTreeVO 对齐 */
export interface IntentTreeVO {
    /** 主键 ID（雪花 ID，字符串存储） */
    id: string
    /** 意图唯一标识（父子关联与识别结果均用它表达，如 kb_qa/chitchat） */
    intentCode: string
    /** 意图类型（0 系统内置意图 / 1 知识库意图，知识库意图命中才触发知识库检索） */
    kind: IntentKind
    /** 意图展示名称 */
    name: string
    /** 层级（1 为根节点，向下递增） */
    level: number
    /** 父节点 intentCode（根节点为 null） */
    parentCode: string | null
    /** 意图语义描述（LLM 分类时的判断依据） */
    description: string | null
    /** 示例问题（JSON 数组字符串，LLM 分类的 few-shot 素材） */
    examples: string | null
    /** 同级排序（越小越靠前） */
    sortOrder: number
    /** 是否启用（1 启用 / 0 停用，停用不参与意图识别） */
    enabled: number
    /** yyyy-MM-dd HH:mm:ss */
    createTime: string
    /** yyyy-MM-dd HH:mm:ss */
    updateTime: string
    /** 子节点 */
    children: IntentTreeVO[] | null
}

/** 查询意图树（后端已按 parentCode 组装为树结构） */
export function getIntentTree(): Promise<IntentTreeVO[]> {
    return request<IntentTreeVO[]>('/api/intent/tree', { method: 'GET' })
}

/** 新增意图节点请求体，与后端 CreateIntentTreeRequest 对齐 */
export interface IntentNodeCreatePayload {
    intentCode: string
    /** 意图类型（0 系统内置 / 1 知识库），缺省由后端兜底为 0 */
    kind: IntentKind
    name: string
    /** 根节点传 1，子节点为父节点 level + 1 */
    level: number
    /** 根节点传 null */
    parentCode: string | null
    description: string
    /** 示例问题，JSON 数组字符串 */
    examples: string
    sortOrder: number
    /** 1 启用 / 0 停用 */
    enabled: number
}

/** 新增意图节点（根节点或挂在指定父节点下） */
export function createIntentNode(payload: IntentNodeCreatePayload): Promise<void> {
    return request('/api/intent/tree', { method: 'POST', data: payload })
}

/** 更新意图节点请求体，与后端 UpdateIntentTreeRequest 对齐（全字段更新，含改父节点/层级） */
export type IntentNodeUpdatePayload = IntentNodeCreatePayload

/** 更新意图节点 */
export function updateIntentNode(id: string, payload: IntentNodeUpdatePayload): Promise<void> {
    return request(`/api/intent/tree/${encodeURIComponent(id)}`, { method: 'PUT', data: payload })
}

/** 删除意图节点（后端逻辑删除） */
export function deleteIntentNode(id: string): Promise<void> {
    return request(`/api/intent/tree/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

/** 与后端 com.xiaokan.rag.controller.vo.IntentNodeVO 对齐（平铺列表行，无 children） */
export interface IntentNodeVO {
    /** 主键 ID（雪花 ID，字符串存储） */
    id: string
    /** 意图唯一标识（父子关联与识别结果均用它表达，如 kb_qa/chitchat） */
    intentCode: string
    /** 意图类型（0 系统内置意图 / 1 知识库意图，知识库意图命中才触发知识库检索） */
    kind: IntentKind
    /** 意图展示名称 */
    name: string
    /** 层级（1 为根节点，向下递增） */
    level: number
    /** 父节点 intentCode（根节点为 null） */
    parentCode: string | null
    /** 意图语义描述（LLM 分类时的判断依据） */
    description: string | null
    /** 示例问题（JSON 数组字符串，LLM 分类的 few-shot 素材） */
    examples: string | null
    /** 同级排序（越小越靠前） */
    sortOrder: number
    /** 是否启用（1 启用 / 0 停用，停用不参与意图识别） */
    enabled: number
    /** yyyy-MM-dd HH:mm:ss */
    createTime: string
    /** yyyy-MM-dd HH:mm:ss */
    updateTime: string
}

/** 列表分页查询参数，与后端 IntentNodePageRequest（继承 Page + keyword）对齐 */
export interface IntentNodeListParams {
    /** 页码，从 1 开始 */
    current: number
    /** 每页条数 */
    size: number
    /** 搜索关键词，空串表示不过滤 */
    keyword?: string
}

/** 分页查询意图节点列表 */
export function listIntentNodes(params: IntentNodeListParams): Promise<PageResult<IntentNodeVO>> {
    return request<PageResult<IntentNodeVO>>('/api/intent/node/list', { params })
}
