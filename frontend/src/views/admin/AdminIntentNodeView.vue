<script setup lang="ts">
/**
 * 管理后台 · 意图节点页（AI 能力 / 意图管理）
 *
 * 左右主从布局：左侧为意图树导航（选中态高亮），右侧为选中节点的详情面板
 * （层级/父节点/排序/状态元信息 + 语义描述 + 示例问题 + 操作按钮）。
 * 数据来源：GET /api/intent/tree（后端已组装为树结构）。
 * 操作：新增意图（页头）、添加子意图（详情面板，新增弹窗锁定父节点）、
 * 操作：新增意图（页头）、添加子意图（详情面板，新增弹窗锁定父节点）、
 * 编辑（PUT 全字段更新，支持改父节点/层级）、删除（DELETE 逻辑删除）。
 * 视觉与结构复用术语字典页的设计体系。
 */
import { computed, onMounted, ref } from 'vue'
import AdminPageHead from './AdminPageHead.vue'
import IntentTreeNode from './IntentTreeNode.vue'
import IntentNodeCreateModal from './IntentNodeCreateModal.vue'
import IntentNodeEditModal from './IntentNodeEditModal.vue'
import IntentNodeDeleteModal from './IntentNodeDeleteModal.vue'
import { getIntentTree, intentKindText, type IntentTreeVO } from '@/api/intentNode'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'

/** 当前意图树（来自后端接口，根节点数组） */
const tree = ref<IntentTreeVO[]>([])

/** 加载态与错误态：左导航显示加载占位/错误重试，右面板显示引导文案 */
const loading = ref(false)
const loadError = ref('')

/** 拉取意图树：失败时保留旧数据并 toast 提示，导航区显示错误空态 */
async function loadTree(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    tree.value = (await getIntentTree()) ?? []
    ensureSelection()
  } catch (err) {
    loadError.value = err instanceof ApiError ? err.message : '意图树加载失败'
    showToast(loadError.value, 'error')
  } finally {
    loading.value = false
  }
}

onMounted(loadTree)

/** 刷新按钮：请求期间图标持续旋转；响应过快时补足最小旋转时长，保证动画完整可见后平滑停止 */
const MIN_SPIN_MS = 600
const spinning = ref(false)
let spinTimer: ReturnType<typeof setTimeout> | undefined
const refreshing = computed(() => loading.value || spinning.value)

async function handleRefresh(): Promise<void> {
  spinning.value = true
  const startedAt = Date.now()
  await loadTree()
  const remain = MIN_SPIN_MS - (Date.now() - startedAt)
  if (spinTimer) clearTimeout(spinTimer)
  spinTimer = setTimeout(() => {
    spinning.value = false
  }, Math.max(remain, 0))
}

/* ===== 选中节点 ===== */

/** 按 intentCode 深度优先查找节点 */
function findNode(nodes: IntentTreeVO[], code: string | null): IntentTreeVO | null {
  if (!code) return null
  for (const n of nodes) {
    if (n.intentCode === code) return n
    const hit = findNode(n.children ?? [], code)
    if (hit) return hit
  }
  return null
}

/** 当前选中的 intentCode（null = 未选中） */
const selectedCode = ref<string | null>(null)

/** 当前选中节点（树刷新后节点可能被删除，实时反查） */
const selectedNode = computed(() => findNode(tree.value, selectedCode.value))

/** 选中节点；树刷新后原节点不存在时回退到第一个根节点 */
function ensureSelection(): void {
  if (!tree.value.length) {
    selectedCode.value = null
    return
  }
  if (!findNode(tree.value, selectedCode.value)) {
    selectedCode.value = tree.value[0]?.intentCode ?? null
  }
}

function handleSelect(node: IntentTreeVO): void {
  selectedCode.value = node.intentCode
}

/** 树内节点总数（含根与全部子孙），用于导航区统计 */
function countNodes(nodes: IntentTreeVO[]): number {
  return nodes.reduce((sum, n) => sum + 1 + countNodes(n.children ?? []), 0)
}

const nodeCount = computed(() => countNodes(tree.value))

/** 右侧详情面板的占位文案（随加载/错误/空态切换） */
const detailPlaceholder = computed(() => {
  if (loading.value) return '正在加载意图树…'
  if (loadError.value) return '意图树加载失败，请在左侧重试'
  if (!tree.value.length) return '点击右上角「新增意图」创建第一个根节点'
  return '从左侧选择一个意图节点查看详情'
})

