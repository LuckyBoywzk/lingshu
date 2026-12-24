/**
 * axios 封装：统一解包后端 Result 结构，业务失败抛出带 message 的异常
 */
import axios from 'axios'
import { clearSession } from '@/auth/session'
import { openLoginModal } from '@/auth/loginModal'

/** 与后端 com.xiaokan.common.Result 对齐的统一响应结构（code 为字符串错误码，"0" 表示成功） */
interface Result<T = unknown> {
  code: string
  msg: string
  data: T
}

const SUCCESS_CODE = '0'
const UNAUTHORIZED_CODE = 'A010100'

/** 业务错误：code 非 "0"，message 为后端透出的提示 */
export class ApiError extends Error {
  code: string

  constructor(code: string, msg: string) {
    super(msg)
    this.code = code
  }
}

/** 请求选项 */
export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE' | 'PATCH'
  data?: unknown
  /** 查询参数（GET 场景），由 axios 序列化为 URL 查询串 */
  params?: object
  /** 请求超时毫秒数，默认 10000（大文件上传等慢请求可调大） */
  timeout?: number
}

const http = axios.create({
  timeout: 10000,
  // HTTP 层错误不抛出，统一在业务层按 Result.code 判定
  validateStatus: () => true,
})

export async function request<T>(url: string, options: RequestOptions = {}): Promise<T> {
  let res
  try {
    res = await http.request<Result<T>>({ url, ...options })
  } catch {
    // 网络错误/超时（axios 只有在无法拿到响应时才会走到这里）
    // '-1' 为前端本地哨兵码，不会与后端 A/B/C 错误码冲突
    throw new ApiError('-1', '网络异常，请稍后重试')
  }

  const body = res.data

  // 响应不是预期的 Result 结构（如代理返回的 HTML 错误页）
  if (!body || typeof body !== 'object' || typeof body.code !== 'string') {
    throw new ApiError(String(res.status), `请求失败（HTTP ${res.status}）`)
  }

  // 未登录/登录过期：清除本地登录态并弹出登录弹窗，用户停留在当前页面
  if (body.code === UNAUTHORIZED_CODE) {
    clearSession()
    openLoginModal()
    throw new ApiError(body.code, body.msg || '未登录或登录已过期')
  }

  if (body.code !== SUCCESS_CODE) {
    throw new ApiError(body.code, body.msg || '请求失败')
  }

  return body.data
}
