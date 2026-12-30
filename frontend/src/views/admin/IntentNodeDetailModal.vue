<script setup lang="ts">
/**
 * 意图节点详情弹窗（只读查看）
 *
 * 与新增弹窗同风格；展示意图的全部字段：名称/标识/层级/父节点/排序/状态/
 * 描述/示例问题/创建与更新时间。示例问题为 JSON 数组字符串，安全解析后逐条展示，
 * 解析失败时按原文兜底展示。
 */
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { intentKindText, type IntentTreeVO } from '@/api/intentNode'

const props = defineProps<{
  open: boolean
  node: IntentTreeVO | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

function close(): void {
  emit('update:open', false)
}

function onEsc(e: KeyboardEvent): void {
  if (e.key === 'Escape') close()
}

watch(
    () => props.open,
    (open) => {
      if (open) {
        document.addEventListener('keydown', onEsc)
      } else {
        document.removeEventListener('keydown', onEsc)
      }
    },
)

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})

/** 示例问题：JSON 数组字符串安全解析；失败时按原文单条兜底 */
const exampleList = computed<string[]>(() => {
  const raw = props.node?.examples?.trim()
  if (!raw) return []
  try {
    const parsed = JSON.parse(raw)
    if (Array.isArray(parsed)) return parsed.map(String).filter(Boolean)
  } catch {
    // 非法 JSON 按原文兜底
  }
  return [raw]
})
</script>

<template>
  <Teleport to="body">
    <Transition name="kb-modal">
      <div v-if="open && node" class="kb-modal-overlay" @click.self="close">
        <div class="kb-modal" role="dialog" aria-modal="true" aria-label="意图详情">
          <button class="kb-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="kb-modal-title">意图详情</h2>
          <p class="kb-modal-sub">
            <span class="detail-name">{{ node.name }}</span>
            <span class="detail-code">{{ node.intentCode }}</span>
          </p>

          <dl class="detail-grid">
            <div class="detail-item">
              <dt>意图类型</dt>
              <dd>
                <span class="detail-type" :class="node.kind === 1 ? 'detail-type-kb' : 'detail-type-sys'">
                  {{ intentKindText(node.kind) }}
                </span>
              </dd>
            </div>
            <div class="detail-item">
              <dt>层级</dt>
              <dd><span class="detail-level">L{{ node.level }}</span></dd>
            </div>
            <div class="detail-item">
              <dt>父节点</dt>
              <dd>
                <span v-if="node.parentCode" class="detail-code detail-code-sm">{{ node.parentCode }}</span>
                <span v-else class="detail-none">—（根节点）</span>
              </dd>
            </div>
            <div class="detail-item">
              <dt>同级排序</dt>
              <dd>{{ node.sortOrder }}</dd>
            </div>
            <div class="detail-item">
              <dt>状态</dt>
              <dd>
                <span class="detail-status" :class="node.enabled === 1 ? 'detail-status-on' : 'detail-status-off'">
                  <i aria-hidden="true"></i>
                  {{ node.enabled === 1 ? '启用' : '停用' }}
                </span>
              </dd>
            </div>
          </dl>

          <div class="detail-block">
            <p class="detail-label">语义描述</p>
            <p class="detail-value" :class="{ 'detail-none': !node.description }">
              {{ node.description || '未填写' }}
            </p>
          </div>

          <div class="detail-block">
            <p class="detail-label">示例问题（{{ exampleList.length }}）</p>
            <ul v-if="exampleList.length" class="detail-examples">
              <li v-for="(q, i) in exampleList" :key="i" class="detail-example">{{ q }}</li>
            </ul>
            <p v-else class="detail-value detail-none">未配置示例问题</p>
          </div>

          <div class="detail-block">
            <p class="detail-label">创建与更新</p>
            <p class="detail-value detail-time">
              <span>创建于 {{ node.createTime }}</span>
              <span>更新于 {{ node.updateTime }}</span>
            </p>
          </div>

          <div class="kb-modal-actions">
            <button class="adm-btn adm-btn-ghost" type="button" @click="close">关闭</button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
