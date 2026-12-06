/**
 * 会话接口：左侧对话栏的会话列表、重命名、删除
 */
import { request } from './request'

/** 与后端 com.xiaokan.rag.controller.vo.ConversationVO 对齐 */
export interface ConversationVO {
  id: string
  title: string
  /** 会话状态（generating/finished/stopped/failed） */
  status: string
  createTime: string
}

/** 当前用户的会话列表，按创建时间倒序 */
export function listConversations(): Promise<ConversationVO[]> {
  return request<ConversationVO[]>('/api/conversation/list')
}

/** 会话重命名 */
export function renameConversation(id: string, title: string): Promise<void> {
  return request(`/api/conversation/${encodeURIComponent(id)}`, {
    method: 'PUT',
    data: { title },
  })
}

/** 删除会话（后端逻辑删除） */
export function deleteConversation(id: string): Promise<void> {
  return request(`/api/conversation/${encodeURIComponent(id)}`, {
    method: 'DELETE',
  })
}
