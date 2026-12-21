<script setup lang="ts">
/**
 * 删除文档确认弹窗
 *
 * 危险操作确认：红色强调按钮 + 高斯模糊遮罩；确认后
 * emit('success') 交由父级调用 DELETE /api/knowledge/doc/{id}，
 * 父级经 loading 属性回传请求状态以禁用按钮与文案。
 */
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { showToast } from '@/utils/toast'

const props = defineProps<{
  open: boolean
  /** 文档标题用于确认文案 */
  docName: string
  /** 父级删除请求进行中 */
  loading?: boolean
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'success'): void
}>()

const submitting = ref(false)

/** 父级请求进行中或本弹窗提交中 */
const busy = computed(() => submitting.value || !!props.loading)

function close(): void {
  if (busy.value) return
  emit('update:open', false)
}

function onEsc(e: KeyboardEvent): void {
  if (e.key === 'Escape') close()
}

watch(
    () => props.open,
    (open) => {
      if (open) document.addEventListener('keydown', onEsc)
      else {
        document.removeEventListener('keydown', onEsc)
        // 弹窗关闭时解除提交锁，避免异常场景下残留 busy 状态
        submitting.value = false
      }
    },
)

// 父级请求结束（无论成功或失败）后解除提交锁：
// 删除接口抛异常时父级只弹 toast 不关弹窗，必须在此复位，
// 否则 submitting 永久为 true，弹窗内所有按钮不可点、无法关闭
watch(
    () => props.loading,
    (loading, prev) => {
      if (prev && !loading) submitting.value = false
    },
)

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})

function handleDelete(): void {
  if (busy.value) return
  submitting.value = true
  emit('success')
}
</script>

<template>
  <Teleport to="body">
    <Transition name="kb-modal">
      <div v-if="open" class="kb-modal-overlay" @click.self="close">
        <div class="kb-modal" role="dialog" aria-modal="true" aria-label="删除文档">
          <button class="kb-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="kb-modal-title">删除文档</h2>
          <p class="kb-modal-desc">
            确认删除文档 <b>「{{ docName }}」</b> 吗？删除后该文档及其分块与向量数据将无法恢复。
          </p>

          <div class="kb-modal-actions">
            <button class="adm-btn adm-btn-ghost" type="button" :disabled="busy" @click="close">取消</button>
            <button class="kb-danger-btn" type="button" :disabled="busy" @click="handleDelete">
              {{ busy ? '删除中…' : '确认删除' }}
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
