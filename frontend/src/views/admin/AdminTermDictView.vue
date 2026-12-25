<script setup lang="ts">
/**
 * 管理后台 · 术语字典页（AI 能力 / 查询改写术语归一化）
 *
 * 页头（新增术语）+ 单一主卡片（搜索 + 结构化列表 + 底部分页）。
 * 数据来源：GET /api/term/dict/list（服务端分页 + keyword 匹配来源词/标准术语）。
 * 行内操作：编辑（全字段修改）、删除（DELETE，逻辑删除）。
 * 视觉与结构复用用户列表页的设计体系。
 */
import { computed, onMounted, ref, watch } from 'vue'
import AdminPageHead from './AdminPageHead.vue'
import CommonPagination from '@/components/CommonPagination.vue'
import { listTermDicts, type TermDictVO } from '@/api/termDict'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'
import TermDictCreateModal from './TermDictCreateModal.vue'
import TermDictEditModal from './TermDictEditModal.vue'
import TermDictDeleteModal from './TermDictDeleteModal.vue'

/** 当前页术语列表（来自后端接口） */
const termList = ref<TermDictVO[]>([])

/** 加载态与错误态：加载中显示加载占位，失败显示错误空态 */
const loading = ref(false)
const loadError = ref('')

/** 分页与搜索状态：keyword 变化防抖后由服务端过滤 */
const page = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const total = ref(0)

/** 拉取术语列表：失败时保留旧数据并 toast 提示，列表区显示错误空态 */
async function loadTerms(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const result = await listTermDicts({
      current: page.value,
      size: pageSize.value,
      keyword: keyword.value.trim(),
    })
    termList.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (err) {
    loadError.value = err instanceof ApiError ? err.message : '术语列表加载失败'
    showToast(loadError.value, 'error')
  } finally {
    loading.value = false
  }
}

onMounted(loadTerms)

/** 搜索关键词防抖（400ms）触发服务端过滤，重置回第 1 页 */
let searchTimer: ReturnType<typeof setTimeout> | null = null
watch(keyword, () => {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    page.value = 1
    loadTerms()
  }, 400)
})

/** 页码 / 条数变化：重新拉取（条数切换由分页组件重置回第 1 页） */
watch([page, pageSize], loadTerms)

/** 搜索按钮触发（Enter）：跳过防抖立即搜索 */
function handleSearch(): void {
  if (searchTimer) clearTimeout(searchTimer)
  page.value = 1
  loadTerms()
}

/** 清空搜索：还原完整列表 */
function clearSearch(): void {
  if (!keyword.value) return
  if (searchTimer) clearTimeout(searchTimer)
  keyword.value = ''
  page.value = 1
  loadTerms()
}

/** 加载失败后的重试 */
function retryLoad(): void {
  loadTerms()
}

/** 刷新按钮：请求期间图标持续旋转；响应过快时补足最小旋转时长，保证动画完整可见后平滑停止 */
const MIN_SPIN_MS = 600
const spinning = ref(false)
let spinTimer: ReturnType<typeof setTimeout> | undefined
const refreshing = computed(() => loading.value || spinning.value)

async function handleRefresh(): Promise<void> {
  spinning.value = true
  const startedAt = Date.now()
  await loadTerms()
  const remain = MIN_SPIN_MS - (Date.now() - startedAt)
  if (spinTimer) clearTimeout(spinTimer)
  spinTimer = setTimeout(() => {
    spinning.value = false
  }, Math.max(remain, 0))
}

/** 状态徽章样式：启用主色，停用中性灰 */
function statusCls(status: number): string {
  return status === 1 ? 'status-on' : 'status-off'
}

/* ===== 新增术语 ===== */

/** 新增弹窗显隐 */
const createOpen = ref(false)

/** 创建成功：回到第 1 页刷新（列表按创建时间倒序，新术语按页码可见） */
function handleCreated(): void {
  showToast('术语创建成功')
  page.value = 1
  loadTerms()
}

/* ===== 编辑术语 ===== */

/** 编辑弹窗显隐与目标条目 */
const editOpen = ref(false)
const activeTerm = ref<TermDictVO | null>(null)

/** 编辑：打开弹窗（id 缺失时不发起无效请求） */
function handleEdit(term: TermDictVO): void {
  if (!term.id) {
    showToast('该术语缺少 ID，无法编辑', 'error')
    return
  }
  activeTerm.value = term
  editOpen.value = true
}

