<script setup lang="ts">
/**
 * 管理后台 · 用户列表页
 *
 * 页头（新增用户）+ 单一主卡片（搜索 + 结构化列表 + 底部分页）。
 * 数据来源：GET /api/user/list（服务端分页 + keyword 过滤，按创建时间升序）。
 * 行内操作：编辑（重置密码/调整角色）、删除（DELETE，逻辑删除）。
 * 视觉与结构复用知识库列表页的设计体系，仅数据层不同。
 */
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import AdminPageHead from './AdminPageHead.vue'
import CommonPagination from '@/components/CommonPagination.vue'
import { listUsers, type UserVO } from '@/api/user'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'
import UserCreateModal from './UserCreateModal.vue'
import UserEditModal from './UserEditModal.vue'
import UserDeleteModal from './UserDeleteModal.vue'

/** 当前页用户列表（来自后端接口） */
const userList = ref<UserVO[]>([])

/** 加载态与错误态：加载中显示加载占位，失败显示错误空态 */
const loading = ref(false)
const loadError = ref('')

/** 分页与搜索状态：keyword 变化防抖后由服务端过滤 */
const page = ref(1)
const pageSize = ref(5)
const keyword = ref('')
const total = ref(0)

/** 搜索框引用：供全局「/」快捷键聚焦 */
const searchInput = ref<HTMLInputElement | null>(null)

/** 全局「/」快捷键聚焦搜索框；目标已在输入控件内时不抢占焦点 */
function onGlobalKeydown(e: KeyboardEvent): void {
  if (e.key !== '/' || e.ctrlKey || e.metaKey || e.altKey) return
  const target = e.target as HTMLElement | null
  if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.isContentEditable)) return
  e.preventDefault()
  searchInput.value?.focus()
}

onMounted(() => window.addEventListener('keydown', onGlobalKeydown))
onUnmounted(() => window.removeEventListener('keydown', onGlobalKeydown))

/** 拉取用户列表：失败时保留旧数据并 toast 提示，列表区显示错误空态 */
async function loadUsers(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const result = await listUsers({
      current: page.value,
      size: pageSize.value,
      keyword: keyword.value.trim(),
    })
    userList.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (err) {
    loadError.value = err instanceof ApiError ? err.message : '用户列表加载失败'
    showToast(loadError.value, 'error')
  } finally {
    loading.value = false
  }
}

onMounted(loadUsers)

/** 搜索关键词防抖（400ms）触发服务端过滤，重置回第 1 页 */
let searchTimer: ReturnType<typeof setTimeout> | null = null
watch(keyword, () => {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    page.value = 1
    loadUsers()
  }, 400)
})

/** 页码 / 条数变化：重新拉取（条数切换由分页组件重置回第 1 页） */
watch([page, pageSize], loadUsers)

/** 搜索按钮触发（Enter）：跳过防抖立即搜索 */
function handleSearch(): void {
  if (searchTimer) clearTimeout(searchTimer)
  page.value = 1
  loadUsers()
}

/** 清空搜索：还原完整列表 */
function clearSearch(): void {
  if (!keyword.value) return
  if (searchTimer) clearTimeout(searchTimer)
  keyword.value = ''
  page.value = 1
  loadUsers()
}

/** 加载失败后的重试 */
function retryLoad(): void {
  loadUsers()
}

/** 刷新按钮：请求期间图标持续旋转；响应过快时补足最小旋转时长，保证动画完整可见后平滑停止 */
const MIN_SPIN_MS = 600
const spinning = ref(false)
let spinTimer: ReturnType<typeof setTimeout> | undefined
const refreshing = computed(() => loading.value || spinning.value)

async function handleRefresh(): Promise<void> {
  spinning.value = true
  const startedAt = Date.now()
  await loadUsers()
  const remain = MIN_SPIN_MS - (Date.now() - startedAt)
  if (spinTimer) clearTimeout(spinTimer)
  spinTimer = setTimeout(() => {
    spinning.value = false
  }, Math.max(remain, 0))
}