/* 遮罩：压暗 + 高斯模糊下方页面，弹窗关闭后随元素卸载同步消失 */
.kb-modal-overlay {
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

.kb-modal {
  /* 弹窗被 Teleport 到 body，不在 .adm-shell 作用域内，
     在此补全 admin 主题设计变量，保证内部 adm-* 类正确取色 */
  --adm-primary: #6366f1;
  --adm-primary-deep: #4f46e5;
  --adm-primary-soft: #eef2ff;
  --adm-text: #0f172a;
  --adm-text-2: #64748b;
  --adm-text-3: #94a3b8;
  --adm-bg: #f5f7fb;
  --adm-card: #ffffff;
  --adm-border: #e9edf5;
  --adm-shadow: 0 1px 2px rgba(15, 23, 42, 0.04), 0 4px 14px rgba(15, 23, 42, 0.04);
  --adm-shadow-hover: 0 4px 10px rgba(15, 23, 42, 0.07), 0 16px 34px rgba(79, 70, 229, 0.1);

  position: relative;
  width: 460px;
  max-height: calc(100vh - 32px);
  overflow-y: auto;
  padding: 28px 28px 24px;
  background: #fff;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 14px;
  box-shadow: 0 16px 48px rgba(15, 23, 42, 0.22);
}

.kb-modal-close {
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

.kb-modal-close:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.kb-modal-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
}

.kb-modal-sub {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 6px 0 18px;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
  min-width: 0;
}

.detail-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
}

.detail-code {
  padding: 2px 8px;
  border-radius: 6px;
  background: #f1f5f9;
  color: var(--adm-text-3, #94a3b8);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.detail-code-sm {
  font-size: 12px;
}

/* 基础字段：两列栅格 */
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px 20px;
  margin: 0 0 18px;
  padding: 14px 16px;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 12px;
  background: #fafbfe;
}

.detail-item dt {
  margin: 0 0 4px;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
}

.detail-item dd {
  margin: 0;
  font-size: 13px;
  color: var(--adm-text, #0f172a);
  font-variant-numeric: tabular-nums;
}

/* 意图类型徽章：kb 琥珀色，sys 中性灰 */
.detail-type {
  display: inline-flex;
  align-items: center;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
}

.detail-type-kb {
  background: #fffbeb;
  color: #b45309;
}

.detail-type-sys {
  background: #f1f5f9;
  color: #64748b;
}

.detail-level {
  display: inline-flex;
  align-items: center;
  padding: 1px 8px;
  border-radius: 999px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-size: 11px;
  font-weight: 600;
}

.detail-status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
}

.detail-status i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex: none;
}

.detail-status-on {
  background: #ecfdf5;
  color: #059669;
}

.detail-status-on i {
  background: #10b981;
}

.detail-status-off {
  background: #f1f5f9;
  color: #64748b;
}

.detail-status-off i {
  background: #94a3b8;
}

/* 长文本字段区块 */
.detail-block {
  margin-bottom: 16px;
}

.detail-label {
  margin: 0 0 6px;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
}

.detail-value {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--adm-text, #0f172a);
  white-space: pre-wrap;
  word-break: break-word;
}

.detail-none {
  color: var(--adm-text-3, #94a3b8);
}

.detail-time {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  font-variant-numeric: tabular-nums;
}

/* 示例问题列表 */
.detail-examples {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.detail-example {
  padding: 7px 12px;
  border-radius: 8px;
  background: var(--adm-bg, #f5f7fb);
  font-size: 13px;
  line-height: 1.6;
  color: var(--adm-text-2, #64748b);
  word-break: break-word;
}

.kb-modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 22px;
}

/* 弹窗出入场：遮罩淡入淡出，卡片轻微上浮缩放 */
.kb-modal-enter-active,
.kb-modal-leave-active {
  transition: opacity 0.25s ease;
}

.kb-modal-enter-active .kb-modal,
.kb-modal-leave-active .kb-modal {
  transition: transform 0.25s ease;
}

.kb-modal-enter-from,
.kb-modal-leave-to {
  opacity: 0;
}

.kb-modal-enter-from .kb-modal {
  transform: scale(0.96) translateY(10px);
}

.kb-modal-leave-to .kb-modal {
  transform: scale(0.98);
}

/* 小屏适配：弹窗占满视口宽度减去边距 */
@media (max-width: 480px) {
  .kb-modal {
    width: 100%;
    padding: 24px 20px;
  }

  .detail-grid {
    grid-template-columns: 1fr;
  }
}
</style>
