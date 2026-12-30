<script setup lang="ts">
/**
 * 管理后台 · 意图列表页（AI 能力 / 意图管理）
 *
 * 页头 + 单一主卡片（搜索 + 平铺意图节点列表 + 底部分页）。
 * 数据来源：GET /api/intent/node/list（服务端分页 + keyword 关键词过滤）。
 * 本页只做查看：新增/编辑/删除等管理操作集中在「意图节点」菜单维护。
 * 视觉与结构复用术语字典页的设计体系。
 */
import { computed, onMounted, ref, watch } from 'vue'
import AdminPageHead from './AdminPageHead.vue'
import CommonPagination from '@/components/CommonPagination.vue'
import { listIntentNodes, intentKindText, type IntentNodeVO } from '@/api/intentNode'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'

/** 当前页意图节点列表（来自后端接口） */
const nodeList = ref<IntentNodeVO[]>([])

/** 加载态与错误态：加载中显示加载占位，失败显示错误空态 */
const loading = ref(false)
const loadError = ref('')

/** 分页与搜索状态：keyword 变化防抖后由服务端过滤 */
const page = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const total = ref(0)

/** 拉取意图节点列表：失败时保留旧数据并 toast 提示，列表区显示错误空态 */
async function loadNodes(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const result = await listIntentNodes({
      current: page.value,
      size: pageSize.value,
      keyword: keyword.value.trim(),
    })
    nodeList.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (err) {
    loadError.value = err instanceof ApiError ? err.message : '意图列表加载失败'
    showToast(loadError.value, 'error')
  } finally {
    loading.value = false
  }
}

onMounted(loadNodes)

/** 搜索关键词防抖（400ms）触发服务端过滤，重置回第 1 页 */
let searchTimer: ReturnType<typeof setTimeout> | null = null
watch(keyword, () => {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    page.value = 1
    loadNodes()
  }, 400)
})

/** 页码 / 条数变化：重新拉取（条数切换由分页组件重置回第 1 页） */
watch([page, pageSize], loadNodes)

/** 搜索按钮触发（Enter）：跳过防抖立即搜索 */
function handleSearch(): void {
  if (searchTimer) clearTimeout(searchTimer)
  page.value = 1
  loadNodes()
}

/** 清空搜索：还原完整列表 */
function clearSearch(): void {
  if (!keyword.value) return
  if (searchTimer) clearTimeout(searchTimer)
  keyword.value = ''
  page.value = 1
  loadNodes()
}

/** 加载失败后的重试 */
function retryLoad(): void {
  loadNodes()
}

/** 刷新按钮：请求期间图标持续旋转；响应过快时补足最小旋转时长，保证动画完整可见后平滑停止 */
const MIN_SPIN_MS = 600
const spinning = ref(false)
let spinTimer: ReturnType<typeof setTimeout> | undefined
const refreshing = computed(() => loading.value || spinning.value)

async function handleRefresh(): Promise<void> {
  spinning.value = true
  const startedAt = Date.now()
  await loadNodes()
  const remain = MIN_SPIN_MS - (Date.now() - startedAt)
  if (spinTimer) clearTimeout(spinTimer)
  spinTimer = setTimeout(() => {
    spinning.value = false
  }, Math.max(remain, 0))
}

/** 层级与父节点展示文案：根节点与子节点口径不同 */
function levelText(node: IntentNodeVO): string {
  return node.parentCode ? `L${node.level} · 父 ${node.parentCode}` : `L${node.level} · 根节点`
}

/** 意图类型徽章样式：1 知识库琥珀色（可触发知识库检索），其余中性灰 */
function typeCls(kind: number): string {
  return kind === 1 ? 'intentlist-type-kb' : 'intentlist-type-sys'
}

/** 状态徽章样式：启用主色，停用中性灰 */
function statusCls(status: number): string {
  return status === 1 ? 'status-on' : 'status-off'
}
</script>

