<script setup lang="ts">
/**
 * 重命名知识库弹窗
 *
 * 与新增弹窗同风格：遮罩高斯模糊、✕/遮罩/ESC 关闭（提交中禁止关闭）、
 * 失败通过浮动提示说明原因；提交调用 PUT /api/knowledge/{id}
 */
import { onBeforeUnmount, ref, watch } from 'vue'
import { renameKnowledgeBase } from '@/api/knowledge'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'

const props = defineProps<{
  open: boolean
  /** 待重命名的知识库 ID */
  kbId: string
  /** 当前名称，打开时回填 */
  currentName: string
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'success', name: string): void
}>()

const name = ref('')
const submitting = ref(false)

/** 关闭弹窗：提交进行中不允许关闭，避免状态错乱 */
function close(): void {
  if (submitting.value) return
  emit('update:open', false)
}

function onEsc(e: KeyboardEvent): void {
  if (e.key === 'Escape') close()
}

/** 每次打开回填当前名称并注册 ESC 监听，关闭时移除 */
watch(
    () => props.open,
    (open) => {
      if (open) {
        name.value = props.currentName
        document.addEventListener('keydown', onEsc)
      } else {
        document.removeEventListener('keydown', onEsc)
      }
    },
)

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})

async function handleRename(): Promise<void> {
  const next = name.value.trim()
  if (!next) {
    showToast('请输入知识库名称', 'error')
    return
  }
  if (next === props.currentName) {
    emit('update:open', false)
    return
  }
  if (submitting.value) return

  submitting.value = true
  try {
    await renameKnowledgeBase(props.kbId, next)
    emit('update:open', false)
    emit('success', next)
  } catch (err) {
    // 重命名失败（如名称重复）：浮动提示后端透出的错误原因，弹窗保持打开
    const reason = err instanceof ApiError ? err.message : '重命名失败，请稍后重试'
    showToast(`知识库重命名失败：${reason}`, 'error')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="kb-modal">
      <div v-if="open" class="kb-modal-overlay" @click.self="close">
        <div class="kb-modal" role="dialog" aria-modal="true" aria-label="重命名知识库">
          <button class="kb-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="kb-modal-title">重命名知识库</h2>
          <p class="kb-modal-sub">修改后列表与对话检索将使用新名称</p>

          <form class="kb-modal-form" @submit.prevent="handleRename">
            <div class="kb-field">
              <label for="kb-rename-name">知识库名称 <i aria-hidden="true">*</i></label>
              <input
                  id="kb-rename-name"
                  v-model="name"
                  type="text"
                  class="adm-input"
                  placeholder="请输入新名称"
                  maxlength="50"
                  :disabled="submitting"
              />
            </div>

            <div class="kb-modal-actions">
              <button class="adm-btn adm-btn-ghost" type="button" :disabled="submitting" @click="close">取消</button>
              <button class="adm-btn adm-btn-primary" type="submit" :disabled="submitting">
                {{ submitting ? '保存中…' : '保存' }}
              </button>
            </div>
          </form>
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
  --adm-primary: #6366f1;
  --adm-primary-deep: #4f46e5;
  --adm-primary-soft: #eef2ff;
  --adm-text: #0f172a;
  --adm-text-2: #64748b;
  --adm-text-3: #94a3b8;
  --adm-border: #e9edf5;
  --adm-card: #ffffff;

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

.kb-modal-sub {
  margin: 6px 0 20px;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
}

.kb-field label {
  display: block;
  margin-bottom: 6px;
  font-size: 13px;
  color: var(--adm-text-2, #64748b);
}

.kb-field label i {
  font-style: normal;
  color: #e5484d;
}

/* 输入框与 CommonSelect 触发器一致的边框样式 */
.kb-field .adm-input {
  width: 100%;
  box-sizing: border-box;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 11px;
}

.kb-field .adm-input:hover:not(:disabled) {
  border-color: #c7d2fe;
}

.kb-field .adm-input:focus {
  border-color: var(--adm-primary, #6366f1);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.kb-field .adm-input:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.kb-modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 22px;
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
