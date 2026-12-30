<script setup lang="ts">
/**
 * 管理后台 · AI 管理页
 *
 * 智能体提示词以卡片网格展示（非列表）：每张卡片为类型图标 + 名称 + 类型徽章 +
 * 提示词正文预览 + 更新时间，整卡可点查看详情弹窗。
 * 顶部提供类型筛选（全部 / 系统内置 / 知识库，客户端过滤，数据量小无需服务端）。
 * 数据来源：GET /api/agent/prompt/list，详情按 id 调 GET /api/agent/prompt/{id}。
 * 配色沿用项目主色 #6366f1（系统内置）与琥珀色 #b45309（知识库）双色体系。
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import AdminPageHead from './AdminPageHead.vue'
import { listAgentPrompts, type AgentPromptVO } from '@/api/agentPrompt'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'

/** 全量智能体列表（来自后端接口） */
const promptList = ref<AgentPromptVO[]>([])

/** 加载态与错误态：卡片网格显示加载占位/错误重试 */
const loading = ref(false)
const loadError = ref('')

/** 类型筛选：null = 全部；kind 取值 0 系统内置 / 1 知识库 */
const kindFilter = ref<number | null>(null)

const kindTabs: { value: number | null; label: string }[] = [
  { value: null, label: '全部' },
  { value: 0, label: '系统内置' },
  { value: 1, label: '知识库' },
]

/** 拉取智能体列表：失败时保留旧数据并 toast 提示 */
async function loadPrompts(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    promptList.value = (await listAgentPrompts()) ?? []
  } catch (err) {
    loadError.value = err instanceof ApiError ? err.message : '智能体列表加载失败'
    showToast(loadError.value, 'error')
  } finally {
    loading.value = false
  }
}

onMounted(loadPrompts)

/** 按类型过滤后的卡片数据源 */
const filteredList = computed(() =>
    kindFilter.value === null ? promptList.value : promptList.value.filter((p) => p.kind === kindFilter.value),
)

/** 类型徽章文案与样式 */
function kindText(kind: number): string {
  return kind === 1 ? '知识库智能体' : '系统内置智能体'
}

function kindCls(kind: number): string {
  return kind === 1 ? 'agent-badge-kb' : 'agent-badge-sys'
}

/** 刷新按钮：请求期间图标持续旋转；响应过快时补足最小旋转时长，保证动画完整可见后平滑停止 */
const MIN_SPIN_MS = 600
const spinning = ref(false)
let spinTimer: ReturnType<typeof setTimeout> | undefined
const refreshing = computed(() => loading.value || spinning.value)

async function handleRefresh(): Promise<void> {
  spinning.value = true
  const startedAt = Date.now()
  await loadPrompts()
  const remain = MIN_SPIN_MS - (Date.now() - startedAt)
  if (spinTimer) clearTimeout(spinTimer)
  spinTimer = setTimeout(() => {
    spinning.value = false
  }, Math.max(remain, 0))
}

/* ===== 详情弹窗 ===== */

const detailOpen = ref(false)

/** 点击卡片打开详情：卡片数据已含全部字段，直接回填 */
const detailNode = ref<AgentPromptVO | null>(null)

function openDetail(node: AgentPromptVO): void {
  detailNode.value = node
  detailOpen.value = true
}

function closeDetail(): void {
  detailOpen.value = false
}

function onEsc(e: KeyboardEvent): void {
  if (e.key === 'Escape') closeDetail()
}

watch(detailOpen, (open) => {
  if (open) {
    document.addEventListener('keydown', onEsc)
  } else {
    document.removeEventListener('keydown', onEsc)
  }
})

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})
</script>