<template>
  <div class="adm-page">
    <!-- 顶部标题区 -->
    <AdminPageHead title="意图列表" desc="平铺查看全部意图节点（只读，管理操作请前往「意图节点」菜单）" />

    <!-- 主卡片：搜索 + 列表 + 分页整合在同一容器 -->
    <div class="adm-grid">
      <article class="adm-card adm-span-12 intentlist-card">
        <!-- 卡片顶部工具栏 -->
        <div class="intentlist-toolbar">
          <div class="intentlist-search">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            <input
                v-model="keyword"
                class="intentlist-search-input"
                type="text"
                placeholder="搜索意图名称或标识..."
                aria-label="搜索意图名称或标识"
                @keydown.enter="handleSearch"
            />
            <button v-if="keyword" class="intentlist-search-clear" type="button" title="清空搜索" aria-label="清空搜索" @click="clearSearch">
              <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                <line x1="6" y1="6" x2="18" y2="18" />
                <line x1="18" y1="6" x2="6" y2="18" />
              </svg>
            </button>
          </div>
          <button
              class="intentlist-refresh-btn"
              :class="{ loading: refreshing }"
              type="button"
              :disabled="refreshing"
              aria-label="刷新意图列表"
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
        <template v-if="!loading && !loadError && nodeList.length">
          <div class="intentlist-thead intentlist-grid">
            <span>意图</span>
            <span>类型</span>
            <span>层级 / 父节点</span>
            <span>排序</span>
            <span>状态</span>
            <span>创建与更新</span>
          </div>

          <ul class="intentlist-list">
            <li v-for="(n, index) in nodeList" :key="n.id || `intent-${index}`" class="intentlist-row intentlist-grid">
              <!-- 意图：名称 + 标识 -->
              <div class="intentlist-main">
                <span class="intentlist-name" :title="n.name">{{ n.name }}</span>
                <span class="intentlist-code" :title="n.intentCode">{{ n.intentCode }}</span>
              </div>

              <!-- 意图类型 -->
              <div class="intentlist-type-col">
                <span class="intentlist-type" :class="typeCls(n.kind)">{{ intentKindText(n.kind) }}</span>
              </div>

              <!-- 层级 / 父节点 -->
              <div class="intentlist-level">{{ levelText(n) }}</div>

              <!-- 同级排序 -->
              <div class="intentlist-sort-col">
                <span class="intentlist-sort-num">{{ n.sortOrder }}</span>
              </div>

              <!-- 状态 -->
              <div class="intentlist-status-col">
                <span class="intentlist-status" :class="statusCls(n.enabled)">
                  <i class="intentlist-status-dot" aria-hidden="true"></i>
                  {{ n.enabled === 1 ? '启用' : '停用' }}
                </span>
              </div>

              <!-- 创建与更新 -->
              <div class="intentlist-time">
                <p>创建于 {{ n.createTime }}</p>
                <p>更新于 {{ n.updateTime }}</p>
              </div>
            </li>
          </ul>
        </template>

        <!-- 加载中 -->
        <div v-else-if="loading" class="intentlist-empty" role="status" aria-label="加载中">
          <span class="intentlist-loading-spinner" aria-hidden="true"></span>
          <p class="intentlist-empty-title">正在加载意图列表…</p>
        </div>

        <!-- 加载失败：错误空态引导重试 -->
        <div v-else-if="loadError" class="intentlist-empty" role="alert">
          <p class="intentlist-empty-title">意图列表加载失败：{{ loadError }}</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="retryLoad">重新加载</button>
        </div>

        <!-- 搜索无结果空态 -->
        <div v-else-if="keyword.trim()" class="intentlist-empty">
          <p class="intentlist-empty-title">未找到匹配的意图</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="clearSearch">清空搜索</button>
        </div>

        <!-- 无意图空态 -->
        <div v-else class="intentlist-empty">
          <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <rect x="9" y="2.5" width="6" height="5" rx="1.5" />
            <rect x="2.5" y="16.5" width="6" height="5" rx="1.5" />
            <rect x="15.5" y="16.5" width="6" height="5" rx="1.5" />
            <path d="M12 7.5V11" />
            <path d="M5.5 16.5V14a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v2.5" />
            <path d="M12 11v3" />
          </svg>
          <p class="intentlist-empty-title">还没有意图节点</p>
          <p class="intentlist-empty-desc">请前往「意图节点」菜单创建意图</p>
        </div>

        <!-- 底部分页栏：浅灰背景带贯通卡片全宽，total 为服务端总数 -->
        <div class="intentlist-footer">
          <CommonPagination
              v-model:page="page"
              v-model:page-size="pageSize"
              :total="total"
              :show-jumper="false"
          />
        </div>
      </article>
    </div>
  </div>
