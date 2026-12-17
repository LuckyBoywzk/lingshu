<script setup lang="ts">
/**
 * 新增文档弹窗（纯前端占位交互）
 *
 * 表单字段：标题（必填）/ 内容（必填）/ 标签（选填，逗号分隔）；
 * 校验通过后 emit('success', payload) 交由父级写入本地列表，
 * 后端接口接入后在此替换为 POST /api/document 调用即可。
 */
import { onBeforeUnmount, reactive, ref, watch } from 'vue'
import { showToast } from '@/utils/toast'

export interface DocCreatePayload {
  name: string
  content: string
  tags: string[]
}

const props = defineProps<{ open: boolean }>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'success', payload: DocCreatePayload): void
}>()

const form = reactive({
  name: '',
  content: '',
  tags: '',
})

const submitting = ref(false)

/** 关闭弹窗：提交进行中不允许关闭，避免状态错乱 */
function close(): void {
  if (submitting.value) return
  emit('update:open', false)
}

function onEsc(e: KeyboardEvent): void {
  if (e.key === 'Escape') close()
}

/** 每次打开重置表单并注册 ESC 监听，关闭时移除 */
watch(
    () => props.open,
    (open) => {
      if (open) {
        form.name = ''
        form.content = ''
        form.tags = ''
        document.addEventListener('keydown', onEsc)
      } else {
        document.removeEventListener('keydown', onEsc)
      }
    },
)

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})

/** 标签解析：中英文逗号 / 顿号 / 空格分隔，去重去空 */
function parseTags(raw: string): string[] {
  return Array.from(new Set(
      raw
          .split(/[,，、\s]+/)
          .map((t) => t.trim())
          .filter(Boolean),
  ))
}

function handleCreate(): void {
  const name = form.name.trim()
  const content = form.content.trim()

  if (!name) {
    showToast('请输入文档标题', 'error')
    return
  }
  if (!content) {
    showToast('请输入文档内容', 'error')
    return
  }
  if (submitting.value) return

  submitting.value = true
  emit('success', { name, content, tags: parseTags(form.tags) })
  submitting.value = false
}
</script>

<template>
  <Teleport to="body">
    <Transition name="kb-modal">
      <div v-if="open" class="kb-modal-overlay" @click.self="close">
        <div class="kb-modal" role="dialog" aria-modal="true" aria-label="新增文档">
          <button class="kb-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="kb-modal-title">新增文档</h2>
          <p class="kb-modal-sub">手动录入文档内容，创建后进入当前知识库的检索范围</p>

          <form class="kb-modal-form" @submit.prevent="handleCreate">
            <div class="kb-field">
              <label for="doc-create-name">文档标题 <i aria-hidden="true">*</i></label>
              <input
                  id="doc-create-name"
                  v-model="form.name"
                  type="text"
                  class="adm-input"
                  placeholder="如：产品快速入门指南"
                  maxlength="100"
                  :disabled="submitting"
              />
            </div>

            <div class="kb-field">
              <label for="doc-create-content">文档内容 <i aria-hidden="true">*</i></label>
              <textarea
                  id="doc-create-content"
                  v-model="form.content"
                  class="adm-input doc-content-input"
                  placeholder="输入文档正文内容…"
                  rows="8"
                  :disabled="submitting"
              ></textarea>
            </div>

            <div class="kb-field">
              <label for="doc-create-tags">标签</label>
              <input
                  id="doc-create-tags"
                  v-model="form.tags"
                  type="text"
                  class="adm-input"
                  placeholder="如：产品, 指南, 入门"
                  maxlength="200"
                  :disabled="submitting"
              />
              <p class="kb-field-hint">多个标签用逗号分隔，可为空</p>
            </div>

            <div class="kb-modal-actions">
              <button class="adm-btn adm-btn-ghost" type="button" :disabled="submitting" @click="close">取消</button>
              <button class="adm-btn adm-btn-primary" type="submit" :disabled="submitting">
                {{ submitting ? '创建中…' : '创建文档' }}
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
  --adm-bg: #f5f7fb;
  --adm-card: #ffffff;
  --adm-border: #e9edf5;
  --adm-shadow: 0 1px 2px rgba(15, 23, 42, 0.04), 0 4px 14px rgba(15, 23, 42, 0.04);

  position: relative;
  width: 480px;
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

.kb-field {
  margin-bottom: 16px;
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

.doc-content-input {
  padding: 10px 12px;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.7;
  color: var(--adm-text, #0f172a);
  resize: vertical;
  min-height: 140px;
}

.doc-content-input::placeholder {
  color: var(--adm-text-3, #94a3b8);
}

.kb-field-hint {
  margin: 5px 0 0;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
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