/** 角色徽章样式：管理员主色，普通用户中性灰 */
function roleCls(role: string): string {
  return role === 'admin' ? 'role-admin' : 'role-user'
}

/** 头像加载失败：隐藏图片，回退到首字母默认头像 */
function onAvatarError(e: Event): void {
  (e.target as HTMLImageElement).style.display = 'none'
}

/* ===== 新增用户 ===== */

/** 新增用户弹窗显隐 */
const createOpen = ref(false)

/** 创建成功：回到第 1 页刷新（列表按创建时间升序，新用户按页码可见） */
function handleCreated(): void {
  showToast('用户创建成功')
  page.value = 1
  loadUsers()
}

/* ===== 编辑用户 ===== */

/** 编辑弹窗显隐与目标条目 */
const editOpen = ref(false)
const activeUser = ref<UserVO | null>(null)

/** 编辑：打开弹窗（id 缺失时不发起无效请求） */
function handleEdit(user: UserVO): void {
  if (!user.id) {
    showToast('该用户缺少 ID，无法编辑', 'error')
    return
  }
  activeUser.value = user
  editOpen.value = true
}

/** 编辑成功：提示并刷新当前页 */
function handleEdited(): void {
  showToast('用户编辑成功')
  loadUsers()
}

/* ===== 删除用户 ===== */

/** 删除弹窗显隐与目标条目 */
const deleteOpen = ref(false)

/** 删除：打开确认弹窗（id 缺失时不发起无效请求） */
function handleDelete(user: UserVO): void {
  if (!user.id) {
    showToast('该用户缺少 ID，无法删除', 'error')
    return
  }
  activeUser.value = user
  deleteOpen.value = true
}

/** 删除成功：提示并刷新；当前页删空且不在第 1 页时回退一页 */
function handleDeleted(): void {
  showToast('用户删除成功')
  if (userList.value.length === 1 && page.value > 1) page.value -= 1
  else loadUsers()
}
</script>