/** 示例问题解析：examples 为 JSON 数组字符串，解析失败时按行拆分兜底 */
const exampleList = computed<string[]>(() => {
  const raw = selectedNode.value?.examples
  if (!raw) return []
  try {
    const parsed: unknown = JSON.parse(raw)
    if (Array.isArray(parsed)) return parsed.map(String).filter(Boolean)
  } catch {
    /* 非法 JSON 时按行拆分 */
  }
  return raw.split('\n').map((s) => s.trim()).filter(Boolean)
})

/** 扁平化整棵树（带深度），生成新增弹窗的父节点下拉选项 */
function flattenTree(nodes: IntentTreeVO[], depth = 0, acc: { node: IntentTreeVO; depth: number }[] = []) {
  for (const n of nodes) {
    acc.push({ node: n, depth })
    flattenTree(n.children ?? [], depth + 1, acc)
  }
  return acc
}

const parentOptions = computed(() => [
  { value: '', label: '根节点（一级意图）', level: 0 },
  ...flattenTree(tree.value).map(({ node, depth }) => ({
    value: node.intentCode,
    label: `${'　'.repeat(depth)}${node.name}（${node.intentCode}）`,
    level: depth + 1,
  })),
])

/* ===== 新增意图 ===== */

/** 新增弹窗显隐与预选父节点（null = 弹窗内自选） */
const createOpen = ref(false)
const createParent = ref<IntentTreeVO | null>(null)

/** 页头新增：创建根节点或自选父节点 */
function handleCreate(): void {
  createParent.value = null
  createOpen.value = true
}

/** 详情面板添加子意图：锁定父节点为当前选中节点 */
function handleAddChild(node: IntentTreeVO): void {
  createParent.value = node
  createOpen.value = true
}

/** 创建成功：提示、刷新意图树并选中新节点所在分支 */
function handleCreated(): void {
  showToast('意图创建成功')
  loadTree()
}

/* ===== 编辑意图 ===== */

/** 编辑弹窗显隐与目标节点 */
const editOpen = ref(false)
const editNode = ref<IntentTreeVO | null>(null)

function handleEdit(node: IntentTreeVO): void {
  editNode.value = node
  editOpen.value = true
}

/** 编辑弹窗父节点选项：排除自身及全部子孙，防止把节点挂到自己的子树形成环 */
const editParentOptions = computed(() => {
  const node = editNode.value
  if (!node) return parentOptions.value
  const excluded = new Set<string>([node.intentCode])
  const collect = (n: IntentTreeVO): void => {
    excluded.add(n.intentCode)
    for (const c of n.children ?? []) collect(c)
  }
  for (const c of node.children ?? []) collect(c)
  return parentOptions.value.filter((o) => !excluded.has(o.value))
})

/** 编辑成功：提示并刷新意图树 */
function handleEdited(): void {
  showToast('意图保存成功')
  loadTree()
}

/* ===== 删除意图 ===== */

/** 删除弹窗显隐与目标节点 */
const deleteOpen = ref(false)
const deleteNode = ref<IntentTreeVO | null>(null)

function handleRemove(node: IntentTreeVO): void {
  deleteNode.value = node
  deleteOpen.value = true
}

/** 删除成功：提示并刷新意图树 */
function handleDeleted(): void {
  showToast('意图删除成功')
  loadTree()
}
</script>

