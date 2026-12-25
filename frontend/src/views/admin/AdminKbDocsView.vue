<script setup lang="ts">
/**
 * 管理后台 · 知识库文档管理页
 *
 * 路由 /admin/kb/:id/docs，由知识库列表页点击名称或「文档管理」进入；
 * 页头（新增文档）+ 单一主卡片（搜索 + 结构化列表 + 底部分页）。
 *
 * 数据来源：GET /api/knowledge/doc/list/{kbId}（服务端分页 + keyword 过滤，
 * 按创建时间倒序，仅返回当前知识库下的文档）。
 * 新增 = 文件上传（DocCreateModal），分块 = POST /api/knowledge/doc/startChunk/{id}（异步），
 * 删除 = DELETE /api/knowledge/doc/{id}；
 * 点击文档标题进入分块列表页（AdminKbChunksView，/admin/kb/:id/docs/:docId）。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AdminPageHead from './AdminPageHead.vue'
import CommonPagination from '@/components/CommonPagination.vue'
import CommonEmptyState from '@/components/CommonEmptyState.vue'
import DocCreateModal from './DocCreateModal.vue'
import DocDeleteModal from './DocDeleteModal.vue'
import { deleteDocument, listDocuments, startChunk, type DocumentStatus, type DocumentVO } from '@/api/document'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'

const route = useRoute()
const router = useRouter()

/** 路由 :id —— 新增文档上传的目标知识库 ID */
const kbId = computed(() => String(route.params.id ?? ''))

/** 知识库名称（列表页经 query 透传，缺失时用默认标题） */
const kbName = computed(() => {
  const raw = route.query.name
  const value = Array.isArray(raw) ? raw[0] : raw
  return typeof value === 'string' && value ? value : ''
})

/** 搜索框 placeholder 与空态文案中的知识库名称兜底 */
const kbDisplay = computed(() => kbName.value || '当前知识库')

/** 当前页文档列表（服务端返回的 records） */
const docList = ref<DocumentVO[]>([])

/** 加载态与错误态：加载中显示骨架行，失败显示错误空态 */
const loading = ref(false)
const loadError = ref('')

/** 分页与搜索状态：keyword 变化防抖后由服务端过滤 */
const page = ref(1)
const pageSize = ref(5)
const keyword = ref('')
const total = ref(0)

/** 拉取文档列表：失败时保留旧数据并 toast 提示，列表区显示错误空态 */
async function loadDocs(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const result = await listDocuments(kbId.value, {
      current: page.value,
      size: pageSize.value,
      keyword: keyword.value.trim(),
    })
    docList.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (err) {
    loadError.value = err instanceof ApiError ? err.message : '文档列表加载失败'
    showToast(loadError.value, 'error')
  } finally {
    loading.value = false
  }
}

onMounted(loadDocs)

/** 搜索关键词防抖（400ms）触发服务端过滤，重置回第 1 页 */
let searchTimer: ReturnType<typeof setTimeout> | null = null
watch(keyword, () => {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    page.value = 1
    loadDocs()
  }, 400)
})

/** 页码 / 条数变化：重新拉取（条数切换由分页组件重置回第 1 页） */
watch([page, pageSize], loadDocs)

/** 搜索按钮触发（Enter）：跳过防抖立即搜索 */
function handleSearch(): void {
  if (searchTimer) clearTimeout(searchTimer)
  page.value = 1
  loadDocs()
}

/** 清空搜索：还原完整列表 */
function clearSearch(): void {
  if (!keyword.value) return
  if (searchTimer) clearTimeout(searchTimer)
  keyword.value = ''
  page.value = 1
  loadDocs()
}

/** 加载失败后的重试 */
function retryLoad(): void {
  loadDocs()
}

/** 刷新按钮：请求期间图标持续旋转；响应过快时补足最小旋转时长，保证动画完整可见后平滑停止 */
const MIN_SPIN_MS = 600
const spinning = ref(false)
let spinTimer: ReturnType<typeof setTimeout> | undefined
const refreshing = computed(() => loading.value || spinning.value)

async function handleRefresh(): Promise<void> {
  spinning.value = true
  const startedAt = Date.now()
  await loadDocs()
  const remain = MIN_SPIN_MS - (Date.now() - startedAt)
  if (spinTimer) clearTimeout(spinTimer)
  spinTimer = setTimeout(() => {
    spinning.value = false
  }, Math.max(remain, 0))
}

/** 返回知识库列表页 */
function backToKbList(): void {
  router.push('/admin/kb')
}

