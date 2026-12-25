<script setup lang="ts">
/**
 * 管理后台 · 知识库页：页头（新增知识库）+ 单一主卡片
 * （工具栏：搜索/嵌入模型筛选/统计胶囊/视图切换 + 12 栅格结构化列表
 * + 底部分页栏）。列表数据来自后端 GET /api/knowledge/list
 * （Result<IPage<KnowledgeVO>>），分页与关键词搜索由服务端完成；
 * 行内操作：文档管理 / 重命名（PUT）/ 删除（DELETE）。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import AdminPageHead from './AdminPageHead.vue'
import CommonPagination from '@/components/CommonPagination.vue'
import CommonSelect from '@/components/CommonSelect.vue'
import { listKnowledgeBases, type KnowledgeVO } from '@/api/knowledge'
import KnowledgeCreateModal from './KnowledgeCreateModal.vue'
import KnowledgeRenameModal from './KnowledgeRenameModal.vue'
import KnowledgeDeleteModal from './KnowledgeDeleteModal.vue'
import { showToast } from '@/utils/toast'

/** 列表项：与后端 KnowledgeVO 字段一一对应，不额外构造字段 */
interface KbItem {
  id: string
  name: string
  embeddingModel: string
  collectionName: string
  createBy: string
  updateBy: string
  /** 展示更新时间，缺失时回退创建时间 */
  updatedAt: string
}

/** 当前页知识库列表（来自后端接口） */
const kbList = ref<KbItem[]>([])

/** 首屏加载状态 */
const loading = ref(false)

/** 服务端分页总条数：底部分页栏展示与搜索结果反馈共用 */
const serverTotal = ref(0)

/** 后端 KnowledgeVO → 列表项：字段一一映射 */
function toKbItem(vo: KnowledgeVO): KbItem {
  return {
    id: vo.id ?? '',
    name: vo.name,
    embeddingModel: vo.embeddingModel,
    collectionName: vo.collectionName,
    createBy: vo.createBy,
    updateBy: vo.updateBy,
    updatedAt: vo.updateTime || vo.createTime,
  }
}

/**
 * 分页与搜索状态：page/pageSize/keyword 作为请求参数由服务端
 * 分页与关键词过滤。
 */
const page = ref(1)
const pageSize = ref(5)
const keyword = ref('')

/** 请求序号：丢弃过期响应，防止快速翻页/搜索时旧数据覆盖新数据 */
let requestSeq = 0

