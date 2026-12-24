<script setup lang="ts">
/**
 * 删除术语确认弹窗
 *
 * 危险操作确认：红色强调按钮 + 高斯模糊遮罩；确认后调用
 * DELETE /api/term/dict/{id}，失败通过浮动提示说明原因
 */
import { onBeforeUnmount, ref, watch } from 'vue'
import { deleteTermDict } from '@/api/termDict'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'

const props = defineProps<{
  open: boolean
  /** 待删除的术语 ID */
  termId: string
  /** 来源词用于确认文案 */
  source: string
  /** 标准术语用于确认文案 */
  standardTerm: string
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'success'): void
}>()

const submitting = ref(false)

/** 关闭弹窗：提交进行中不允许关闭，避免状态错乱 */
function close(): void {
  if (submitting.value) return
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

async function handleDelete(): Promise<void> {
  if (submitting.value) return
  submitting.value = true
  try {
    await deleteTermDict(props.termId)
    emit('update:open', false)
    emit('success')
  } catch (err) {
    const reason = err instanceof ApiError ? err.message : '删除失败，请稍后重试'
    showToast(`术语删除失败：${reason}`, 'error')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="kb-modal">
      <div v-if="open" class="kb-modal-overlay" @click.self="close">
        <div class="kb-modal" role="dialog" aria-modal="true" aria-label="删除术语">
          <button class="kb-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="kb-modal-title">删除术语</h2>
          <p class="kb-modal-desc">
            确认删除 <b>「{{ source }}」→「{{ standardTerm }}」</b> 吗？删除后该来源词将不再参与查询改写。
          </p>

          <div class="kb-modal-actions">
            <button class="adm-btn adm-btn-ghost" type="button" :disabled="submitting" @click="close">取消</button>
            <button class="kb-danger-btn" type="button" :disabled="submitting" @click="handleDelete">
              {{ submitting ? '删除中…' : '确认删除' }}
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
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

/* 弹窗被 Teleport 到 body，不在 .adm-shell 作用域内，补全主题设计变量 */
.kb-modal {
  --adm-text: #0f172a;
  --adm-text-2: #64748b;
  --adm-text-3: #94a3b8;
  --adm-border: #e9edf5;

  position: relative;
  width: 400px;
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

.kb-modal-desc {
  margin: 10px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--adm-text-2, #64748b);
  word-break: break-all;
}

.kb-modal-desc b {
  color: var(--adm-text, #0f172a);
}

.kb-modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 24px;
}

/* 危险操作按钮：红色实底，区别于普通主按钮 */
.kb-danger-btn {
  height: 36px;
  padding: 0 16px;
  border: none;
  border-radius: 11px;
  background: linear-gradient(135deg, #f87171, #ef4444);
  color: #fff;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  box-shadow: 0 6px 16px rgba(239, 68, 68, 0.32), inset 0 1px 0 rgba(255, 255, 255, 0.25);
  transition: background 0.2s ease, transform 0.2s ease, box-shadow 0.2s ease;
}

.kb-danger-btn:hover:not(:disabled) {
  background: linear-gradient(135deg, #f05252, #dc2626);
  transform: translateY(-1px);
}

.kb-danger-btn:active:not(:disabled) {
  transform: translateY(0) scale(0.97);
}

.kb-danger-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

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

@media (max-width: 480px) {
  .kb-modal {
    width: 100%;
    padding: 24px 20px;
  }
}
</style>
