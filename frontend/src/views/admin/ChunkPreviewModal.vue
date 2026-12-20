<script setup lang="ts">
/**
 * 分块内容预览弹窗
 *
 * 只读预览：展示分块的完整内容与元信息（序号 / Token 数 / 创建时间），
 * Esc、遮罩点击或关闭按钮均可关闭；样式与 DocDeleteModal 同一套弹窗规范。
 */
import { onBeforeUnmount, watch } from 'vue'
import type { ChunkVO } from '@/api/chunk'

const props = defineProps<{
  open: boolean
  /** 预览目标分块（null 时仅用于占位，不渲染内容） */
  chunk: ChunkVO | null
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
      if (open) document.addEventListener('keydown', onEsc)
      else document.removeEventListener('keydown', onEsc)
    },
)

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})
</script>

<template>
  <Teleport to="body">
    <Transition name="chunk-modal">
      <div v-if="open && chunk" class="chunk-modal-overlay" @click.self="close">
        <div class="chunk-modal" role="dialog" aria-modal="true" aria-label="分块预览">
          <button class="chunk-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="chunk-modal-title">
            分块预览
            <span class="chunk-modal-badge">#{{ chunk.chunkIndex }}</span>
          </h2>

          <div class="chunk-modal-meta">
            <span class="chunk-modal-meta-item">Token 数：{{ chunk.tokenCount != null ? chunk.tokenCount : '-' }}</span>
            <span class="chunk-modal-meta-item">创建时间：{{ chunk.createTime }}</span>
          </div>

          <div class="chunk-modal-content">{{ chunk.content }}</div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.chunk-modal-overlay {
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

/* 弹窗被 Teleport 到 body，不在 .adm-shell 作用域内，补全主题设计变量 */
.chunk-modal {
  --adm-text: #0f172a;
  --adm-text-2: #64748b;
  --adm-text-3: #94a3b8;
  --adm-border: #e9edf5;

  position: relative;
  display: flex;
  flex-direction: column;
  width: 680px;
  max-width: 100%;
  max-height: calc(100vh - 64px);
  padding: 26px 26px 22px;
  background: #fff;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 14px;
  box-shadow: 0 16px 48px rgba(15, 23, 42, 0.22);
}

.chunk-modal-close {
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

.chunk-modal-close:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.chunk-modal-title {
  margin: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 17px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
}

/* 分块序号徽章：与列表行内序号徽章同规格 */
.chunk-modal-badge {
  padding: 2px 9px;
  border-radius: 7px;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-size: 12px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
}

.chunk-modal-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 16px;
  margin-top: 10px;
}

.chunk-modal-meta-item {
  font-size: 12px;
  color: var(--adm-text-2, #64748b);
  font-variant-numeric: tabular-nums;
}

/* 内容区：滚动容器 + 原文换行展示 */
.chunk-modal-content {
  flex: 1;
  min-height: 0;
  margin-top: 14px;
  padding: 14px 16px;
  background: var(--adm-bg, #f8f9fc);
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 11px;
  overflow-y: auto;
  font-size: 13px;
  line-height: 1.75;
  color: var(--adm-text, #0f172a);
  white-space: pre-wrap;
  word-break: break-word;
}

.chunk-modal-enter-active,
.chunk-modal-leave-active {
  transition: opacity 0.25s ease;
}

.chunk-modal-enter-active .chunk-modal,
.chunk-modal-leave-active .chunk-modal {
  transition: transform 0.25s ease;
}

.chunk-modal-enter-from,
.chunk-modal-leave-to {
  opacity: 0;
}

.chunk-modal-enter-from .chunk-modal {
  transform: scale(0.96) translateY(10px);
}

.chunk-modal-leave-to .chunk-modal {
  transform: scale(0.98);
}

@media (max-width: 720px) {
  .chunk-modal {
    width: 100%;
    padding: 24px 18px 20px;
  }
}
</style>
