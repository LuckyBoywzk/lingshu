/**
 * 流式对话接口：SSE 连接封装 + 取消生成
 *
 * 后端协议（见 com.xiaokan.rag.sse.ChatEventType）：
 * - 连接必须以 finish / error / canceled 三者之一收尾，其余按传输层异常处理
 * - 认证为 Sa-Token Cookie 模式，同源代理下 EventSource 自动携带 cookie
 */
import { request } from './request'

/** meta 事件 payload：会话/消息 ID 与兜底标题 */
export interface MetaEvent {
  conversationId: string
  messageId: string
  title: string
}

/** reasoning / message 事件共用 payload：增量文本 */
export interface DeltaEvent {
  content: string
}

/** finish 事件 payload：结束原因、本次 assistant 回复消息 ID、最终标题、token 用量 */
export interface FinishEvent {
  finishReason: string
  messageId: string
  title: string
  promptTokens: number
  completionTokens: number
  totalTokens: number
}

/** canceled 事件 payload：本次 assistant 回复消息 ID */
export interface CanceledEvent {
  messageId: string
}

/** error 事件 payload */
export interface ErrorEvent {
  code: number
  message: string
}

/** SSE 各事件的回调集合，均可选 */
export interface ChatStreamHandlers {
  onMeta?: (event: MetaEvent) => void
  onReasoning?: (event: DeltaEvent) => void
  onMessage?: (event: DeltaEvent) => void
  onFinish?: (event: FinishEvent) => void
  onError?: (event: ErrorEvent) => void
  onCanceled?: (event: CanceledEvent) => void
  /** 传输层异常（断线等），未收到终态事件时由调用方兜底 */
  onTransportError?: () => void
}

export interface ChatStreamParams {
  /** 会话 ID，为空表示新建会话 */
  conversationId?: string
  /** 是否开启深度思考模式 */
  isThinking: boolean
  /** 用户消息 */
  message: string
}

/**
 * 建立流式对话 SSE 连接
 * @returns EventSource 实例，调用方持有引用用于断开
 */
export function connectChatStream(params: ChatStreamParams, handlers: ChatStreamHandlers): EventSource {
  const query = new URLSearchParams()
  if (params.conversationId) {
    query.set('conversationId', params.conversationId)
  }
  query.set('isThinking', String(params.isThinking))
  query.set('message', params.message)

  const source = new EventSource(`/api/rag/chat?${query.toString()}`)

  source.addEventListener('meta', (e) => handlers.onMeta?.(parseData<MetaEvent>(e)))
  source.addEventListener('reasoning', (e) => handlers.onReasoning?.(parseData<DeltaEvent>(e)))
  source.addEventListener('message', (e) => handlers.onMessage?.(parseData<DeltaEvent>(e)))
  source.addEventListener('finish', (e) => handlers.onFinish?.(parseData<FinishEvent>(e)))
  source.addEventListener('error', (e) => handlers.onError?.(parseData<ErrorEvent>(e as MessageEvent)))
  source.addEventListener('canceled', (e) => handlers.onCanceled?.(parseData<CanceledEvent>(e)))

  // EventSource 断线会自动重连，流式对话场景必须手动关闭避免重复生成
  source.onerror = () => handlers.onTransportError?.()

  return source
}

/**
 * 取消进行中的生成任务。
 * 任务不存在或已结束时后端返回 false，调用方需容忍该竞态
 */
export function cancelChat(conversationId: string): Promise<boolean> {
  return request<boolean>(`/api/rag/chat/cancel?conversationId=${encodeURIComponent(conversationId)}`, {
    method: 'POST',
  })
}

/** 解析 SSE data 字段（后端统一序列化为 JSON） */
function parseData<T>(event: MessageEvent): T {
  return JSON.parse(event.data) as T
}