/** 分页查询当前页知识库列表；失败通过浮动提示说明原因 */
async function loadKbList(): Promise<void> {
  const seq = ++requestSeq
  loading.value = true
  try {
    const result = await listKnowledgeBases({
      current: page.value,
      size: pageSize.value,
      keyword: keyword.value.trim(),
    })
    if (seq !== requestSeq) return
    kbList.value = (result?.records ?? []).map(toKbItem)
    serverTotal.value = result?.total ?? 0
  } catch (e) {
    if (seq !== requestSeq) return
    const reason = e instanceof Error ? e.message : '请稍后重试'
    showToast(`知识库列表加载失败：${reason}`, 'error')
    kbList.value = []
    serverTotal.value = 0
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

onMounted(loadKbList)

/** 刷新按钮：请求期间图标持续旋转；响应过快时补足最小旋转时长，保证动画完整可见后平滑停止 */
const MIN_SPIN_MS = 600
const spinning = ref(false)
let spinTimer: ReturnType<typeof setTimeout> | undefined
const refreshing = computed(() => loading.value || spinning.value)

async function handleRefresh(): Promise<void> {
  spinning.value = true
  const startedAt = Date.now()
  await loadKbList()
  const remain = MIN_SPIN_MS - (Date.now() - startedAt)
  if (spinTimer) clearTimeout(spinTimer)
  spinTimer = setTimeout(() => {
    spinning.value = false
  }, Math.max(remain, 0))
}

/** 视图模式：结构化表格（列表）或卡片网格 */
const viewMode = ref<'list' | 'card'>('list')

/** 嵌入模型筛选值：'' 表示全部（服务端分页下对当前页结果做本地过滤） */
const modelFilter = ref('')

/** 嵌入模型下拉选项：全部 + 当前页出现过的模型去重 */
const modelOptions = computed(() => {
  const models = Array.from(new Set(kbList.value.map((k) => k.embeddingModel))).filter(Boolean)
  return [
    { value: '', label: '全部嵌入模型' },
    ...models.map((m) => ({ value: m, label: m })),
  ]
})

/** 当前页展示数据：应用嵌入模型筛选 */
const filteredList = computed(() => {
  if (!modelFilter.value) return kbList.value
  return kbList.value.filter((k) => k.embeddingModel === modelFilter.value)
})

/**
 * 图标多色配色：按知识库 ID 哈希在主题色板中稳定取色，
 * 同一知识库在翻页/筛选后颜色保持不变，列表整体呈现多彩效果。
 */
const iconTones = ['indigo', 'violet', 'blue', 'emerald', 'amber', 'rose'] as const

function iconToneClass(id: string): string {
  // id 缺失时按空串取色，保证渲染函数不抛异常（避免整页 DOM 冻结）
  const key = id ?? ''
  let hash = 0
  for (let i = 0; i < key.length; i++) hash = (hash * 31 + key.charCodeAt(i)) >>> 0
  return `kb-icon-${iconTones[hash % iconTones.length]}`
}

/** 关键词变化：防抖 300ms 后触发服务端搜索，页码重置为 1 */
let keywordTimer: ReturnType<typeof setTimeout> | undefined
watch(keyword, () => {
  if (keywordTimer) clearTimeout(keywordTimer)
  keywordTimer = setTimeout(() => {
    keywordTimer = undefined
    if (page.value === 1) void loadKbList()
    else page.value = 1
  }, 300)
})

/** 翻页 / 调整每页条数：重新请求服务端 */
watch([page, pageSize], () => {
  loadKbList()
})

/** 取消待触发的关键词防抖搜索 */
function cancelPendingKeywordSearch(): void {
  if (keywordTimer) {
    clearTimeout(keywordTimer)
    keywordTimer = undefined
  }
}

/** 操作反馈统一走全局浮动提示（utils/toast） */

const router = useRouter()

/**
 * 进入知识库文档管理页：SPA 内路由跳转无刷新无卡顿；
 * id 缺失（异常数据）时以浮动提示说明，不发起无效导航。
 * 名称经 query 透传，供文档页页头直接展示，避免额外请求。
 */
function goDocs(item: KbItem): void {
  if (!item.id) {
    showToast('该知识库缺少 ID，无法进入文档管理', 'error')
    return
  }
  void router.push({
    name: 'admin-kb-docs',
    params: { id: item.id },
    query: item.name ? { name: item.name } : undefined,
  })
}

/** 新增知识库弹窗显隐 */
const createOpen = ref(false)

/** 新增知识库：打开弹窗 */
function handleCreate(): void {
  createOpen.value = true
}

/** 弹窗内创建成功：提示并回到第 1 页刷新列表（新库按创建时间倒序在首页） */
function handleCreated(): void {
  showToast('知识库创建成功')
  cancelPendingKeywordSearch()
  if (page.value === 1) void loadKbList()
  else page.value = 1
}

/** 搜索按钮触发：立即执行服务端搜索并给出结果数反馈 */
async function handleSearch(): Promise<void> {
  cancelPendingKeywordSearch()
  page.value = 1
  await loadKbList()
  showToast(serverTotal.value ? `找到 ${serverTotal.value} 个匹配的知识库` : '未找到匹配的知识库')
}

/** 重命名 / 删除弹窗显隐与目标条目 */
const renameOpen = ref(false)
const deleteOpen = ref(false)
const activeKb = ref<KbItem | null>(null)

/** 重命名：打开弹窗（id 缺失时不发起无效请求） */
function handleRename(item: KbItem): void {
  if (!item.id) {
    showToast('该知识库缺少 ID，无法重命名', 'error')
    return
  }
  activeKb.value = item
  renameOpen.value = true
}

/** 重命名成功：提示并刷新当前页（服务端按更新时间/名称返回新数据） */
function handleRenamed(): void {
  showToast('知识库重命名成功')
  void loadKbList()
}

/** 删除：打开确认弹窗（id 缺失时不发起无效请求） */
function handleDelete(item: KbItem): void {
  if (!item.id) {
    showToast('该知识库缺少 ID，无法删除', 'error')
    return
  }
  activeKb.value = item
  deleteOpen.value = true
}

/** 删除成功：提示并刷新；当前页删空且不在第 1 页时回退一页 */
function handleDeleted(): void {
  showToast('知识库删除成功')
  cancelPendingKeywordSearch()
  if (kbList.value.length === 1 && page.value > 1) page.value -= 1
  else void loadKbList()
}

/** 文档管理：主操作入口，进入该知识库的文档管理页 */
function handleDocs(item: KbItem): void {
  goDocs(item)
}
</script>

<template>
  <div class="adm-page">
    <!-- 顶部标题区 -->
    <AdminPageHead title="知识库" desc="管理用于对话检索的知识库、嵌入模型与文档集合">
      <button class="adm-btn adm-btn-primary" type="button" @click="handleCreate">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
          <line x1="12" y1="5" x2="12" y2="19" />
          <line x1="5" y1="12" x2="19" y2="12" />
        </svg>
        新增知识库
      </button>
    </AdminPageHead>

    <!-- 主卡片：工具栏 + 列表 + 分页整合在同一容器 -->
    <div class="adm-grid">
      <article class="adm-card adm-span-12 kb-card">
        <!-- 卡片顶部工具栏 -->
        <div class="kb-toolbar">
          <div class="kb-toolbar-left">
            <div class="kb-search">
              <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
                <circle cx="11" cy="11" r="8" />
                <line x1="21" y1="21" x2="16.65" y2="16.65" />
              </svg>
              <input
                  v-model="keyword"
                  class="kb-search-input"
                  type="text"
                  placeholder="搜索知识库名称或 Collection..."
                  aria-label="搜索知识库名称或 Collection"
                  @keydown.enter="handleSearch"
              />
            </div>
            <CommonSelect
                v-model="modelFilter"
                class="kb-model-filter"
                :options="modelOptions"
                aria-label="嵌入模型筛选"
            />
          </div>
          <div class="kb-toolbar-right">
            <button
                class="kb-refresh-btn"
                :class="{ loading: refreshing }"
                type="button"
                :disabled="refreshing"
                aria-label="刷新知识库列表"
                @click="handleRefresh"
            >
              <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M21 12a9 9 0 1 1-2.64-6.36" />
                <polyline points="21 3 21 9 15 9" />
              </svg>
              刷新
            </button>
            <div class="kb-view-toggle" role="group" aria-label="视图切换">
              <button
                  type="button"
                  :class="{ active: viewMode === 'list' }"
                  title="列表视图"
                  aria-label="列表视图"
                  @click="viewMode = 'list'"
              >
                <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                  <line x1="8" y1="6" x2="21" y2="6" />
                  <line x1="8" y1="12" x2="21" y2="12" />
                  <line x1="8" y1="18" x2="21" y2="18" />
                  <circle cx="3.5" cy="6" r="1" fill="currentColor" stroke="none" />
                  <circle cx="3.5" cy="12" r="1" fill="currentColor" stroke="none" />
                  <circle cx="3.5" cy="18" r="1" fill="currentColor" stroke="none" />
                </svg>
              </button>
              <button
                  type="button"
                  :class="{ active: viewMode === 'card' }"
                  title="卡片视图"
                  aria-label="卡片视图"
                  @click="viewMode = 'card'"
              >
                <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="3" y="3" width="7.5" height="7.5" rx="1.5" />
                  <rect x="13.5" y="3" width="7.5" height="7.5" rx="1.5" />
                  <rect x="3" y="13.5" width="7.5" height="7.5" rx="1.5" />
                  <rect x="13.5" y="13.5" width="7.5" height="7.5" rx="1.5" />
                </svg>
              </button>
            </div>
          </div>
        </div>

        <!-- 加载中 -->
        <div v-if="loading" class="kb-empty" aria-busy="true">
          <span class="kb-loading-spinner" aria-hidden="true"></span>
          <p class="kb-empty-title">正在加载知识库…</p>
        </div>

        <!-- 列表视图：12 栅格结构化表格 -->
        <template v-else-if="filteredList.length">
          <div v-if="viewMode === 'list'" class="kb-thead kb-grid">
            <span>知识库信息</span>
            <span>嵌入模型</span>
            <span>Collection</span>
            <span>创建与更新</span>
            <span class="kb-th-right">操作</span>
          </div>

          <ul v-if="viewMode === 'list'" class="kb-list">
            <li v-for="(k, index) in filteredList" :key="k.id || `kb-${index}`" class="kb-row kb-grid">
              <!-- 知识库信息 -->
              <div class="kb-info">
                <span class="kb-icon" :class="iconToneClass(k.id)" aria-hidden="true">
                  <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <ellipse cx="12" cy="5" rx="9" ry="3" />
                    <path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5" />
                    <path d="M3 12c0 1.66 4 3 9 3s9-1.34 9-3" />
                  </svg>
                </span>
                <div class="kb-info-text">
                  <p class="kb-name-row">
                    <button
                        class="kb-name kb-name-link"
                        type="button"
                        :title="`进入「${k.name}」文档管理`"
                        @click="goDocs(k)"
                    >{{ k.name }}</button>
                    <span class="kb-status"><i class="kb-status-dot" aria-hidden="true"></i>已就绪</span>
                  </p>
                  <p class="kb-time">更新于 {{ k.updatedAt }}</p>
                </div>
              </div>

              <!-- 嵌入模型 -->
              <div class="kb-tags">
                <code class="kb-mono">{{ k.embeddingModel }}</code>
              </div>

              <!-- Collection -->
              <div class="kb-tags">
                <code class="kb-mono">{{ k.collectionName }}</code>
              </div>

              <!-- 创建与更新 -->
              <div class="kb-people">
                <span class="kb-avatar" aria-hidden="true">{{ (k.createBy || '?').slice(0, 1).toUpperCase() }}</span>
                <div class="kb-people-text">
                  <p>创建人 {{ k.createBy || '—' }}</p>
                  <p>更新人 {{ k.updateBy || '—' }}</p>
                </div>
              </div>

              <!-- 操作区 -->
              <div class="kb-actions">
                <button class="adm-btn adm-btn-sm kb-btn-doc" type="button" @click="handleDocs(k)">文档管理</button>
                <button class="kb-icon-btn" type="button" title="重命名" aria-label="重命名" @click="handleRename(k)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M17 3a2.85 2.85 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z" />
                  </svg>
                </button>
                <button class="kb-icon-btn kb-icon-danger" type="button" title="删除" aria-label="删除" @click="handleDelete(k)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M3 6h18" />
                    <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
                    <path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
                  </svg>
                </button>
              </div>
            </li>
          </ul>

          <!-- 卡片视图 -->
          <div v-else class="kb-cards">
            <article v-for="(k, index) in filteredList" :key="k.id || `kb-${index}`" class="kb-card-item">
              <header class="kb-card-head">
                <span class="kb-icon" :class="iconToneClass(k.id)" aria-hidden="true">
                  <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <ellipse cx="12" cy="5" rx="9" ry="3" />
                    <path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5" />
                    <path d="M3 12c0 1.66 4 3 9 3s9-1.34 9-3" />
                  </svg>
                </span>
                <div class="kb-card-title-wrap">
                  <button
                      class="kb-name kb-name-link"
                      type="button"
                      :title="`进入「${k.name}」文档管理`"
                      @click="goDocs(k)"
                  >{{ k.name }}</button>
                  <span class="kb-status"><i class="kb-status-dot" aria-hidden="true"></i>已就绪</span>
                </div>
              </header>
              <div class="kb-tags">
                <code class="kb-mono">Model: {{ k.embeddingModel }}</code>
                <code class="kb-mono">Collection: {{ k.collectionName }}</code>
              </div>
              <p class="kb-card-meta">更新于 {{ k.updatedAt }}</p>
              <footer class="kb-card-foot">
                <span class="kb-card-people">
                  <span class="kb-avatar kb-avatar-sm" aria-hidden="true">{{ (k.createBy || '?').slice(0, 1).toUpperCase() }}</span>
                  创建人 {{ k.createBy || '—' }}
                </span>
                <span class="kb-card-ops">
                  <button class="adm-btn adm-btn-sm kb-btn-doc" type="button" @click="handleDocs(k)">文档管理</button>
                  <button class="kb-icon-btn" type="button" title="重命名" aria-label="重命名" @click="handleRename(k)">
                    <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <path d="M17 3a2.85 2.85 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z" />
                    </svg>
                  </button>
                  <button class="kb-icon-btn kb-icon-danger" type="button" title="删除" aria-label="删除" @click="handleDelete(k)">
                    <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <path d="M3 6h18" />
                      <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
                      <path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
                    </svg>
                  </button>
                </span>
              </footer>
            </article>
          </div>
        </template>

        <!-- 空状态：列表为空时在列表区域中央展示占位图形 -->
        <div v-else class="kb-empty-visual" role="img" aria-label="暂无知识库">
          <svg viewBox="0 0 200 150" width="200" height="150" fill="none" aria-hidden="true">
            <circle cx="36" cy="34" r="5" fill="var(--adm-primary-soft, #eef2ff)" />
            <circle cx="164" cy="42" r="4" fill="var(--adm-primary-soft, #eef2ff)" />
            <circle cx="176" cy="96" r="5" fill="var(--adm-primary-soft, #eef2ff)" />
            <circle cx="24" cy="92" r="3" fill="var(--adm-primary-soft, #eef2ff)" />
            <rect x="120" y="14" width="28" height="36" rx="5" fill="#fff" stroke="#c7d2fe" stroke-width="2" />
            <line x1="126" y1="26" x2="142" y2="26" stroke="#c7d2fe" stroke-width="2" stroke-linecap="round" />
            <line x1="126" y1="33" x2="138" y2="33" stroke="#c7d2fe" stroke-width="2" stroke-linecap="round" />
            <line x1="126" y1="40" x2="140" y2="40" stroke="#c7d2fe" stroke-width="2" stroke-linecap="round" />
            <g stroke="var(--adm-text-3, #94a3b8)" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
              <ellipse cx="92" cy="48" rx="32" ry="9" />
              <path d="M60 48v52c0 5 14.3 9 32 9s32-4 32-9V48" />
              <path d="M60 78c0 5 14.3 9 32 9s32-4 32-9" />
            </g>
            <ellipse cx="94" cy="132" rx="56" ry="7" fill="var(--adm-primary-soft, #eef2ff)" />
          </svg>
        </div>

        <!-- 底部分页栏：浅灰背景带贯通卡片全宽，区间统计 + 每页条数 + 页码 -->
        <div class="kb-footer">
          <CommonPagination
              v-model:page="page"
              v-model:page-size="pageSize"
              :total="serverTotal"
              :show-jumper="false"
          />
        </div>
      </article>
    </div>

    <!-- 新增知识库弹窗 -->
    <KnowledgeCreateModal v-model:open="createOpen" @success="handleCreated" />

    <!-- 重命名知识库弹窗 -->
    <KnowledgeRenameModal
        v-model:open="renameOpen"
        :kb-id="activeKb?.id ?? ''"
        :current-name="activeKb?.name ?? ''"
        @success="handleRenamed"
    />

    <!-- 删除知识库确认弹窗 -->
    <KnowledgeDeleteModal
        v-model:open="deleteOpen"
        :kb-id="activeKb?.id ?? ''"
        :kb-name="activeKb?.name ?? ''"
        @success="handleDeleted"
    />
  </div>
</template>

<style scoped>
/* 主卡片不做悬停浮起（列表容器保持稳定，避免整卡位移） */
.kb-card:hover {
  transform: none;
  box-shadow: var(--adm-shadow);
}

/* 主卡片：移除默认内边距，内容留 20px 水平边距（与用户列表页口径一致）。
   不可用 overflow: hidden 裁剪圆角——会剪掉工具栏/分页栏向下弹出的下拉菜单 */
.kb-card {
  padding: 0;
}

/* ===== 工具栏：内容留 20px 水平边距，底部分隔线贯通卡片全宽 ===== */
.kb-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px 16px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
}

.kb-toolbar-left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  flex: 1;
  min-width: 0;
}

