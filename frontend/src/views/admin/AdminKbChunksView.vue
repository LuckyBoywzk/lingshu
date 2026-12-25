<script setup lang="ts">
/**
 * 管理后台 · 文档分块列表页
 *
 * 路由 /admin/kb/:id/docs/:docId，由文档管理页点击文档标题进入；
 * 页头（返回文档）+ 单一主卡片（搜索 + 分块列表 + 底部分页）。
 *
 * 数据来源：GET /api/document/chunk/list/{docId}（服务端分页 + keyword 过滤，
 * 按 chunkIndex 保序）；行尾预览按钮打开 ChunkPreviewModal 查看完整块内容。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AdminPageHead from './AdminPageHead.vue'
import CommonPagination from '@/components/CommonPagination.vue'
import CommonEmptyState from '@/components/CommonEmptyState.vue'
import ChunkPreviewModal from './ChunkPreviewModal.vue'
import { listChunks, type ChunkVO } from '@/api/chunk'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'

const route = useRoute()
const router = useRouter()

/** 路由 :id —— 所属知识库 ID（返回文档页时使用） */
const kbId = computed(() => String(route.params.id ?? ''))

/** 路由 :docId —— 当前查看分块的目标文档 ID */
const docId = computed(() => String(route.params.docId ?? ''))

/** 文档名称（文档页经 query 透传，缺失时用默认标题） */
const docName = computed(() => {
  const raw = route.query.name
  const value = Array.isArray(raw) ? raw[0] : raw
  return typeof value === 'string' && value ? value : '当前文档'
})

/** 知识库名称（透传，返回文档页时还原页头标题） */
const kbName = computed(() => {
  const raw = route.query.kb
  const value = Array.isArray(raw) ? raw[0] : raw
  return typeof value === 'string' && value ? value : ''
})

/** 当前页分块列表（服务端返回的 records） */
const chunkList = ref<ChunkVO[]>([])

/** 加载态与错误态：加载中显示空态提示，失败显示错误空态 */
const loading = ref(false)
const loadError = ref('')

/** 分页与搜索状态：keyword 变化防抖后由服务端过滤 */
const page = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const total = ref(0)

/** 拉取分块列表：失败时保留旧数据并 toast 提示，列表区显示错误空态 */
async function loadChunks(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const result = await listChunks(docId.value, {
      current: page.value,
      size: pageSize.value,
      keyword: keyword.value.trim(),
    })
    chunkList.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (err) {
    loadError.value = err instanceof ApiError ? err.message : '分块列表加载失败'
    showToast(loadError.value, 'error')
  } finally {
    loading.value = false
  }
}

onMounted(loadChunks)

/** 搜索关键词防抖（400ms）触发服务端过滤，重置回第 1 页 */
let searchTimer: ReturnType<typeof setTimeout> | null = null
watch(keyword, () => {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    page.value = 1
    loadChunks()
  }, 400)
})

/** 页码 / 条数变化：重新拉取（条数切换由分页组件重置回第 1 页） */
watch([page, pageSize], loadChunks)

/** 搜索按钮触发（Enter）：跳过防抖立即搜索 */
function handleSearch(): void {
  if (searchTimer) clearTimeout(searchTimer)
  page.value = 1
  loadChunks()
}

/** 清空搜索：还原完整列表 */
function clearSearch(): void {
  if (!keyword.value) return
  if (searchTimer) clearTimeout(searchTimer)
  keyword.value = ''
  page.value = 1
  loadChunks()
}

/** 加载失败后的重试 */
function retryLoad(): void {
  loadChunks()
}

/** 刷新按钮：请求期间图标持续旋转；响应过快时补足最小旋转时长，保证动画完整可见后平滑停止 */
const MIN_SPIN_MS = 600
const spinning = ref(false)
let spinTimer: ReturnType<typeof setTimeout> | undefined
const refreshing = computed(() => loading.value || spinning.value)