<template>
  <div class="adm-page">
    <!-- 顶部标题区 -->
    <AdminPageHead title="AI 管理" desc="管理各类智能体的提示词配置，点击卡片查看完整提示词" />

    <div class="adm-grid">
      <article class="adm-card adm-span-12 agent-card-wrap">
        <!-- 卡片顶部工具栏：类型筛选 + 刷新 -->
        <div class="agent-toolbar">
          <div class="agent-tabs" role="tablist" aria-label="按类型筛选">
            <button
                v-for="tab in kindTabs"
                :key="String(tab.value)"
                class="agent-tab"
                :class="{ active: kindFilter === tab.value }"
                type="button"
                role="tab"
                :aria-selected="kindFilter === tab.value"
                @click="kindFilter = tab.value"
            >
              {{ tab.label }}
            </button>
          </div>
          <button
              class="agent-refresh-btn"
              :class="{ loading: refreshing }"
              type="button"
              :disabled="refreshing"
              aria-label="刷新智能体列表"
              @click="handleRefresh"
          >
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M21 12a9 9 0 1 1-2.64-6.36" />
              <polyline points="21 3 21 9 15 9" />
            </svg>
            刷新
          </button>
        </div>

        <!-- 智能体卡片网格 -->
        <div v-if="!loading && !loadError && filteredList.length" class="agent-cards">
          <article
              v-for="node in filteredList"
              :key="node.id"
              class="agent-card"
              role="button"
              tabindex="0"
              :title="`查看「${node.name}」详情`"
              @click="openDetail(node)"
              @keydown.enter="openDetail(node)"
              @keydown.space.prevent="openDetail(node)"
          >
            <!-- 头部：类型图标 + 名称 + 类型徽章 -->
            <header class="agent-card-head">
              <span class="agent-icon" :class="kindCls(node.kind)" aria-hidden="true">
                <svg v-if="node.kind === 1" viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20" />
                  <path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z" />
                  <line x1="9" y1="7" x2="15" y2="7" />
                  <line x1="9" y1="11" x2="15" y2="11" />
                </svg>
                <svg v-else viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="4" y="8" width="16" height="12" rx="2.5" />
                  <path d="M12 8V4" />
                  <circle cx="12" cy="3" r="1" />
                  <circle cx="9" cy="13" r="1" />
                  <circle cx="15" cy="13" r="1" />
                  <path d="M9.5 17h5" />
                </svg>
              </span>
              <h3 class="agent-name" :title="node.name">{{ node.name }}</h3>
              <span class="agent-badge" :class="kindCls(node.kind)">{{ kindText(node.kind) }}</span>
            </header>

            <!-- 提示词正文预览：最多 4 行截断 -->
            <p class="agent-content-preview">{{ node.content || '暂无提示词内容' }}</p>

            <!-- 底部：更新时间 + 查看详情 -->
            <footer class="agent-card-foot">
              <span class="agent-time">更新于 {{ node.updateTime }}</span>
              <span class="agent-detail-link">查看详情
                <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="m9 6 6 6-6 6" />
                </svg>
              </span>
            </footer>
          </article>
        </div>

        <!-- 加载中 -->
        <div v-else-if="loading" class="agent-empty" role="status" aria-label="加载中">
          <span class="agent-loading-spinner" aria-hidden="true"></span>
          <p class="agent-empty-title">正在加载智能体列表…</p>
        </div>

        <!-- 加载失败：错误空态引导重试 -->
        <div v-else-if="loadError" class="agent-empty" role="alert">
          <p class="agent-empty-title">智能体列表加载失败：{{ loadError }}</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="loadPrompts">重新加载</button>
        </div>

        <!-- 筛选无结果空态 -->
        <div v-else-if="promptList.length" class="agent-empty">
          <p class="agent-empty-title">该类型下暂无智能体</p>
          <button class="adm-btn adm-btn-ghost" type="button" @click="kindFilter = null">查看全部</button>
        </div>

        <!-- 无智能体空态 -->
        <div v-else class="agent-empty">
          <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <rect x="4" y="8" width="16" height="12" rx="2.5" />
            <path d="M12 8V4" />
            <circle cx="12" cy="3" r="1" />
            <circle cx="9" cy="13" r="1" />
            <circle cx="15" cy="13" r="1" />
            <path d="M9.5 17h5" />
          </svg>
          <p class="agent-empty-title">还没有智能体提示词</p>
          <p class="agent-empty-desc">请在 t_agent_prompt 表中配置后刷新查看</p>
        </div>
      </article>
    </div>

    <!-- 智能体详情弹窗 -->
    <Teleport to="body">
      <Transition name="agent-modal">
        <div v-if="detailOpen && detailNode" class="agent-modal-overlay" @click.self="closeDetail">
          <div class="agent-modal" role="dialog" aria-modal="true" aria-label="智能体详情">
            <button class="agent-modal-close" type="button" title="关闭" aria-label="关闭" @click="closeDetail">
              <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
                <line x1="6" y1="6" x2="18" y2="18" />
                <line x1="18" y1="6" x2="6" y2="18" />
              </svg>
            </button>

            <h2 class="agent-modal-title">智能体详情</h2>
            <p class="agent-modal-sub">
              <span class="agent-detail-name">{{ detailNode.name }}</span>
              <span class="agent-badge" :class="kindCls(detailNode.kind)">{{ kindText(detailNode.kind) }}</span>
            </p>

            <div class="agent-modal-block">
              <p class="agent-modal-label">提示词正文</p>
              <p class="agent-modal-content">{{ detailNode.content || '暂无提示词内容' }}</p>
            </div>

            <p class="agent-modal-times">
              创建于 {{ detailNode.createTime }} · 更新于 {{ detailNode.updateTime }}
            </p>

            <div class="agent-modal-actions">
              <button class="adm-btn adm-btn-ghost" type="button" @click="closeDetail">关闭</button>
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>