<template>
  <div class="adm-page">
    <!-- 顶部标题区 -->
    <AdminPageHead title="意图节点" desc="维护意图识别的意图树结构与识别素材（语义描述与示例问题）">
      <button class="adm-btn adm-btn-primary" type="button" @click="handleCreate">
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
          <line x1="12" y1="5" x2="12" y2="19" />
          <line x1="5" y1="12" x2="19" y2="12" />
        </svg>
        新增意图
      </button>
    </AdminPageHead>

    <!-- 主卡片：左树导航 + 右节点详情 -->
    <div class="adm-grid">
      <article class="adm-card adm-span-12 intents-card">
        <div class="intents-layout">
          <!-- 左：意图树导航 -->
          <aside class="intents-nav">
            <div class="intents-nav-head">
              <div class="intents-stat">
                <span class="intents-stat-num">{{ nodeCount }}</span>
                <span class="intents-stat-label">个意图节点</span>
              </div>
              <button
                  class="intents-refresh-btn"
                  :class="{ loading: refreshing }"
                  type="button"
                  :disabled="refreshing"
                  aria-label="刷新意图树"
                  @click="handleRefresh"
              >
                <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M21 12a9 9 0 1 1-2.64-6.36" />
                  <polyline points="21 3 21 9 15 9" />
                </svg>
                刷新
              </button>
            </div>

            <div class="intents-nav-body">
              <ul v-if="!loading && !loadError && tree.length" class="intents-tree">
                <IntentTreeNode
                    v-for="root in tree"
                    :key="root.intentCode"
                    :node="root"
                    :depth="0"
                    :selected-code="selectedCode"
                    @select="handleSelect"
                />
              </ul>

              <!-- 加载中 -->
              <div v-else-if="loading" class="intents-nav-empty" role="status" aria-label="加载中">
                <span class="intents-loading-spinner" aria-hidden="true"></span>
                <p>正在加载意图树…</p>
              </div>

              <!-- 加载失败：错误空态引导重试 -->
              <div v-else-if="loadError" class="intents-nav-empty" role="alert">
                <p>意图树加载失败：{{ loadError }}</p>
                <button class="adm-btn adm-btn-ghost" type="button" @click="loadTree">重新加载</button>
              </div>

              <!-- 无意图空态 -->
              <div v-else class="intents-nav-empty">
                <svg viewBox="0 0 24 24" width="30" height="30" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <rect x="9" y="2.5" width="6" height="5" rx="1.5" />
                  <rect x="2.5" y="16.5" width="6" height="5" rx="1.5" />
                  <rect x="15.5" y="16.5" width="6" height="5" rx="1.5" />
                  <path d="M12 7.5V11" />
                  <path d="M5.5 16.5V14a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v2.5" />
                  <path d="M12 11v3" />
                </svg>
                <p>还没有意图节点</p>
              </div>
            </div>
          </aside>

          <!-- 右：选中节点详情 -->
          <section class="intents-detail">
            <template v-if="selectedNode">
              <!-- 标题区：名称 + 意图标识 + 层级/状态 -->
              <header class="intents-detail-head">
                <div class="intents-detail-title">
                  <h2 class="intents-detail-name">{{ selectedNode.name }}</h2>
                  <span class="intents-detail-code">{{ selectedNode.intentCode }}</span>
                </div>
                <div class="intents-detail-badges">
                  <span class="intents-pill" :class="selectedNode.kind === 1 ? 'intents-pill-kb' : 'intents-pill-sys'">
                    {{ intentKindText(selectedNode.kind) }}
                  </span>
                  <span class="intents-pill intents-pill-level">L{{ selectedNode.level }}</span>
                  <span class="intents-pill" :class="selectedNode.enabled === 1 ? 'intents-pill-on' : 'intents-pill-off'">
                    <i class="intents-pill-dot" aria-hidden="true"></i>
                    {{ selectedNode.enabled === 1 ? '启用' : '停用' }}
                  </span>
                </div>
              </header>

              <!-- 元信息卡片组 -->
              <dl class="intents-meta">
                <div class="intents-meta-item">
                  <dt>意图类型</dt>
                  <dd>{{ intentKindText(selectedNode.kind) }}</dd>
                </div>
                <div class="intents-meta-item">
                  <dt>层级</dt>
                  <dd>L{{ selectedNode.level }}</dd>
                </div>
                <div class="intents-meta-item">
                  <dt>父节点</dt>
                  <dd>{{ selectedNode.parentCode ?? '—（根节点）' }}</dd>
                </div>
                <div class="intents-meta-item">
                  <dt>同级排序</dt>
                  <dd>{{ selectedNode.sortOrder }}</dd>
                </div>
                <div class="intents-meta-item">
                  <dt>状态</dt>
                  <dd>{{ selectedNode.enabled === 1 ? '启用' : '停用' }}</dd>
                </div>
              </dl>

              <!-- 语义描述 -->
              <section class="intents-section">
                <h3 class="intents-section-title">语义描述</h3>
                <p class="intents-desc" :class="{ 'intents-desc-muted': !selectedNode.description }">
                  {{ selectedNode.description || '暂无语义描述' }}
                </p>
              </section>

              <!-- 示例问题 -->
              <section class="intents-section">
                <h3 class="intents-section-title">示例问题（{{ exampleList.length }}）</h3>
                <ul v-if="exampleList.length" class="intents-examples">
                  <li v-for="(question, index) in exampleList" :key="index">{{ question }}</li>
                </ul>
                <p v-else class="intents-desc intents-desc-muted">暂无示例问题</p>
              </section>

              <!-- 时间与操作 -->
              <p class="intents-times">
                创建于 {{ selectedNode.createTime }} · 更新于 {{ selectedNode.updateTime }}
              </p>

              <div class="intents-detail-actions">
                <button class="adm-btn adm-btn-primary" type="button" @click="handleAddChild(selectedNode)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                    <line x1="12" y1="5" x2="12" y2="19" />
                    <line x1="5" y1="12" x2="19" y2="12" />
                  </svg>
                  添加子意图
                </button>
                <button class="adm-btn adm-btn-ghost" type="button" @click="handleEdit(selectedNode)">编辑</button>
                <button class="adm-btn adm-btn-ghost intents-btn-danger" type="button" @click="handleRemove(selectedNode)">删除</button>
              </div>
            </template>

            <!-- 未选中 / 加载中 / 空态占位 -->
            <div v-else class="intents-detail-empty">
              <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <rect x="3" y="4" width="18" height="16" rx="3" />
                <path d="M3 10h18" />
                <path d="M9 10v10" />
                <path d="M15 14h.01" />
              </svg>
              <p>{{ detailPlaceholder }}</p>
            </div>
          </section>
        </div>

        <!-- 底部说明栏：浅灰背景带贯通卡片全宽 -->
        <div class="intents-footer">
          <p class="intents-footer-tip">
            意图树用于 RAG 流程的意图识别阶段：节点语义描述与示例问题将作为 LLM 分类的判断素材，知识库意图命中后才触发知识库检索，停用节点不参与识别
          </p>
        </div>
      </article>
    </div>

    <!-- 新增意图弹窗 -->
    <IntentNodeCreateModal
        v-model:open="createOpen"
        :parent-node="createParent"
        :parent-options="parentOptions"
        @success="handleCreated"
    />

    <!-- 编辑意图弹窗 -->
    <IntentNodeEditModal
        v-model:open="editOpen"
        :node="editNode"
        :parent-options="editParentOptions"
        @success="handleEdited"
    />

    <!-- 删除意图确认弹窗 -->
    <IntentNodeDeleteModal
        v-model:open="deleteOpen"
        :node="deleteNode"
        @success="handleDeleted"
    />
  </div>
