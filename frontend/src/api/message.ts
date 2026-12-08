/**
 * 消息接口：会话聊天历史回显
 */
import { request } from './request'

/** 与后端 com.xiaokan.rag.controller.vo.MessageVO 对齐 */
export interface MessageVO {
  id: string
  /** 角色（user/assistant） */
  role: string
  /** 消息正文 */
  content: string
  /** 思考内容（仅 assistant，开启思考时才有） */
  reasoningContent?: string | null
  /** 思考耗时（仅 assistant，单位秒；未思考为 null 或 0） */
  reasoningTime?: number | null
  /** 结束原因（仅 assistant） */
  finishReason?: string | null
  /** 当前登录用户的反馈类型（1点赞/-1点踩，未反馈为 null 或缺失） */
  feedback?: number | null
  createTime: string
}

/** 会话聊天历史，按创建时间正序 */
export function listMessages(conversationId: string): Promise<MessageVO[]> {
  return request<MessageVO[]>(`/api/message/list?conversationId=${encodeURIComponent(conversationId)}`)
}

/** 消息点赞/取消点赞（再点一次取消，赞踩互斥自动切换，同步后端 t_message_feedback） */
export function likeMessage(messageId: string): Promise<void> {
  return request<void>(`/api/message/${encodeURIComponent(messageId)}/like`, { method: 'POST' })
}

/** 消息点踩/取消点踩（再点一次取消，赞踩互斥自动切换，同步后端 t_message_feedback） */
export function dislikeMessage(messageId: string): Promise<void> {
  return request<void>(`/api/message/${encodeURIComponent(messageId)}/dislike`, { method: 'POST' })
}