<template>
  <div class="adm-page">
    <!-- 顶部标题区 -->
    <AdminPageHead title="用户列表" desc="管理系统用户账号、角色与登录凭证">
      <button class="adm-btn adm-btn-primary" type="button" @click="createOpen = true">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
          <line x1="12" y1="5" x2="12" y2="19" />
          <line x1="5" y1="12" x2="19" y2="12" />
        </svg>
        新增用户
      </button>
    </AdminPageHead>

    <!-- 主卡片：搜索 + 列表 + 分页整合在同一容器 -->
    <div class="adm-grid">
      <article class="adm-card adm-span-12 users-card">
        <!-- 卡片顶部工具栏 -->
        <div class="users-toolbar">
          <div class="users-search">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            <input
                v-model="keyword"
                ref="searchInput"
                class="users-search-input"
                type="text"
                placeholder="搜索用户名或角色..."
                aria-label="搜索用户名或角色"
                @keydown.enter="handleSearch"
            />
            <kbd v-if="!keyword" class="users-kbd" aria-hidden="true">/</kbd>
            <button v-if="keyword" class="users-search-clear" type="button" title="清空搜索" aria-label="清空搜索" @click="clearSearch">
              <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                <line x1="6" y1="6" x2="18" y2="18" />
                <line x1="18" y1="6" x2="6" y2="18" />
              </svg>
            </button>
          </div>
          <button
              class="users-refresh-btn"
              :class="{ loading: refreshing }"
              type="button"
              :disabled="refreshing"
              aria-label="刷新用户列表"
              @click="handleRefresh"
          >
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M21 12a9 9 0 1 1-2.64-6.36" />
              <polyline points="21 3 21 9 15 9" />
            </svg>
            刷新
          </button>
        </div>

        <!-- 列表视图：12 栅格结构化表格 -->
        <template v-if="!loading && !loadError && userList.length">
          <div class="users-thead users-grid">
            <span>用户信息</span>
            <span>角色</span>
            <span>创建与更新</span>
            <span class="users-th-right">操作</span>
          </div>

          <ul class="users-list">
            <li v-for="(u, index) in userList" :key="u.id || `user-${index}`" class="users-row users-grid">
              <!-- 用户信息：优先展示用户头像，缺失/加载失败回退首字母默认头像 -->
              <div class="users-info">
                <span class="users-avatar" aria-hidden="true">
                  {{ (u.username || '?').slice(0, 1).toUpperCase() }}
                  <img
                      v-if="u.avatar"
                      class="users-avatar-img"
                      :src="u.avatar"
                      alt=""
                      @error="onAvatarError"
                  />
                </span>
                <div class="users-info-text">
                  <div class="users-name-row">
                    <p class="users-name" :title="u.username">{{ u.username }}</p>
                    <span v-if="u.role === 'admin'" class="users-name-badge">超级管理员</span>
                  </div>
                </div>
              </div>

              <!-- 角色：独立区块 -->
              <div class="users-role-col">
                <span class="users-role" :class="roleCls(u.role)">
                  <i class="users-role-dot" aria-hidden="true"></i>
                  {{ u.role || '未分配' }}
                </span>
              </div>

              <!-- 创建与更新：时钟图标 + 标签 + 时间 -->
              <div class="users-time">
                <p>
                  <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <circle cx="12" cy="12" r="9" />
                    <polyline points="12 7 12 12 15.5 13.5" />
                  </svg>
                  创建 {{ u.createTime }}
                </p>
                <p>
                  <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <circle cx="12" cy="12" r="9" />
                    <polyline points="12 7 12 12 15.5 13.5" />
                  </svg>
                  更新 {{ u.updateTime }}
                </p>
              </div>

              <!-- 操作区 -->
              <div class="users-actions">
                <button class="users-icon-btn users-icon-primary" type="button" title="编辑" aria-label="编辑" @click="handleEdit(u)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M17 3a2.85 2.85 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z" />
                  </svg>
                </button>
                <button class="users-icon-btn users-icon-danger" type="button" title="删除" aria-label="删除" @click="handleDelete(u)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M3 6h18" />
                    <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
                    <path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
                  </svg>
                </button>
              </div>
            </li>
          </ul>
        </template>

        <!-- 加载中 -->
        <div v-else-if="loading" class="users-empty" role="status" aria-label="加载中">
          <span class="users-loading-spinner" aria-hidden="true"></span>
          <p class="users-empty-title">正在加载用户列表…</p>
        </div>

        <!-- 加载失败：错误空态引导重试 -->
        <div v-else-if="loadError" class="users-empty" role="alert">
          <p class="users-empty-title">用户列表加载失败：{{ loadError }}</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="retryLoad">重新加载</button>
        </div>

        <!-- 搜索无结果空态 -->
        <div v-else-if="keyword.trim()" class="users-empty">
          <p class="users-empty-title">未找到匹配的用户</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="clearSearch">清空搜索</button>
        </div>

        <!-- 无用户空态 -->
        <div v-else class="users-empty">
          <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <circle cx="9" cy="8" r="3.5" />
            <path d="M3.5 20c0-3 2.5-5 5.5-5s5.5 2 5.5 5" />
            <circle cx="17" cy="9" r="2.5" />
            <path d="M15.5 15.5c2.8 0 5 1.8 5 4.5" />
          </svg>
          <p class="users-empty-title">还没有用户</p>
          <p class="users-empty-desc">点击右上角「新增用户」创建第一个账号</p>
        </div>

        <!-- 底部分页栏：贯通分隔线 + 内容留边距，total 为服务端总数 -->
        <div class="users-footer">
          <CommonPagination
              v-model:page="page"
              v-model:page-size="pageSize"
              :total="total"
              :show-jumper="false"
          />
        </div>
      </article>
    </div>

    <!-- 新增用户弹窗 -->
    <UserCreateModal v-model:open="createOpen" @success="handleCreated" />

    <!-- 编辑用户弹窗（重置密码 / 调整角色） -->
    <UserEditModal
        v-model:open="editOpen"
        :user-id="activeUser?.id ?? ''"
        :username="activeUser?.username ?? ''"
        :current-role="activeUser?.role ?? ''"
        @success="handleEdited"
    />

    <!-- 删除用户确认弹窗 -->
    <UserDeleteModal
        v-model:open="deleteOpen"
        :user-id="activeUser?.id ?? ''"
        :username="activeUser?.username ?? ''"
        @success="handleDeleted"
    />
  </div>
