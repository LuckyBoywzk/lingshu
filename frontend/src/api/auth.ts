/**
 * 认证接口
 */
import { clearSession, setUser, type LoginUser } from '@/auth/session'
import { request } from './request'

/** 与后端 LoginVO 对齐的登录响应 */
interface LoginVO {
  username: string
  token: string
  avatar?: string
}

/** 用户名密码登录，成功后写入本地登录态并返回用户信息 */
export async function login(username: string, password: string): Promise<LoginUser> {
  const vo = await request<LoginVO>('/api/auth/login', {
    method: 'POST',
    data: { username, password },
  })
  const user: LoginUser = { username: vo.username, avatar: vo.avatar }
  setUser(user)
  return user
}

/** 退出登录：调用后端登出接口并清除本地登录态 */
export async function logout(): Promise<void> {
  await request<null>('/api/auth/logout', { method: 'POST' })
  clearSession()
}