<style scoped>
/* 卡片容器：默认内边距留给工具栏与网格自行承担 */
.agent-card-wrap {
  padding: 0;
}
.agent-card-wrap:hover {
  transform: none;
  box-shadow: var(--adm-shadow);
}

/* ===== 工具栏：筛选 + 刷新 ===== */
.agent-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--adm-border, #e9edf5);
}

.agent-tabs {
  display: inline-flex;
  gap: 4px;
  padding: 3px;
  background: var(--adm-bg, #f5f7fb);
  border-radius: 10px;
}

.agent-tab {
  height: 30px;
  padding: 0 14px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--adm-text-2, #64748b);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.agent-tab:hover {
  color: var(--adm-text, #0f172a);
}

.agent-tab.active {
  background: #fff;
  color: var(--adm-primary, #6366f1);
  font-weight: 600;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.08);
}

.agent-refresh-btn {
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

.agent-refresh-btn svg {
  color: var(--adm-primary, #6366f1);
}

.agent-refresh-btn:hover:not(:disabled) {
  border-color: var(--adm-primary, #6366f1);
  color: var(--adm-primary-deep, #4f46e5);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.agent-refresh-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.agent-refresh-btn.loading svg {
  animation: agent-spin 0.8s linear infinite;
}

/* ===== 卡片网格 ===== */
.agent-cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 14px;
  padding: 20px;
}

.agent-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  background: #fff;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 14px;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.agent-card:hover {
  transform: translateY(-2px);
  border-color: #c7d2fe;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.07), 0 12px 28px rgba(79, 70, 229, 0.08);
}

.agent-card:focus-visible {
  outline: 2px solid var(--adm-primary, #6366f1);
  outline-offset: 2px;
}

/* 头部：图标 + 名称 + 徽章 */
.agent-card-head {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.agent-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  flex: none;
  border-radius: 10px;
}

.agent-icon.agent-badge-sys {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
}

.agent-icon.agent-badge-kb {
  background: #fffbeb;
  color: #b45309;
}

.agent-name {
  margin: 0;
  min-width: 0;
  flex: 1;
  font-size: 14px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.agent-badge {
  flex: none;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 500;
  white-space: nowrap;
}

.agent-badge-sys {
  background: #f1f5f9;
  color: #64748b;
}

.agent-badge-kb {
  background: #fffbeb;
  color: #b45309;
}

/* 正文预览：4 行截断 */
.agent-content-preview {
  margin: 0;
  flex: 1;
  min-height: 52px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--adm-text-2, #64748b);
  white-space: pre-wrap;
  word-break: break-word;
  display: -webkit-box;
  -webkit-line-clamp: 4;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* 底部：时间 + 详情入口 */
.agent-card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 10px;
  border-top: 1px solid var(--adm-border, #e9edf5);
}

.agent-time {
  font-size: 11px;
  color: var(--adm-text-3, #94a3b8);
  font-variant-numeric: tabular-nums;
}

.agent-detail-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  font-weight: 500;
  color: var(--adm-primary, #6366f1);
}

/* ===== 空态 / 加载态 ===== */
.agent-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 56px 24px;
  text-align: center;
  color: var(--adm-text-3, #94a3b8);
}

.agent-empty-title {
  margin: 10px 0 0;
  font-size: 14px;
  color: var(--adm-text-2, #64748b);
}

.agent-empty-desc {
  margin: 0;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
}

.agent-loading-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 3px solid var(--adm-primary-soft, #eef2ff);
  border-top-color: var(--adm-primary, #6366f1);
  animation: agent-spin 0.8s linear infinite;
}

@keyframes agent-spin {
  to {
    transform: rotate(360deg);
  }
}

/* ===== 详情弹窗（与意图详情弹窗同风格） ===== */
.agent-modal-overlay {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  background: rgba(15, 23, 42, 0.4);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
}

.agent-modal {
  /* 弹窗被 Teleport 到 body，不在 .adm-shell 作用域内，补全主题变量保证 adm-* 取色 */
  --adm-primary: #6366f1;
  --adm-primary-deep: #4f46e5;
  --adm-primary-soft: #eef2ff;
  --adm-text: #0f172a;
  --adm-text-2: #64748b;
  --adm-text-3: #94a3b8;
  --adm-bg: #f5f7fb;
  --adm-card: #ffffff;
  --adm-border: #e9edf5;

  position: relative;
  width: 560px;
  max-height: calc(100vh - 32px);
  overflow-y: auto;
  padding: 28px 28px 24px;
  background: #fff;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 14px;
  box-shadow: 0 16px 48px rgba(15, 23, 42, 0.22);
}

.agent-modal-close {
  position: absolute;
  top: 14px;
  right: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.agent-modal-close:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.agent-modal-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
}

.agent-modal-sub {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 6px 0 18px;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
  min-width: 0;
}

.agent-detail-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
}

.agent-modal-block {
  margin-bottom: 16px;
}

.agent-modal-label {
  margin: 0 0 6px;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
}

.agent-modal-content {
  margin: 0;
  padding: 12px 14px;
  background: #fafbfe;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 10px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--adm-text, #0f172a);
  white-space: pre-wrap;
  word-break: break-word;
}

.agent-modal-times {
  margin: 0;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
  font-variant-numeric: tabular-nums;
}

.agent-modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 22px;
}

/* 弹窗出入场：遮罩淡入淡出，卡片轻微上浮缩放 */
.agent-modal-enter-active,
.agent-modal-leave-active {
  transition: opacity 0.25s ease;
}

.agent-modal-enter-active .agent-modal,
.agent-modal-leave-active .agent-modal {
  transition: transform 0.25s ease;
}

.agent-modal-enter-from,
.agent-modal-leave-to {
  opacity: 0;
}

.agent-modal-enter-from .agent-modal {
  transform: scale(0.96) translateY(10px);
}

.agent-modal-leave-to .agent-modal {
  transform: scale(0.98);
}

/* ===== 窄屏适配 ===== */
@media (max-width: 640px) {
  .agent-cards {
    grid-template-columns: 1fr;
    padding: 16px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .agent-card,
  .agent-refresh-btn,
  .agent-loading-spinner {
    transition: none !important;
    animation: none !important;
  }
}
</style>