</template>

<style scoped>
/* 主卡片不做悬停浮起（与术语字典/用户列表卡片口径一致） */
.intentlist-card:hover {
  transform: none;
  box-shadow: var(--adm-shadow);
}

/* 主卡片：移除默认内边距，内容留 20px 水平边距（与术语字典页口径一致）。
   不可用 overflow: hidden 裁剪圆角——会剪掉分页栏向下弹出的条数下拉菜单 */
.intentlist-card {
  padding: 0;
}

/* ===== 工具栏：内容留 20px 水平边距，底部分隔线贯通卡片全宽 ===== */
.intentlist-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
}

/* 刷新按钮：白底描边轻量按钮，图标用主色（与术语字典页刷新按钮同规格） */
.intentlist-refresh-btn {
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

.intentlist-refresh-btn svg {
  color: var(--adm-primary, #6366f1);
}

.intentlist-refresh-btn:hover:not(:disabled) {
  border-color: var(--adm-primary, #6366f1);
  color: var(--adm-primary-deep, #4f46e5);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.intentlist-refresh-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.intentlist-refresh-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 加载中：刷新图标旋转 */
.intentlist-refresh-btn.loading svg {
  animation: intentlist-spin 0.8s linear infinite;
}

/* 搜索输入框：与术语字典页搜索框同规格 */
.intentlist-search {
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

.intentlist-search:focus-within {
  border-color: var(--adm-primary, #6366f1);
  background: #fff;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.intentlist-search-input {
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
   聚焦反馈由外层 .intentlist-search:focus-within 统一呈现 */
.intentlist-search-input:focus-visible {
  outline: none;
}

.intentlist-search-input::placeholder {
  color: var(--adm-text-3, #94a3b8);
}

/* 清空搜索按钮：搜索框内右侧轻量图标 */
.intentlist-search-clear {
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

.intentlist-search-clear:hover {
  background: #e2e8f0;
  color: var(--adm-text, #0f172a);
}

/* ===== 12 栅格结构化表格 ===== */
.intentlist-grid {
  display: grid;
  grid-template-columns: minmax(0, 3.4fr) minmax(0, 1.6fr) minmax(0, 2.4fr) minmax(0, 1.1fr) minmax(0, 1.3fr) minmax(0, 2.6fr);
  gap: 16px;
  align-items: center;
}

/* 表头：浅灰背景带贯通卡片全宽，与行区域形成层次区分 */
.intentlist-thead {
  padding: 10px 20px;
  background: #f9fafb;
  font-size: 12px;
  font-weight: 600;
  color: var(--adm-text-3, #94a3b8);
  user-select: none;
}

.intentlist-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 行分隔线与 hover 背景贯通卡片全宽，内容统一留 20px 水平边距 */
.intentlist-row {
  padding: 14px 20px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  transition: background 0.2s ease;
}

.intentlist-row:hover {
  background: #f8fafd;
}

/* --- 第一列：意图（名称 + 标识） --- */
.intentlist-main {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.intentlist-name {
  min-width: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.intentlist-code {
  flex: none;
  padding: 2px 8px;
  border-radius: 6px;
  background: #f1f5f9;
  color: var(--adm-text-3, #94a3b8);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 220px;
}

/* --- 第二列：意图类型徽章（软色底 pill，与状态徽章同规格） --- */
.intentlist-type-col {
  display: flex;
  align-items: center;
}

.intentlist-type {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  white-space: nowrap;
}

.intentlist-type-kb {
  background: #fffbeb;
  color: #b45309;
}

.intentlist-type-sys {
  background: #f1f5f9;
  color: #64748b;
}

/* --- 第三列：层级 / 父节点 --- */
.intentlist-level {
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* --- 第四列：排序 --- */
.intentlist-sort-col {
  display: flex;
  align-items: center;
}

.intentlist-sort-num {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 34px;
  padding: 2px 8px;
  border-radius: 999px;
  background: #f1f5f9;
  color: var(--adm-text-2, #64748b);
  font-size: 12px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

/* --- 第五列：状态徽章（软色底 + 状态圆点，与术语字典页同规格） --- */
.intentlist-status-col {
  display: flex;
  align-items: center;
}

.intentlist-status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  white-space: nowrap;
}

.intentlist-status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex: none;
}

.intentlist-status.status-on {
  background: #ecfdf5;
  color: #059669;
}

.intentlist-status.status-on .intentlist-status-dot {
  background: #10b981;
}

.intentlist-status.status-off {
  background: #f1f5f9;
  color: #64748b;
}

.intentlist-status.status-off .intentlist-status-dot {
  background: #94a3b8;
}

/* --- 第六列：创建与更新 --- */
.intentlist-time p {
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  line-height: 1.6;
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ===== 空状态 / 加载态 ===== */
.intentlist-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 56px 24px;
  text-align: center;
  color: var(--adm-text-3, #94a3b8);
}

.intentlist-empty-title {
  margin: 10px 0 0;
  font-size: 14px;
  color: var(--adm-text-2, #64748b);
}

.intentlist-empty-desc {
  margin: 0;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
}

.intentlist-loading-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 3px solid var(--adm-primary-soft, #eef2ff);
  border-top-color: var(--adm-primary, #6366f1);
  animation: intentlist-spin 0.8s linear infinite;
}

@keyframes intentlist-spin {
  to {
    transform: rotate(360deg);
  }
}

/* ===== 底部分页栏：浅灰背景带贯通卡片全宽，收紧上下间距 =====
   灰底贴卡片底边，补 15px 底部圆角（卡片 16px - 1px 边框）避免方角盖住卡片圆角 */
.intentlist-footer {
  padding: 0 20px 12px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  background: #f9fafb;
  border-radius: 0 0 15px 15px;
}

/* 分页组件自带的顶部间距在灰底带内收紧 */
.intentlist-footer :deep(.pag) {
  padding-top: 12px;
}

/* ===== 窄屏适配 ===== */
@media (max-width: 1100px) {
  .intentlist-grid {
    grid-template-columns: repeat(4, minmax(0, 1fr));
    row-gap: 12px;
  }

  .intentlist-grid .intentlist-main {
    grid-column: 1 / -1;
  }

  .intentlist-grid .intentlist-level {
    grid-column: 1;
  }

  .intentlist-grid .intentlist-type-col {
    grid-column: 2;
  }

  .intentlist-grid .intentlist-sort-col {
    grid-column: 3;
  }

  .intentlist-grid .intentlist-status-col {
    grid-column: 4;
  }

  .intentlist-grid .intentlist-time {
    grid-column: 1 / -1;
  }
}

@media (max-width: 900px) {
  .intentlist-grid {
    grid-template-columns: 1fr;
  }

  .intentlist-grid .intentlist-level,
  .intentlist-grid .intentlist-type-col,
  .intentlist-grid .intentlist-sort-col,
  .intentlist-grid .intentlist-status-col {
    grid-column: auto;
  }

  .intentlist-search {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .intentlist-row,
  .intentlist-search,
  .intentlist-search-clear,
  .intentlist-loading-spinner,
  .intentlist-refresh-btn {
    transition: none !important;
    animation: none !important;
  }
}
</style>