/** 编辑成功：提示并刷新当前页 */
function handleEdited(): void {
  showToast('术语保存成功')
  loadTerms()
}

/* ===== 删除术语 ===== */

/** 删除弹窗显隐与目标条目 */
const deleteOpen = ref(false)

/** 删除：打开确认弹窗（id 缺失时不发起无效请求） */
function handleDelete(term: TermDictVO): void {
  if (!term.id) {
    showToast('该术语缺少 ID，无法删除', 'error')
    return
  }
  activeTerm.value = term
  deleteOpen.value = true
}

/** 删除成功：提示并刷新；当前页删空且不在第 1 页时回退一页 */
function handleDeleted(): void {
  showToast('术语删除成功')
  if (termList.value.length === 1 && page.value > 1) page.value -= 1
  else loadTerms()
}
</script>

<template>
  <div class="adm-page">
    <!-- 顶部标题区 -->
    <AdminPageHead title="术语字典" desc="维护查询改写的术语归一化映射（来源词 → 标准术语）">
      <button class="adm-btn adm-btn-primary" type="button" @click="createOpen = true">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
          <line x1="12" y1="5" x2="12" y2="19" />
          <line x1="5" y1="12" x2="19" y2="12" />
        </svg>
        新增术语
      </button>
    </AdminPageHead>

    <!-- 主卡片：搜索 + 列表 + 分页整合在同一容器 -->
    <div class="adm-grid">
      <article class="adm-card adm-span-12 terms-card">
        <!-- 卡片顶部工具栏 -->
        <div class="terms-toolbar">
          <div class="terms-search">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            <input
                v-model="keyword"
                class="terms-search-input"
                type="text"
                placeholder="搜索来源词或标准术语..."
                aria-label="搜索来源词或标准术语"
                @keydown.enter="handleSearch"
            />
            <button v-if="keyword" class="terms-search-clear" type="button" title="清空搜索" aria-label="清空搜索" @click="clearSearch">
              <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                <line x1="6" y1="6" x2="18" y2="18" />
                <line x1="18" y1="6" x2="6" y2="18" />
              </svg>
            </button>
          </div>
          <button
              class="terms-refresh-btn"
              :class="{ loading: refreshing }"
              type="button"
              :disabled="refreshing"
              aria-label="刷新术语列表"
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
        <template v-if="!loading && !loadError && termList.length">
          <div class="terms-thead terms-grid">
            <span>术语映射</span>
            <span>优先级</span>
            <span>状态</span>
            <span>创建与更新</span>
            <span class="terms-th-right">操作</span>
          </div>

          <ul class="terms-list">
            <li v-for="(t, index) in termList" :key="t.id || `term-${index}`" class="terms-row terms-grid">
              <!-- 术语映射：来源词 → 标准术语 -->
              <div class="terms-map">
                <span class="terms-source" :title="t.source">{{ t.source }}</span>
                <svg class="terms-arrow" viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <line x1="5" y1="12" x2="19" y2="12" />
                  <polyline points="12 5 19 12 12 19" />
                </svg>
                <span class="terms-standard" :title="t.standardTerm">{{ t.standardTerm }}</span>
              </div>

              <!-- 优先级 -->
              <div class="terms-priority">
                <span class="terms-priority-num">{{ t.priority }}</span>
              </div>

              <!-- 状态 -->
              <div class="terms-status-col">
                <span class="terms-status" :class="statusCls(t.status)">
                  <i class="terms-status-dot" aria-hidden="true"></i>
                  {{ t.status === 1 ? '启用' : '停用' }}
                </span>
              </div>

              <!-- 创建与更新 -->
              <div class="terms-time">
                <p>创建于 {{ t.createTime }}</p>
                <p>更新于 {{ t.updateTime }}</p>
              </div>

              <!-- 操作区 -->
              <div class="terms-actions">
                <button class="terms-icon-btn terms-icon-primary" type="button" title="编辑" aria-label="编辑" @click="handleEdit(t)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M17 3a2.85 2.85 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z" />
                  </svg>
                </button>
                <button class="terms-icon-btn terms-icon-danger" type="button" title="删除" aria-label="删除" @click="handleDelete(t)">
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
        <div v-else-if="loading" class="terms-empty" role="status" aria-label="加载中">
          <span class="terms-loading-spinner" aria-hidden="true"></span>
          <p class="terms-empty-title">正在加载术语列表…</p>
        </div>

        <!-- 加载失败：错误空态引导重试 -->
        <div v-else-if="loadError" class="terms-empty" role="alert">
          <p class="terms-empty-title">术语列表加载失败：{{ loadError }}</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="retryLoad">重新加载</button>
        </div>

        <!-- 搜索无结果空态 -->
        <div v-else-if="keyword.trim()" class="terms-empty">
          <p class="terms-empty-title">未找到匹配的术语</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="clearSearch">清空搜索</button>
        </div>

        <!-- 无术语空态 -->
        <div v-else class="terms-empty">
          <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M2 3h6a4 4 0 0 1 4 4v14a3 3 0 0 0-3-3H2z" />
            <path d="M22 3h-6a4 4 0 0 0-4 4v14a3 3 0 0 1 3-3h7z" />
            <path d="M6 8h2" />
            <path d="M16 8h2" />
          </svg>
          <p class="terms-empty-title">还没有术语</p>
          <p class="terms-empty-desc">点击右上角「新增术语」创建第一条归一化映射</p>
        </div>

        <!-- 底部分页栏：浅灰背景带贯通卡片全宽，total 为服务端总数 -->
        <div class="terms-footer">
          <CommonPagination
              v-model:page="page"
              v-model:page-size="pageSize"
              :total="total"
              :show-jumper="false"
          />
        </div>
      </article>
    </div>

    <!-- 新增术语弹窗 -->
    <TermDictCreateModal v-model:open="createOpen" @success="handleCreated" />

    <!-- 编辑术语弹窗 -->
    <TermDictEditModal
        v-model:open="editOpen"
        :term="activeTerm"
        @success="handleEdited"
    />

    <!-- 删除术语确认弹窗 -->
    <TermDictDeleteModal
        v-model:open="deleteOpen"
        :term-id="activeTerm?.id ?? ''"
        :source="activeTerm?.source ?? ''"
        :standard-term="activeTerm?.standardTerm ?? ''"
        @success="handleDeleted"
    />
  </div>