</template>

<style scoped>
/* 主卡片不做悬停浮起（与术语字典/用户列表卡片口径一致） */
.intents-card:hover {
  transform: none;
  box-shadow: var(--adm-shadow);
}

/* 主卡片：移除默认内边距，由左右面板各自承担 */
.intents-card {
  padding: 0;
}

/* ===== 左右主从布局 ===== */
.intents-layout {
  display: flex;
  align-items: stretch;
  min-height: 480px;
}

/* ===== 左：意图树导航 ===== */
.intents-nav {
  width: 292px;
  flex: none;
  display: flex;
  flex-direction: column;
  border-right: 1px solid var(--adm-border, #e9edf5);
}

/* 导航头：统计 + 刷新 */
.intents-nav-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
}

.intents-stat {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
}

.intents-stat-num {
  font-size: 18px;
  font-weight: 650;
  color: var(--adm-text, #0f172a);
  font-variant-numeric: tabular-nums;
}

.intents-stat-label {
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
}

/* 刷新按钮：白底描边轻量按钮，图标用主色（与术语字典页刷新按钮同规格） */
.intents-refresh-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 12px;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 9px;
  background: #fff;
  color: var(--adm-text, #0f172a);
  font-family: inherit;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: border-color 0.2s ease, color 0.2s ease, box-shadow 0.2s ease;
}

.intents-refresh-btn svg {
  color: var(--adm-primary, #6366f1);
}

.intents-refresh-btn:hover:not(:disabled) {
  border-color: var(--adm-primary, #6366f1);
  color: var(--adm-primary-deep, #4f46e5);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.intents-refresh-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.intents-refresh-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.intents-refresh-btn.loading svg {
  animation: intents-spin 0.8s linear infinite;
}

/* 导航体 */
.intents-nav-body {
  flex: 1;
  padding: 10px;
}

.intents-tree {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

/* 导航区空态 / 加载态（紧凑版） */
.intents-nav-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 36px 16px;
  text-align: center;
  color: var(--adm-text-3, #94a3b8);
  font-size: 13px;
}

.intents-nav-empty p {
  margin: 0;
  line-height: 1.6;
}

.intents-loading-spinner {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  border: 3px solid var(--adm-primary-soft, #eef2ff);
  border-top-color: var(--adm-primary, #6366f1);
  animation: intents-spin 0.8s linear infinite;
}

@keyframes intents-spin {
  to {
    transform: rotate(360deg);
  }
}

/* ===== 右：节点详情面板 ===== */
.intents-detail {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 20px 24px;
}

/* 标题区 */
.intents-detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.intents-detail-title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  min-width: 0;
}

.intents-detail-name {
  margin: 0;
  font-size: 18px;
  font-weight: 650;
  color: var(--adm-text, #0f172a);
}

.intents-detail-code {
  padding: 3px 9px;
  border-radius: 7px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
}

.intents-detail-badges {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 意图类型 pill：kb 琥珀色（可触发知识库检索），sys 中性灰 */
.intents-pill-kb {
  background: #fffbeb;
  color: #b45309;
}

.intents-pill-sys {
  background: #f1f5f9;
  color: #64748b;
  font-weight: 500;
}

/* 层级 / 状态 pill */
.intents-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.intents-pill-level {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-variant-numeric: tabular-nums;
}

.intents-pill-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex: none;
}

.intents-pill-on {
  background: #ecfdf5;
  color: #059669;
  font-weight: 500;
}

.intents-pill-on .intents-pill-dot {
  background: #10b981;
}

.intents-pill-off {
  background: #f1f5f9;
  color: #64748b;
  font-weight: 500;
}

.intents-pill-off .intents-pill-dot {
  background: #94a3b8;
}

/* 元信息卡片组 */
.intents-meta {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(130px, 1fr));
  gap: 10px;
  margin: 0;
}

.intents-meta-item {
  padding: 10px 12px;
  background: #f8fafd;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 10px;
}

.intents-meta-item dt {
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
}

.intents-meta-item dd {
  margin: 4px 0 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 内容小节 */
.intents-section-title {
  margin: 0 0 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--adm-text-2, #64748b);
}

.intents-desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--adm-text, #0f172a);
  white-space: pre-wrap;
}

.intents-desc-muted {
  color: var(--adm-text-3, #94a3b8);
}

/* 示例问题列表 */
.intents-examples {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.intents-examples li {
  padding: 9px 12px;
  background: #f8fafd;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 9px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--adm-text-2, #64748b);
}

/* 时间 */
.intents-times {
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
  font-variant-numeric: tabular-nums;
}

/* 操作区：吸底 */
.intents-detail-actions {
  margin-top: auto;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 6px;
}

/* 删除按钮：描边红（ghost 基础上覆写） */
.intents-btn-danger {
  color: #dc2626;
  border-color: #fecaca;
}

.intents-btn-danger:hover {
  background: #fef2f2;
  border-color: #fca5a5;
  color: #dc2626;
}

/* 详情空态 / 占位 */
.intents-detail-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 60px 20px;
  text-align: center;
  color: var(--adm-text-3, #94a3b8);
  font-size: 13px;
}

.intents-detail-empty p {
  margin: 0;
}

/* ===== 底部说明栏：浅灰背景带贯通卡片全宽，
   补 15px 底部圆角（卡片 16px - 1px 边框）避免方角盖住卡片圆角 ===== */
.intents-footer {
  padding: 12px 20px;
  border-top: 1px solid var(--adm-border, #e9edf5);
  background: #f9fafb;
  border-radius: 0 0 15px 15px;
}

.intents-footer-tip {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--adm-text-3, #94a3b8);
}

/* ===== 窄屏适配：上下堆叠 ===== */
@media (max-width: 900px) {
  .intents-layout {
    flex-direction: column;
    min-height: 0;
  }

  .intents-nav {
    width: 100%;
    border-right: none;
    border-bottom: 1px solid var(--adm-border, #e9edf5);
  }

  .intents-nav-body {
    max-height: 300px;
    overflow-y: auto;
  }

  .intents-detail {
    padding: 18px 16px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .intents-refresh-btn,
  .intents-loading-spinner {
    transition: none !important;
    animation: none !important;
  }
}
</style>
