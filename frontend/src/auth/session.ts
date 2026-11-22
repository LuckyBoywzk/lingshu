/**
 * 登录态存取模块
 *
 * 登录凭证采用 Cookie 模式（Sa-Token 自动读写），前端仅在
 * localStorage 中维护用户信息作为登录态标志，供路由守卫判断；
 * cookie 与该标志不同步时由 API 层的 401 兜底处理。
 */

export interface LoginUser {
  username: string
  avatar?: string
}

const STORAGE_KEY = 'lingshu_user'

/** 读取当前登录用户，未登录返回 null */
export function getUser(): LoginUser | null {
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

/** 登录成功后写入用户信息 */
export function setUser(user: LoginUser): void {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(user))
}

/** 清除登录态 */
export function clearSession(): void {
  localStorage.removeItem(STORAGE_KEY)
}