async function handleRefresh(): Promise<void> {
  spinning.value = true
  const startedAt = Date.now()
  await loadChunks()
  const remain = MIN_SPIN_MS - (Date.now() - startedAt)
  if (spinTimer) clearTimeout(spinTimer)
  spinTimer = setTimeout(() => {
    spinning.value = false
  }, Math.max(remain, 0))
}

/** 返回文档管理页（还原知识库名称透传） */
function backToDocs(): void {
  router.push({
    path: `/admin/kb/${kbId.value}/docs`,
    query: kbName.value ? { name: kbName.value } : undefined,
  })
}

/* ===== 分块预览 ===== */

/** 预览弹窗显隐与目标分块 */
const previewOpen = ref(false)
const activeChunk = ref<ChunkVO | null>(null)

function handlePreview(chunk: ChunkVO): void {
  activeChunk.value = chunk
  previewOpen.value = true
}
</script>

<template>
  <div class="adm-page">
    <!-- 顶部标题区 -->
    <AdminPageHead title="分块列表" :desc="`查看「${docName}」的分块明细，内容将用于对话检索与答案溯源`">
      <button class="adm-btn adm-btn-ghost" type="button" @click="backToDocs">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M19 12H5" />
          <path d="M12 19l-7-7 7-7" />
        </svg>
        返回文档
      </button>
    </AdminPageHead>

    <!-- 主卡片：搜索 + 列表 + 分页整合在同一容器 -->
    <div class="adm-grid">
      <article class="adm-card adm-span-12 chunks-card">
        <!-- 卡片顶部工具栏 -->
        <div class="chunks-toolbar">
          <div class="chunks-search">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            <input
                v-model="keyword"
                class="chunks-search-input"
                type="text"
                placeholder="搜索分块内容..."
                aria-label="搜索分块内容"
                @keydown.enter="handleSearch"
            />
            <button v-if="keyword" class="chunks-search-clear" type="button" title="清空搜索" aria-label="清空搜索" @click="clearSearch">
              <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                <line x1="6" y1="6" x2="18" y2="18" />
                <line x1="18" y1="6" x2="6" y2="18" />
              </svg>
            </button>
          </div>
          <button
              class="chunks-refresh-btn"
              :class="{ loading: refreshing }"
              type="button"
              :disabled="refreshing"
              aria-label="刷新分块列表"
              @click="handleRefresh"
          >
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M21 12a9 9 0 1 1-2.64-6.36" />
              <polyline points="21 3 21 9 15 9" />
            </svg>
            刷新
          </button>
        </div>

        <!-- 列表视图：结构化表格 -->
        <template v-if="!loading && !loadError && chunkList.length">
          <div class="chunks-thead chunks-grid">
            <span>序号</span>
            <span>块内容</span>
            <span>Token 数</span>
            <span>创建时间</span>
            <span class="chunks-th-right">操作</span>
          </div>

          <ul class="chunks-list">
            <li v-for="(c, index) in chunkList" :key="c.id || `chunk-${index}`" class="chunks-row chunks-grid">
              <!-- 序号 -->
              <div class="chunks-index">
                <span class="chunks-index-badge">#{{ c.chunkIndex }}</span>
              </div>

              <!-- 块内容：默认 3 行截断，悬停 title 展示全文 -->
              <div class="chunks-content">
                <p class="chunks-content-text" :title="c.content">{{ c.content }}</p>
              </div>

              <!-- Token 数 -->
              <div class="chunks-token">
                <span>{{ c.tokenCount != null ? c.tokenCount : '-' }}</span>
              </div>

              <!-- 创建时间 -->
              <div class="chunks-time">
                <p>{{ c.createTime }}</p>
              </div>

              <!-- 操作区：预览（查看完整块内容） -->
              <div class="chunks-actions">
                <button
                    class="chunks-icon-btn chunks-icon-primary"
                    type="button"
                    title="预览"
                    aria-label="预览分块内容"
                    @click="handlePreview(c)"
                >
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z" />
                    <circle cx="12" cy="12" r="3" />
                  </svg>
                </button>
              </div>
            </li>
          </ul>
        </template>

        <!-- 加载中 -->
        <div v-else-if="loading" class="chunks-empty" role="status" aria-label="加载中">
          <span class="chunks-loading-spinner" aria-hidden="true"></span>
          <p class="chunks-empty-title">正在加载分块列表…</p>
        </div>

        <!-- 加载失败：错误空态引导重试 -->
        <div v-else-if="loadError" class="chunks-empty" role="alert">
          <p class="chunks-empty-title">分块列表加载失败：{{ loadError }}</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="retryLoad">重新加载</button>
        </div>

        <!-- 搜索无结果空态：引导清空搜索 -->
        <CommonEmptyState
            v-else-if="keyword.trim()"
            type="search"
            title="未找到匹配的分块"
            :description="`没有与「${keyword.trim()}」匹配的分块内容，换个关键词或清空搜索试试`"
        >
          <button class="adm-btn adm-btn-ghost" type="button" @click="clearSearch">清空搜索</button>
        </CommonEmptyState>

        <!-- 无分块空态：分块插画 + 引导文案 -->
        <CommonEmptyState
            v-else
            type="chunk"
            title="该文档还没有分块"
            :description="`「${docName}」暂无分块数据，在文档管理页点击「分块」按钮生成后即可在此查看`"
        />

        <!-- 底部分页栏：浅灰背景带贯通卡片全宽，total 为服务端总数 -->
        <div class="chunks-footer">
          <CommonPagination
              v-model:page="page"
              v-model:page-size="pageSize"
              :total="total"
              :show-jumper="false"
          />
        </div>
      </article>
    </div>
    <!-- 分块内容预览弹窗 -->
    <ChunkPreviewModal v-model:open="previewOpen" :chunk="activeChunk" />
  </div>