.kb-toolbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
}

/* 搜索输入框：带图标的轻量输入 */
.kb-search {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 260px;
  max-width: 100%;
  height: 36px;
  padding: 0 12px;
  background: var(--adm-bg, #f5f7fb);
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 11px;
  color: var(--adm-text-3, #94a3b8);
  transition: border-color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
}

.kb-search:focus-within {
  border-color: var(--adm-primary, #6366f1);
  background: #fff;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.kb-search-input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  outline: none;
  font-family: inherit;
  font-size: 13px;
  color: var(--adm-text, #0f172a);
}

/* 覆盖 admin.css 的 .adm-shell input:focus-visible 全局键盘焦点框（优先级更高）：
   聚焦反馈由外层 .kb-search:focus-within 的主色边框 + 光圈统一呈现，
   输入框自身不叠加任何内部边框 */
.kb-search-input:focus-visible {
  outline: none;
}

.kb-search-input::placeholder {
  color: var(--adm-text-3, #94a3b8);
}

/* 模型筛选下拉 */
.kb-model-filter {
  width: 168px;
  flex: none;
}

/* 刷新按钮：白底描边轻量按钮，图标用主色（与图 1 样式一致） */
.kb-refresh-btn {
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

.kb-refresh-btn svg {
  color: var(--adm-primary, #6366f1);
}

.kb-refresh-btn:hover:not(:disabled) {
  border-color: var(--adm-primary, #6366f1);
  color: var(--adm-primary-deep, #4f46e5);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.kb-refresh-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.kb-refresh-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 加载中：刷新图标旋转 */
.kb-refresh-btn.loading svg {
  animation: kb-spin 0.8s linear infinite;
}

/* 视图切换按钮组 */
.kb-view-toggle {
  display: inline-flex;
  padding: 3px;
  background: var(--adm-bg, #f5f7fb);
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 10px;
}

.kb-view-toggle button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 28px;
  border: none;
  border-radius: 7px;
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease, box-shadow 0.2s ease;
}

.kb-view-toggle button:hover {
  color: var(--adm-text, #0f172a);
}

.kb-view-toggle button.active {
  background: #fff;
  color: var(--adm-primary-deep, #4f46e5);
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.1);
}

/* ===== 12 栅格结构化表格 ===== */
.kb-grid {
  display: grid;
  grid-template-columns: minmax(0, 4fr) minmax(0, 2.2fr) minmax(0, 1.8fr) minmax(0, 2.2fr) minmax(0, 1.8fr);
  gap: 16px;
  align-items: center;
}

/* 表头：浅灰背景带贯通卡片全宽，与行区域形成层次区分 */
.kb-thead {
  padding: 10px 20px;
  background: #f9fafb;
  font-size: 12px;
  font-weight: 600;
  color: var(--adm-text-3, #94a3b8);
  user-select: none;
}

.kb-th-right {
  text-align: right;
}

.kb-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 行分隔线与 hover 背景贯通卡片全宽，内容统一留 20px 水平边距 */
.kb-row {
  padding: 14px 20px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  transition: background 0.2s ease;
}

.kb-row:hover {
  background: #f8fafd;
}

/* --- 第一列：知识库信息 --- */
.kb-info {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.kb-icon {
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

/* 图标多色配色：柔和浅底 + 同系深色图标（与整体主题协调） */
.kb-icon.kb-icon-indigo {
  background: #eef2ff;
  color: #4f46e5;
}

.kb-icon.kb-icon-violet {
  background: #f5f3ff;
  color: #7c3aed;
}

.kb-icon.kb-icon-blue {
  background: #eff6ff;
  color: #2563eb;
}

.kb-icon.kb-icon-emerald {
  background: #ecfdf5;
  color: #059669;
}

.kb-icon.kb-icon-amber {
  background: #fffbeb;
  color: #d97706;
}

.kb-icon.kb-icon-rose {
  background: #fff1f2;
  color: #e11d48;
}

.kb-info-text {
  flex: 1;
  min-width: 0;
}

/* 名称行：名称 + 状态胶囊同行排布 */
.kb-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  min-width: 0;
}

.kb-name-row .kb-status {
  flex: none;
}

.kb-name {
  margin: 0;
  min-width: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 名称可点击跳转文档管理页：还原按钮默认样式，hover 主色反馈 */
.kb-name-link {
  padding: 0;
  border: none;
  background: none;
  font-family: inherit;
  font-size: inherit;
  font-weight: inherit;
  text-align: left;
  cursor: pointer;
  transition: color 0.2s ease;
}

.kb-name-link:hover {
  color: var(--adm-primary-deep, #4f46e5);
}

.kb-name-link:active {
  opacity: 0.65;
}

.kb-name-link:focus-visible {
  outline: 2px solid var(--adm-primary, #6366f1);
  outline-offset: 2px;
  border-radius: 4px;
}

.kb-time {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
  font-variant-numeric: tabular-nums;
}

/* 状态胶囊：绿色小圆点 */
.kb-status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex: none;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(16, 185, 129, 0.1);
  color: #059669;
  font-size: 12px;
  font-weight: 500;
  white-space: nowrap;
}

.kb-status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--adm-green, #10b981);
}

/* --- 第二/三列：嵌入模型、Collection 等宽胶囊（各自独立一列） --- */
.kb-tags {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  min-width: 0;
}

.kb-mono {
  max-width: 100%;
  padding: 3px 9px;
  border-radius: 7px;
  background: #f1f5f9;
  color: #475569;
  font-family: ui-monospace, SFMono-Regular, 'SF Mono', Menlo, Consolas, monospace;
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* --- 第三列：创建与更新 --- */
.kb-people {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}

.kb-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  flex: none;
  border-radius: 50%;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-size: 12px;
  font-weight: 600;
}

.kb-avatar-sm {
  width: 22px;
  height: 22px;
  font-size: 11px;
}

.kb-people-text p {
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* --- 第四列：操作区 --- */
.kb-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}

/* 主操作：浅紫按钮 */
.kb-btn-doc {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  border-color: transparent;
}

.kb-btn-doc:hover:not(:disabled) {
  background: #e0e7ff;
  border-color: #c7d2fe;
  color: var(--adm-primary-deep, #4f46e5);
}

/* 次要操作：轻量图标按钮 */
.kb-icon-btn {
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

.kb-icon-btn:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.kb-icon-danger:hover {
  background: #fef2f2;
  color: #dc2626;
}

/* ===== 卡片视图 ===== */
/* 卡片视图：主卡片内边距已移除，网格自行补 20px 水平边距 */
.kb-cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 16px;
  padding: 16px 20px 8px;
}

.kb-card-item {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  background: #fff;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 12px;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.kb-card-item:hover {
  border-color: #c7d2fe;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.06), 0 12px 26px rgba(79, 70, 229, 0.08);
}

.kb-card-head {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.kb-card-title-wrap {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
}

.kb-card-meta {
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
  font-variant-numeric: tabular-nums;
}

.kb-card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--adm-border, #e9edf5);
}

.kb-card-people {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
}

.kb-card-ops {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex: none;
}

/* ===== 加载中 ===== */
.kb-loading-spinner {
  width: 28px;
  height: 28px;
  margin-top: 10px;
  border: 3px solid var(--adm-border, #e9edf5);
  border-top-color: var(--adm-primary, #6366f1);
  border-radius: 50%;
  animation: kb-spin 0.8s linear infinite;
}

@keyframes kb-spin {
  to {
    transform: rotate(360deg);
  }
}

/* ===== 空状态 ===== */
.kb-empty-visual {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 300px;
  padding: 24px;
}

.kb-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 56px 24px;
  text-align: center;
  color: var(--adm-text-3, #94a3b8);
}

.kb-empty-title {
  margin: 10px 0 0;
  font-size: 15px;
  font-weight: 500;
  color: var(--adm-text-2, #64748b);
}

/* ===== 底部分页栏：浅灰背景带贯通卡片全宽，收紧上下间距 =====
   灰底贴卡片底边，补 15px 底部圆角（卡片 16px - 1px 边框）避免方角盖住卡片圆角 */
.kb-footer {
  padding: 0 20px 12px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  background: #f9fafb;
  border-radius: 0 0 15px 15px;
}

/* 分页组件自带的顶部间距在灰底带内收紧 */
.kb-footer :deep(.pag) {
  padding-top: 12px;
}

/* ===== 窄屏适配 ===== */
@media (max-width: 1100px) {
  .kb-grid {
    grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr);
    row-gap: 12px;
  }

  .kb-grid .kb-info {
    grid-column: 1 / -1;
  }

  .kb-grid .kb-people {
    grid-column: 1;
  }

  .kb-grid .kb-actions {
    grid-column: 2;
    justify-content: flex-end;
  }
}

@media (max-width: 900px) {
  .kb-grid {
    grid-template-columns: 1fr;
  }

  .kb-grid .kb-actions {
    grid-column: auto;
    justify-content: flex-start;
  }

  .kb-th-right {
    text-align: left;
  }

  .kb-search {
    width: 100%;
  }

  .kb-model-filter {
    flex: 1;
  }
}

@media (prefers-reduced-motion: reduce) {
  .kb-row,
  .kb-card-item,
  .kb-view-toggle button,
  .kb-refresh-btn,
  .kb-icon-btn,
  .kb-search {
    transition: none !important;
  }

  .kb-refresh-btn.loading svg {
    animation: none !important;
  }
}
</style>