</template>

<style scoped>
/* 仅用户列表页：移除卡片容器全部内边距（上下由工具栏/分页栏自带间距接管），
   分隔线与行 hover 背景贯通卡片边缘，内容统一留 20px 水平边距。
   注意不可用 overflow: hidden 裁剪圆角——会剪掉分页栏向下弹出的条数下拉菜单 */
.users-card {
  padding: 0;
}

/* 主卡片不做悬停浮起（与知识库列表卡片口径一致） */
.users-card:hover {
  transform: none;
  box-shadow: var(--adm-shadow);
}

/* ===== 工具栏：内容留 20px 水平边距，底部分隔线贯通卡片全宽 ===== */
.users-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
}

/* 刷新按钮：白底描边轻量按钮，图标用主色（与知识库/文档/分块页刷新按钮同规格） */
.users-refresh-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 36px;
  padding: 0 14px;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 10px;
  background: #fff;
  color: var(--adm-text, #0f172a);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: border-color 0.2s ease, color 0.2s ease, box-shadow 0.2s ease;
}

.users-refresh-btn svg {
  color: var(--adm-primary, #6366f1);
}

.users-refresh-btn:hover:not(:disabled) {
  border-color: var(--adm-primary, #6366f1);
  color: var(--adm-primary-deep, #4f46e5);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.users-refresh-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.users-refresh-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 加载中：刷新图标旋转 */
.users-refresh-btn.loading svg {
  animation: users-spin 0.8s linear infinite;
}

/* 搜索输入框：与知识库页搜索框同规格 */
.users-search {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 300px;
  max-width: 100%;
  height: 36px;
  padding: 0 12px;
  background: var(--adm-bg, #f5f7fb);
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 11px;
  color: var(--adm-text-3, #94a3b8);
  transition: border-color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
}

.users-search:focus-within {
  border-color: var(--adm-primary, #6366f1);
  background: #fff;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.users-search-input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  outline: none;
  font-family: inherit;
  font-size: 13px;
  color: var(--adm-text, #0f172a);
}

/* 覆盖 admin.css 的 .adm-shell input:focus-visible 全局键盘焦点框：
   聚焦反馈由外层 .users-search:focus-within 统一呈现 */
.users-search-input:focus-visible {
  outline: none;
}

.users-search-input::placeholder {
  color: var(--adm-text-3, #94a3b8);
}

/* 「/」快捷键提示：搜索框右侧轻量键帽，与清空按钮互斥显示 */
.users-kbd {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 5px;
  background: #fff;
  font-family: inherit;
  font-size: 11px;
  line-height: 1;
  color: var(--adm-text-3, #94a3b8);
  flex: none;
}

/* 清空搜索按钮：搜索框内右侧轻量图标 */
.users-search-clear {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  padding: 0;
  border: none;
  border-radius: 5px;
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.users-search-clear:hover {
  background: #e2e8f0;
  color: var(--adm-text, #0f172a);
}

/* ===== 12 栅格结构化表格 ===== */
.users-grid {
  display: grid;
  grid-template-columns: minmax(0, 4fr) minmax(0, 2fr) minmax(0, 3.5fr) minmax(0, 2.5fr);
  gap: 16px;
  align-items: center;
}

/* 表头：浅灰背景带贯通卡片全宽，与行区域形成层次区分 */
.users-thead {
  padding: 10px 20px;
  background: #f9fafb;
  font-size: 12px;
  font-weight: 600;
  color: var(--adm-text-3, #94a3b8);
  user-select: none;
}

.users-th-right {
  text-align: right;
}

.users-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 行分隔线与 hover 背景贯通卡片全宽，内容统一留 20px 水平边距 */
.users-row {
  padding: 14px 20px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  transition: background 0.2s ease;
}

.users-row:hover {
  background: #f8fafd;
}

/* --- 第一列：用户信息 --- */
.users-info {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.users-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  flex: none;
  border-radius: 50%;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-size: 14px;
  font-weight: 600;
  position: relative;
  overflow: hidden;
}

/* 真实头像覆盖层：铺满圆形容器，加载失败隐藏后露出首字母回退 */
.users-avatar-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 50%;
}

.users-info-text {
  flex: 1;
  min-width: 0;
}

/* 用户名行：用户名 + 管理员徽章水平排列，用户名可省略、徽章不压缩 */
.users-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.users-name {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
}

/* 管理员身份徽章：软色底小标签，与角色徽章同色系 */
.users-name-badge {
  flex: none;
  padding: 1px 8px;
  border-radius: 999px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-size: 11px;
  font-weight: 500;
  white-space: nowrap;
}

/* 角色徽章：软色底 + 同系深色文字 + 状态圆点 */
.users-role-col {
  display: flex;
  align-items: center;
  min-width: 0;
}

.users-role {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  white-space: nowrap;
}

.users-role-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex: none;
}

.users-role.role-admin {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
}

.users-role.role-admin .users-role-dot {
  background: var(--adm-primary-deep, #4f46e5);
}

.users-role.role-user {
  background: #e0f7fa;
  color: #0284c7;
}

.users-role.role-user .users-role-dot {
  background: #38bdf8;
}

/* --- 第二列：创建与更新（时钟图标 + 标签 + 时间） --- */
.users-time p {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  line-height: 1.6;
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.users-time svg {
  flex: none;
  color: var(--adm-text-3, #94a3b8);
}

/* --- 第三列：操作区 --- */
.users-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}

/* 次要操作：轻量图标按钮（与知识库/文档列表同规格） */
.users-icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.users-icon-btn:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.users-icon-primary:hover {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
}

.users-icon-danger:hover {
  background: #fef2f2;
  color: #dc2626;
}

/* ===== 底部分页栏：浅灰背景带贯通卡片全宽，收紧上下间距 =====
   灰底贴卡片底边，补 15px 底部圆角（卡片 16px - 1px 边框）避免方角盖住卡片圆角 */
.users-footer {
  padding: 0 20px 12px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  background: #f9fafb;
  border-radius: 0 0 15px 15px;
}

/* 分页组件自带的顶部间距在灰底带内收紧 */
.users-footer :deep(.pag) {
  padding-top: 12px;
}

/* ===== 空状态 / 加载态 ===== */
.users-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 56px 24px;
  text-align: center;
  color: var(--adm-text-3, #94a3b8);
}

.users-empty-title {
  margin: 10px 0 0;
  font-size: 14px;
  color: var(--adm-text-2, #64748b);
}

.users-empty-desc {
  margin: 0;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
}

.users-loading-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 3px solid var(--adm-primary-soft, #eef2ff);
  border-top-color: var(--adm-primary, #6366f1);
  animation: users-spin 0.8s linear infinite;
}

@keyframes users-spin {
  to {
    transform: rotate(360deg);
  }
}

/* ===== 窄屏适配 ===== */
@media (max-width: 1100px) {
  .users-grid {
    grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr);
    row-gap: 12px;
  }

  .users-grid .users-info {
    grid-column: 1 / -1;
  }

  .users-grid .users-role-col {
    grid-column: 1;
  }

  .users-grid .users-time {
    grid-column: 2;
  }

  .users-grid .users-actions {
    grid-column: 1 / -1;
    justify-content: flex-end;
  }
}

@media (max-width: 900px) {
  .users-grid {
    grid-template-columns: 1fr;
  }

  .users-grid .users-role-col,
  .users-grid .users-time {
    grid-column: auto;
  }

  .users-grid .users-actions {
    grid-column: auto;
    justify-content: flex-start;
  }

  .users-th-right {
    text-align: left;
  }

  .users-search {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .users-row,
  .users-icon-btn,
  .users-search,
  .users-search-clear,
  .users-loading-spinner,
  .users-refresh-btn {
    transition: none !important;
    animation: none !important;
  }
}
</style>
