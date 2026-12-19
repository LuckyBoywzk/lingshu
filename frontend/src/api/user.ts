/**
 * 用户管理接口：管理后台的用户列表页
 * 与后端 com.xiaokan.user.controller.UserController 对齐（全部要求 admin 角色）
 */
import { request } from './request'
import type { PageResult } from './knowledge'

/** 与后端 com.xiaokan.user.controller.vo.UserVO 对齐 */
export interface UserVO {
    /** 用户 ID（雪花 ID，字符串存储） */
    id: string
    username: string
    /** 用户角色（admin/user） */
    role: string
    avatar: string | null
    /** yyyy-MM-dd HH:mm:ss */
    createTime: string
    /** yyyy-MM-dd HH:mm:ss */
    updateTime: string
}

/** 列表分页查询参数，与后端 UserPageRequest（继承 Page）对齐 */
export interface UserListParams {
    /** 页码，从 1 开始 */
    current: number
    /** 每页条数 */
    size: number
    /** 搜索关键词，匹配用户名与角色；空串表示不过滤 */
    keyword?: string
}

/** 分页查询用户列表，按创建时间升序 */
export function listUsers(params: UserListParams): Promise<PageResult<UserVO>> {
    return request<PageResult<UserVO>>('/api/user/list', { params })
}

/** 新增用户请求体，与后端 AddUserRequest 对齐 */
export interface AddUserPayload {
    username: string
    password: string
    role: string
}

/** 新增用户（用户名唯一性由后端校验） */
export function addUser(payload: AddUserPayload): Promise<void> {
    return request('/api/user/add', { method: 'POST', data: payload })
}

/** 编辑用户请求体，与后端 UpdateUserRequest 对齐（重置密码 / 调整角色） */
export interface UpdateUserPayload {
    password: string
    role: string
}

/** 编辑用户 */
export function updateUser(id: string, payload: UpdateUserPayload): Promise<void> {
    return request(`/api/user/${encodeURIComponent(id)}`, { method: 'PUT', data: payload })
}

/** 删除用户（后端逻辑删除） */
export function deleteUser(id: string): Promise<void> {
    return request(`/api/user/${encodeURIComponent(id)}`, { method: 'DELETE' })
}