/** 点击文档标题：进入该文档的分块列表页（文档名与知识库名经 query 透传） */
function openChunks(doc: DocumentVO): void {
  router.push({
    path: `/admin/kb/${kbId.value}/docs/${doc.id}`,
    query: { name: doc.name, kb: kbName.value || undefined },
  })
}

/* ===== 列表行元信息展示 ===== */

const STATUS_MAP: Record<DocumentStatus, { text: string; cls: string }> = {
  pending: { text: '待处理', cls: 'st-pending' },
  processing: { text: '处理中', cls: 'st-processing' },
  completed: { text: '已完成', cls: 'st-completed' },
  failed: { text: '失败', cls: 'st-failed' },
}

function statusInfo(status: DocumentStatus | string): { text: string; cls: string } {
  return STATUS_MAP[status as DocumentStatus] ?? { text: String(status), cls: 'st-pending' }
}

/** 字节转可读大小 */
function formatSize(bytes: number | null): string {
  if (bytes == null) return '-'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(2)} MB`
}

/** 文件类型徽章文案（统一大写显示） */
function typeLabel(fileType: string): string {
  return (fileType || 'doc').toUpperCase()
}

/* ===== 分块 ===== */

/** 正在提交分块任务的文档 ID（行级 loading，防止重复提交） */
const chunkingId = ref('')

/**
 * 分块 / 重新分块：POST /api/knowledge/doc/startChunk/{id}，
 * 后端异步处理（RocketMQ），成功后刷新列表以同步处理中状态
 */
async function handleChunk(doc: DocumentVO): Promise<void> {
  if (chunkingId.value) return
  chunkingId.value = doc.id
  try {
    await startChunk(doc.id)
    const action = doc.chunkCount ? '重新分块' : '分块'
    showToast(`「${doc.name}」${action}任务已提交`)
    loadDocs()
  } catch (err) {
    showToast(err instanceof ApiError ? err.message : '分块任务提交失败，请稍后重试', 'error')
  } finally {
    chunkingId.value = ''
  }
}

/* ===== 删除 ===== */

/** 删除弹窗显隐与目标条目 */
const deleteOpen = ref(false)
const activeDoc = ref<DocumentVO | null>(null)

const deleting = ref(false)

function handleDelete(doc: DocumentVO): void {
  activeDoc.value = doc
  deleteOpen.value = true
}

/** 删除成功：服务端删除完成后刷新列表；当前页删空且不在第 1 页时回退一页 */
async function handleDeleted(): Promise<void> {
  if (!activeDoc.value) return
  if (deleting.value) return
  deleting.value = true
  try {
    await deleteDocument(activeDoc.value.id)
    deleteOpen.value = false
    showToast('文档删除成功')
    if (docList.value.length === 1 && page.value > 1) {
      page.value -= 1
    } else {
      loadDocs()
    }
  } catch (err) {
    showToast(err instanceof ApiError ? err.message : '文档删除失败，请稍后重试', 'error')
  } finally {
    deleting.value = false
  }
}

/* ===== 新增文档 ===== */

/** 新增文档弹窗显隐 */
const createOpen = ref(false)

/** 上传成功：回到第 1 页刷新（列表按创建时间倒序，新文档在最前） */
function handleCreated(): void {
  page.value = 1
  loadDocs()
}
</script>

<template>
  <div class="adm-page">
    <!-- 顶部标题区 -->
    <AdminPageHead title="文档管理" :desc="`管理「${kbDisplay}」下的文档，内容将用于对话检索`">
      <button class="adm-btn adm-btn-ghost" type="button" @click="backToKbList">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M19 12H5" />
          <path d="M12 19l-7-7 7-7" />
        </svg>
        返回知识库
      </button>
      <button class="adm-btn adm-btn-primary" type="button" @click="createOpen = true">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
          <line x1="12" y1="5" x2="12" y2="19" />
          <line x1="5" y1="12" x2="19" y2="12" />
        </svg>
        新增文档
      </button>
    </AdminPageHead>

    <!-- 主卡片：搜索 + 列表 + 分页整合在同一容器 -->
    <div class="adm-grid">
      <article class="adm-card adm-span-12 docs-card">
        <!-- 卡片顶部工具栏 -->
        <div class="docs-toolbar">
          <div class="docs-search">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            <input
                v-model="keyword"
                class="docs-search-input"
                type="text"
                placeholder="搜索文档名称..."
                aria-label="搜索文档名称"
                @keydown.enter="handleSearch"
            />
            <button v-if="keyword" class="docs-search-clear" type="button" title="清空搜索" aria-label="清空搜索" @click="clearSearch">
              <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                <line x1="6" y1="6" x2="18" y2="18" />
                <line x1="18" y1="6" x2="6" y2="18" />
              </svg>
            </button>
          </div>
          <button
              class="docs-refresh-btn"
              :class="{ loading: refreshing }"
              type="button"
              :disabled="refreshing"
              aria-label="刷新文档列表"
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
        <template v-if="!loading && !loadError && docList.length">
          <div class="docs-thead docs-grid">
            <span>文档信息</span>
            <span>分块</span>
            <span>状态</span>
            <span>创建与更新</span>
            <span class="docs-th-right">操作</span>
          </div>

          <ul class="docs-list">
            <li v-for="(d, index) in docList" :key="d.id || `doc-${index}`" class="docs-row docs-grid">
              <!-- 文档信息 -->
              <div class="docs-info">
                <span class="docs-icon" aria-hidden="true">
                  <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z" />
                    <path d="M14 2v6h6" />
                    <line x1="9" y1="13" x2="15" y2="13" />
                    <line x1="9" y1="17" x2="13" y2="17" />
                  </svg>
                </span>
                <div class="docs-info-text">
                  <p class="docs-name docs-name-link" :title="d.name" @click="openChunks(d)">{{ d.name }}</p>
                  <div class="docs-meta">
                    <span class="docs-tag">{{ typeLabel(d.fileType) }}</span>
                    <span class="docs-meta-item">{{ formatSize(d.fileSize) }}</span>
                  </div>
                </div>
              </div>

              <!-- 分块：独立的分块区块（仅展示分块数，分块操作入口在右侧操作列） -->
              <div class="docs-chunk">
                <span class="docs-chunk-count">
                  <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
                    <rect x="3" y="3" width="7.5" height="7.5" rx="1.5" />
                    <rect x="13.5" y="3" width="7.5" height="7.5" rx="1.5" />
                    <rect x="3" y="13.5" width="7.5" height="7.5" rx="1.5" />
                    <rect x="13.5" y="13.5" width="7.5" height="7.5" rx="1.5" />
                  </svg>
                  {{ d.chunkCount != null ? `${d.chunkCount} 分块` : '未分块' }}
                </span>
              </div>

              <!-- 状态：独立的状态区块（彩色圆点标识状态类型） -->
              <div class="docs-status-col">
                <span
                    class="docs-status"
                    :class="statusInfo(d.status).cls"
                    :title="d.status === 'failed' && d.errorMsg ? d.errorMsg : undefined"
                >
                  <i v-if="d.status === 'processing'" class="docs-status-spin" aria-hidden="true"></i>
                  <i v-else class="docs-status-dot" aria-hidden="true"></i>
                  {{ statusInfo(d.status).text }}
                </span>
              </div>

              <!-- 创建与更新 -->
              <div class="docs-time">
                <p>创建于 {{ d.createTime }}</p>
                <p>更新于 {{ d.updateTime }}</p>
              </div>

              <!-- 操作区：分块 / 删除（轻量图标按钮，与整体规范一致） -->
              <div class="docs-actions">
                <button
                    class="docs-icon-btn docs-icon-primary"
                    type="button"
                    :title="d.status === 'processing' ? '分块处理中' : (d.chunkCount ? '重新分块' : '分块')"
                    :aria-label="d.status === 'processing' ? '分块处理中' : (d.chunkCount ? '重新分块' : '分块')"
                    :disabled="chunkingId === d.id || d.status === 'processing'"
                    @click="handleChunk(d)"
                >
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <rect x="3" y="3" width="7.5" height="7.5" rx="1.5" />
                    <rect x="13.5" y="3" width="7.5" height="7.5" rx="1.5" />
                    <rect x="3" y="13.5" width="7.5" height="7.5" rx="1.5" />
                    <rect x="13.5" y="13.5" width="7.5" height="7.5" rx="1.5" />
                  </svg>
                </button>
                <button class="docs-icon-btn docs-icon-danger" type="button" title="删除" aria-label="删除" @click="handleDelete(d)">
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

        <!-- 加载中：骨架行 -->
        <div v-else-if="loading" class="docs-empty" role="status" aria-label="加载中">
          <span class="docs-loading-spinner" aria-hidden="true"></span>
          <p class="docs-empty-title">正在加载文档列表…</p>
        </div>

        <!-- 加载失败：错误空态引导重试 -->
        <div v-else-if="loadError" class="docs-empty" role="alert">
          <p class="docs-empty-title">文档列表加载失败：{{ loadError }}</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="retryLoad">重新加载</button>
        </div>

        <!-- 搜索无结果空态：引导清空搜索 -->
        <CommonEmptyState
            v-else-if="keyword.trim()"
            type="search"
            title="未找到匹配的文档"
            :description="`没有与「${keyword.trim()}」匹配的文档，换个关键词或清空搜索试试`"
        >
          <button class="adm-btn adm-btn-ghost" type="button" @click="clearSearch">清空搜索</button>
        </CommonEmptyState>

        <!-- 无文档空态 -->
        <CommonEmptyState
            v-else
            title="还没有文档"
            :description="`「${kbDisplay}」暂无文档，点击右上角「新增文档」上传第一份文件，内容将用于对话检索`"
        />

        <!-- 底部分页栏：浅灰背景带贯通卡片全宽，total 为服务端总数 -->
        <div class="docs-footer">
          <CommonPagination
              v-model:page="page"
              v-model:page-size="pageSize"
              :total="total"
              :show-jumper="false"
          />
        </div>
      </article>
    </div>

    <!-- 新增文档弹窗（文件上传） -->
    <DocCreateModal v-model:open="createOpen" :kb-id="kbId" @success="handleCreated" />

    <!-- 删除文档确认弹窗 -->
    <DocDeleteModal
        v-model:open="deleteOpen"
        :doc-name="activeDoc?.name ?? ''"
        :loading="deleting"
        @success="handleDeleted"
    />
  </div>
</template>

<style scoped>
/* 主卡片不做悬停浮起（与知识库列表卡片口径一致） */
.docs-card:hover {
  transform: none;
  box-shadow: var(--adm-shadow);
}

/* 主卡片：移除默认内边距，内容留 20px 水平边距（与用户列表页口径一致）。
   不可用 overflow: hidden 裁剪圆角——会剪掉分页栏向下弹出的条数下拉菜单 */
.docs-card {
  padding: 0;
}

/* ===== 工具栏：内容留 20px 水平边距，底部分隔线贯通卡片全宽 ===== */
.docs-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
}

/* 刷新按钮：白底描边轻量按钮，图标用主色（与知识库页刷新按钮同规格） */
.docs-refresh-btn {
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

.docs-refresh-btn svg {
  color: var(--adm-primary, #6366f1);
}

.docs-refresh-btn:hover:not(:disabled) {
  border-color: var(--adm-primary, #6366f1);
  color: var(--adm-primary-deep, #4f46e5);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.docs-refresh-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.docs-refresh-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 加载中：刷新图标旋转 */
.docs-refresh-btn.loading svg {
  animation: docs-spin 0.8s linear infinite;
}

/* 搜索输入框：与知识库页搜索框同规格 */
.docs-search {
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

.docs-search:focus-within {
  border-color: var(--adm-primary, #6366f1);
  background: #fff;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.docs-search-input {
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
   聚焦反馈由外层 .docs-search:focus-within 统一呈现 */
.docs-search-input:focus-visible {
  outline: none;
}

.docs-search-input::placeholder {
  color: var(--adm-text-3, #94a3b8);
}

/* 清空搜索按钮：搜索框内右侧轻量图标 */
.docs-search-clear {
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

.docs-search-clear:hover {
  background: #e2e8f0;
  color: var(--adm-text, #0f172a);
}

/* ===== 12 栅格结构化表格 ===== */
.docs-grid {
  display: grid;
  grid-template-columns: minmax(0, 4fr) minmax(0, 2fr) minmax(0, 1.6fr) minmax(0, 2.9fr) minmax(0, 1.5fr);
  gap: 16px;
  align-items: center;
}

/* 表头：浅灰背景带贯通卡片全宽，与行区域形成层次区分 */
.docs-thead {
  padding: 10px 20px;
  background: #f9fafb;
  font-size: 12px;
  font-weight: 600;
  color: var(--adm-text-3, #94a3b8);
  user-select: none;
}

.docs-th-right {
  text-align: right;
}

.docs-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 行分隔线与 hover 背景贯通卡片全宽，内容统一留 20px 水平边距 */
.docs-row {
  padding: 14px 20px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  transition: background 0.2s ease;
}

.docs-row:hover {
  background: #f8fafd;
}

/* --- 第一列：文档信息 --- */
.docs-info {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.docs-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex: none;
  border-radius: 10px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
}

.docs-info-text {
  flex: 1;
  min-width: 0;
}

.docs-name {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 标题可点击进入分块列表页：悬停主色反馈提示可交互 */
.docs-name-link {
  cursor: pointer;
  transition: color 0.2s ease;
}

.docs-name-link:hover {
  color: var(--adm-primary, #6366f1);
}

/* 名称下方真实元信息行：类型徽章 + 大小（分块数与状态已拆分为独立列） */
.docs-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 6px;
}

.docs-tag {
  padding: 2px 9px;
  border-radius: 999px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-size: 12px;
  white-space: nowrap;
}

.docs-meta-item {
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  white-space: nowrap;
}

/* --- 第二列：分块区块（仅分块数，操作入口在右侧操作列） --- */
.docs-chunk {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}

.docs-chunk-count {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 9px;
  border-radius: 7px;
  background: #f1f5f9;
  color: #475569;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}

.docs-chunk-count svg {
  display: block;
  flex: none;
}

/* --- 第三列：状态区块 --- */
.docs-status-col {
  display: flex;
  align-items: center;
  min-width: 0;
}

/* 处理状态 chip：软色底 + 同系深色文字，与项目状态标签规范一致 */
.docs-status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  white-space: nowrap;
  cursor: default;
}

.st-pending {
  background: #f1f5f9;
  color: #64748b;
}

.st-processing {
  background: #eff6ff;
  color: #2563eb;
}

.st-completed {
  background: #ecfdf5;
  color: #059669;
}

.st-failed {
  background: #fef2f2;
  color: #dc2626;
}

/* 状态圆点：颜色随状态类型变化，直观标识当前处理状态 */
.docs-status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex: none;
}

.st-pending .docs-status-dot {
  background: #94a3b8;
}

.st-completed .docs-status-dot {
  background: #10b981;
}

.st-failed .docs-status-dot {
  background: #ef4444;
}

/* 处理中状态的旋转小圆点 */
.docs-status-spin {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  border: 2px solid rgba(37, 99, 235, 0.3);
  border-top-color: #2563eb;
  animation: docs-spin 0.8s linear infinite;
}

@keyframes docs-spin {
  to {
    transform: rotate(360deg);
  }
}

/* --- 第二列：创建与更新 --- */
.docs-time p {
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  line-height: 1.6;
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* --- 第三列：操作区 --- */
.docs-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}

/* 次要操作：轻量图标按钮（与知识库列表同规格） */
.docs-icon-btn {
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

.docs-icon-btn:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.docs-icon-danger:hover {
  background: #fef2f2;
  color: #dc2626;
}

/* 分块操作：轻量图标按钮同规格，悬停用主色反馈与删除的红色区分 */
.docs-icon-primary:hover {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
}

/* 分块按钮禁用态：提交中或文档已处于处理中，禁用反馈需压过悬停高亮 */
.docs-icon-btn:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.docs-icon-btn:disabled:hover {
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
}

/* ===== 空状态 / 加载态 ===== */
.docs-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  padding: 56px 24px;
  text-align: center;
}

.docs-empty-title {
  margin: 0;
  font-size: 14px;
  color: var(--adm-text-2, #64748b);
}

.docs-loading-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 3px solid var(--adm-primary-soft, #eef2ff);
  border-top-color: var(--adm-primary, #6366f1);
  animation: docs-spin 0.8s linear infinite;
}

/* ===== 底部分页栏：浅灰背景带贯通卡片全宽，收紧上下间距 =====
   灰底贴卡片底边，补 15px 底部圆角（卡片 16px - 1px 边框）避免方角盖住卡片圆角 */
.docs-footer {
  padding: 0 20px 12px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  background: #f9fafb;
  border-radius: 0 0 15px 15px;
}

/* 分页组件自带的顶部间距在灰底带内收紧 */
.docs-footer :deep(.pag) {
  padding-top: 12px;
}

/* ===== 窄屏适配 ===== */
@media (max-width: 1100px) {
  .docs-grid {
    grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr);
    row-gap: 12px;
  }

  .docs-grid .docs-info {
    grid-column: 1 / -1;
  }

  .docs-grid .docs-time {
    grid-column: 1;
  }

  .docs-grid .docs-actions {
    grid-column: 2;
    justify-content: flex-end;
  }
}

@media (max-width: 900px) {
  .docs-grid {
    grid-template-columns: 1fr;
  }

  .docs-grid .docs-actions {
    grid-column: auto;
    justify-content: flex-start;
  }

  .docs-th-right {
    text-align: left;
  }

  .docs-search {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .docs-row,
  .docs-icon-btn,
  .docs-search,
  .docs-search-clear,
  .docs-status-spin,
  .docs-loading-spinner,
  .docs-refresh-btn {
    transition: none !important;
    animation: none !important;
  }
}
</style>
