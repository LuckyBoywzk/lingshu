/**
 * 登录态存取模块
 *
 * 登录凭证采用 Cookie 模式（Sa-Token 自动读写），前端在 localStorage 中
 * 持久化用户信息，并以响应式 ref 对外暴露：组件直接依赖 currentUser
 * 驱动登录态 UI（侧栏登录入口、用户菜单等），登录/登出后界面即时更新；
 * cookie 与本地标志不同步时由 API 层的 401 兜底处理。
 */
import { ref } from 'vue'

export interface LoginUser {
  username: string
  avatar?: string
}

const STORAGE_KEY = 'lingshu_user'

/** 从 localStorage 恢复用户信息，损坏或缺失返回 null */
function readStoredUser(): LoginUser | null {
  const raw = localStorage.getItem(STORAGE_KEY)
  if (!raw) {
    return null
  }
  try {
    return JSON.parse(raw) as LoginUser
  } catch {
    return null
  }
}

/** 当前登录用户（响应式），未登录为 null；页面刷新时从 localStorage 恢复 */
export const currentUser = ref<LoginUser | null>(readStoredUser())

/** 读取当前登录用户，未登录返回 null */
export function getUser(): LoginUser | null {
  return currentUser.value
}

/** 登录成功后写入用户信息（同步更新响应式状态） */
export function setUser(user: LoginUser): void {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(user))
  currentUser.value = user
}

/** 清除登录态 */
export function clearSession(): void {
  localStorage.removeItem(STORAGE_KEY)
  currentUser.value = null
}