</template>

<style scoped>
/* 主卡片不做悬停浮起（与用户/知识库列表卡片口径一致） */
.terms-card:hover {
  transform: none;
  box-shadow: var(--adm-shadow);
}

/* 主卡片：移除默认内边距，内容留 20px 水平边距（与用户列表页口径一致）。
   不可用 overflow: hidden 裁剪圆角——会剪掉分页栏向下弹出的条数下拉菜单 */
.terms-card {
  padding: 0;
}

/* ===== 工具栏：内容留 20px 水平边距，底部分隔线贯通卡片全宽 ===== */
.terms-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
}

/* 刷新按钮：白底描边轻量按钮，图标用主色（与用户/知识库页刷新按钮同规格） */
.terms-refresh-btn {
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

.terms-refresh-btn svg {
  color: var(--adm-primary, #6366f1);
}

.terms-refresh-btn:hover:not(:disabled) {
  border-color: var(--adm-primary, #6366f1);
  color: var(--adm-primary-deep, #4f46e5);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.terms-refresh-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.terms-refresh-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 加载中：刷新图标旋转 */
.terms-refresh-btn.loading svg {
  animation: terms-spin 0.8s linear infinite;
}

/* 搜索输入框：与用户页搜索框同规格 */
.terms-search {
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

.terms-search:focus-within {
  border-color: var(--adm-primary, #6366f1);
  background: #fff;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.terms-search-input {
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
   聚焦反馈由外层 .terms-search:focus-within 统一呈现 */
.terms-search-input:focus-visible {
  outline: none;
}

.terms-search-input::placeholder {
  color: var(--adm-text-3, #94a3b8);
}

/* 清空搜索按钮：搜索框内右侧轻量图标 */
.terms-search-clear {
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

.terms-search-clear:hover {
  background: #e2e8f0;
  color: var(--adm-text, #0f172a);
}

/* ===== 12 栅格结构化表格 ===== */
.terms-grid {
  display: grid;
  grid-template-columns: minmax(0, 4fr) minmax(0, 1.4fr) minmax(0, 1.4fr) minmax(0, 3.4fr) minmax(0, 2fr);
  gap: 16px;
  align-items: center;
}

/* 表头：浅灰背景带贯通卡片全宽，与行区域形成层次区分 */
.terms-thead {
  padding: 10px 20px;
  background: #f9fafb;
  font-size: 12px;
  font-weight: 600;
  color: var(--adm-text-3, #94a3b8);
  user-select: none;
}

.terms-th-right {
  text-align: right;
}

.terms-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 行分隔线与 hover 背景贯通卡片全宽，内容统一留 20px 水平边距 */
.terms-row {
  padding: 14px 20px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  transition: background 0.2s ease;
}

.terms-row:hover {
  background: #f8fafd;
}

/* --- 第一列：术语映射（来源词 → 标准术语） --- */
.terms-map {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.terms-source {
  min-width: 0;
  padding: 3px 10px;
  border-radius: 8px;
  background: #f1f5f9;
  color: var(--adm-text-2, #64748b);
  font-size: 13px;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.terms-arrow {
  flex: none;
  color: var(--adm-primary, #6366f1);
}

.terms-standard {
  min-width: 0;
  padding: 3px 10px;
  border-radius: 8px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-size: 13px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* --- 第二列：优先级 --- */
.terms-priority {
  display: flex;
  align-items: center;
}

.terms-priority-num {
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

/* --- 第三列：状态徽章（软色底 + 状态圆点，与用户角色徽章同规格） --- */
.terms-status-col {
  display: flex;
  align-items: center;
}

.terms-status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  white-space: nowrap;
}

.terms-status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex: none;
}

.terms-status.status-on {
  background: #ecfdf5;
  color: #059669;
}

.terms-status.status-on .terms-status-dot {
  background: #10b981;
}

.terms-status.status-off {
  background: #f1f5f9;
  color: #64748b;
}

.terms-status.status-off .terms-status-dot {
  background: #94a3b8;
}

/* --- 第四列：创建与更新 --- */
.terms-time p {
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  line-height: 1.6;
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* --- 第五列：操作区 --- */
.terms-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}

/* 次要操作：轻量图标按钮（与用户列表同规格） */
.terms-icon-btn {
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

.terms-icon-btn:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.terms-icon-primary:hover {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
}

.terms-icon-danger:hover {
  background: #fef2f2;
  color: #dc2626;
}

/* ===== 空状态 / 加载态 ===== */
.terms-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 56px 24px;
  text-align: center;
  color: var(--adm-text-3, #94a3b8);
}

.terms-empty-title {
  margin: 10px 0 0;
  font-size: 14px;
  color: var(--adm-text-2, #64748b);
}

.terms-empty-desc {
  margin: 0;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
}

.terms-loading-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 3px solid var(--adm-primary-soft, #eef2ff);
  border-top-color: var(--adm-primary, #6366f1);
  animation: terms-spin 0.8s linear infinite;
}

@keyframes terms-spin {
  to {
    transform: rotate(360deg);
  }
}

/* ===== 底部分页栏：浅灰背景带贯通卡片全宽，收紧上下间距 =====
   灰底贴卡片底边，补 15px 底部圆角（卡片 16px - 1px 边框）避免方角盖住卡片圆角 */
.terms-footer {
  padding: 0 20px 12px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  background: #f9fafb;
  border-radius: 0 0 15px 15px;
}

/* 分页组件自带的顶部间距在灰底带内收紧 */
.terms-footer :deep(.pag) {
  padding-top: 12px;
}

/* ===== 窄屏适配 ===== */
@media (max-width: 1100px) {
  .terms-grid {
    grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr) minmax(0, 1fr);
    row-gap: 12px;
  }

  .terms-grid .terms-map {
    grid-column: 1 / -1;
  }

  .terms-grid .terms-priority {
    grid-column: 1;
  }

  .terms-grid .terms-status-col {
    grid-column: 2;
  }

  .terms-grid .terms-time {
    grid-column: 3;
  }

  .terms-grid .terms-actions {
    grid-column: 1 / -1;
    justify-content: flex-end;
  }
}

@media (max-width: 900px) {
  .terms-grid {
    grid-template-columns: 1fr;
  }

  .terms-grid .terms-priority,
  .terms-grid .terms-status-col,
  .terms-grid .terms-time {
    grid-column: auto;
  }

  .terms-grid .terms-actions {
    grid-column: auto;
    justify-content: flex-start;
  }

  .terms-th-right {
    text-align: left;
  }

  .terms-search {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .terms-row,
  .terms-icon-btn,
  .terms-search,
  .terms-search-clear,
  .terms-loading-spinner,
  .terms-refresh-btn {
    transition: none !important;
    animation: none !important;
  }
}
</style>