</template>

<style scoped>
/* 主卡片不做悬停浮起（与知识库/文档列表卡片口径一致） */
.chunks-card:hover {
  transform: none;
  box-shadow: var(--adm-shadow);
}

/* 主卡片：移除默认内边距，内容留 20px 水平边距（与用户列表页口径一致）。
   不可用 overflow: hidden 裁剪圆角——会剪掉分页栏向下弹出的条数下拉菜单 */
.chunks-card {
  padding: 0;
}

/* ===== 工具栏：内容留 20px 水平边距，底部分隔线贯通卡片全宽 ===== */
.chunks-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
}

/* 刷新按钮：白底描边轻量按钮，图标用主色（与知识库/文档页刷新按钮同规格） */
.chunks-refresh-btn {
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

.chunks-refresh-btn svg {
  color: var(--adm-primary, #6366f1);
}

.chunks-refresh-btn:hover:not(:disabled) {
  border-color: var(--adm-primary, #6366f1);
  color: var(--adm-primary-deep, #4f46e5);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.chunks-refresh-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.chunks-refresh-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 加载中：刷新图标旋转 */
.chunks-refresh-btn.loading svg {
  animation: chunks-spin 0.8s linear infinite;
}

/* 搜索输入框：与文档页搜索框同规格 */
.chunks-search {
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

.chunks-search:focus-within {
  border-color: var(--adm-primary, #6366f1);
  background: #fff;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.chunks-search-input {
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
   聚焦反馈由外层 .chunks-search:focus-within 统一呈现 */
.chunks-search-input:focus-visible {
  outline: none;
}

.chunks-search-input::placeholder {
  color: var(--adm-text-3, #94a3b8);
}

.chunks-search-clear {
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

.chunks-search-clear:hover {
  background: #e2e8f0;
  color: var(--adm-text, #0f172a);
}

/* ===== 结构化表格 ===== */
.chunks-grid {
  display: grid;
  grid-template-columns: minmax(0, 0.8fr) minmax(0, 6fr) minmax(0, 1.1fr) minmax(0, 1.8fr) minmax(0, 0.6fr);
  gap: 16px;
  align-items: center;
}

/* 表头：浅灰背景带贯通卡片全宽，与行区域形成层次区分 */
.chunks-thead {
  padding: 10px 20px;
  background: #f9fafb;
  font-size: 12px;
  font-weight: 600;
  color: var(--adm-text-3, #94a3b8);
  user-select: none;
}

.chunks-th-right {
  text-align: right;
}

.chunks-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 行分隔线与 hover 背景贯通卡片全宽，内容统一留 20px 水平边距 */
.chunks-row {
  padding: 14px 20px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  transition: background 0.2s ease;
}

.chunks-row:hover {
  background: #f8fafd;
}

/* --- 序号 --- */
.chunks-index {
  display: flex;
  align-items: center;
  min-width: 0;
}

.chunks-index-badge {
  padding: 2px 9px;
  border-radius: 7px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

/* --- 块内容：3 行截断，完整内容经 title 悬停查看 --- */
.chunks-content {
  min-width: 0;
}

.chunks-content-text {
  margin: 0;
  font-size: 13px;
  color: var(--adm-text, #0f172a);
  line-height: 1.65;
  white-space: pre-wrap;
  word-break: break-word;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
  overflow: hidden;
}

/* --- Token 数 --- */
.chunks-token {
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* --- 创建时间 --- */
.chunks-time p {
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  line-height: 1.6;
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* --- 操作区：预览（与文档页操作图标按钮同规格） --- */
.chunks-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}

.chunks-icon-btn {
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

.chunks-icon-btn:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.chunks-icon-primary:hover {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
}

/* ===== 空状态 / 加载态 ===== */
.chunks-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  padding: 56px 24px;
  text-align: center;
}

.chunks-empty-title {
  margin: 0;
  font-size: 14px;
  color: var(--adm-text-2, #64748b);
}

.chunks-loading-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 3px solid var(--adm-primary-soft, #eef2ff);
  border-top-color: var(--adm-primary, #6366f1);
  animation: chunks-spin 0.8s linear infinite;
}

@keyframes chunks-spin {
  to {
    transform: rotate(360deg);
  }
}

/* ===== 底部分页栏：浅灰背景带贯通卡片全宽，收紧上下间距 =====
   灰底贴卡片底边，补 15px 底部圆角（卡片 16px - 1px 边框）避免方角盖住卡片圆角 */
.chunks-footer {
  padding: 0 20px 12px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  background: #f9fafb;
  border-radius: 0 0 15px 15px;
}

/* 分页组件自带的顶部间距在灰底带内收紧 */
.chunks-footer :deep(.pag) {
  padding-top: 12px;
}

/* ===== 窄屏适配 ===== */
@media (max-width: 1100px) {
  .chunks-grid {
    grid-template-columns: minmax(0, 0.8fr) minmax(0, 1fr) minmax(0, 0.6fr);
    row-gap: 10px;
  }

  .chunks-grid .chunks-content {
    grid-column: 1 / -1;
  }

  .chunks-grid .chunks-token {
    grid-column: 1;
  }

  .chunks-grid .chunks-time {
    grid-column: 2;
    text-align: right;
  }

  .chunks-grid .chunks-actions {
    grid-column: 3;
    justify-content: flex-end;
  }
}

@media (max-width: 900px) {
  .chunks-grid {
    grid-template-columns: 1fr;
  }

  .chunks-thead {
    display: none;
  }

  .chunks-grid .chunks-token,
  .chunks-grid .chunks-time,
  .chunks-grid .chunks-actions {
    grid-column: auto;
  }

  .chunks-grid .chunks-time {
    text-align: left;
  }

  .chunks-grid .chunks-actions {
    justify-content: flex-start;
  }

  .chunks-search {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .chunks-row,
  .chunks-icon-btn,
  .chunks-search,
  .chunks-search-clear,
  .chunks-loading-spinner,
  .chunks-refresh-btn {
    transition: none !important;
    animation: none !important;
  }
}
</style>
