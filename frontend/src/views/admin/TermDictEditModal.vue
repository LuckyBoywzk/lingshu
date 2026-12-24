<script setup lang="ts">
/**
 * 编辑术语弹窗
 *
 * 与新增弹窗同结构：表单字段由父级传入的当前术语回填；
 * 提交调用 PUT /api/term/dict/{id}，成功后关闭弹窗并通知父级刷新列表。
 */
import { onBeforeUnmount, reactive, ref, watch } from 'vue'
import { updateTermDict, type TermDictVO } from '@/api/termDict'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'
import CommonSelect from '@/components/CommonSelect.vue'

/** 状态选项（与后端 status 取值 1 启用 / 0 停用对齐） */
const statusOptions = [
  { value: '1', label: '启用' },
  { value: '0', label: '停用' },
]

const props = defineProps<{
  open: boolean
  /** 待编辑的术语（打开时回填表单） */
  term: TermDictVO | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'success'): void
}>()

const form = reactive({
  standardTerm: '',
  source: '',
  priority: '10',
  status: '1',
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

/** 每次打开按当前术语回填表单并注册 ESC 监听，关闭时移除 */
watch(
    () => props.open,
    (open) => {
      if (open) {
        form.standardTerm = props.term?.standardTerm ?? ''
        form.source = props.term?.source ?? ''
        form.priority = String(props.term?.priority ?? 10)
        form.status = String(props.term?.status ?? 1)
        document.addEventListener('keydown', onEsc)
      } else {
        document.removeEventListener('keydown', onEsc)
      }
    },
)

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})

/** 前置校验：与后端校验口径一致，返回第一条错误提示；通过则返回 null */
function validate(): string | null {
  if (!form.standardTerm.trim()) return '请输入标准术语'
  if (form.standardTerm.trim().length > 100) return '标准术语不能超过 100 字'
  if (!form.source.trim()) return '请输入来源词'
  if (form.source.trim().length > 200) return '来源词不能超过 200 字'
  const priority = Number(form.priority)
  if (!Number.isInteger(priority) || priority < 0 || priority > 100) return '优先级必须是 0~100 的整数'
  return null
}

async function handleUpdate(): Promise<void> {
  if (!props.term?.id) {
    showToast('该术语缺少 ID，无法编辑', 'error')
    return
  }
  const error = validate()
  if (error) {
    showToast(error, 'error')
    return
  }
  if (submitting.value) return

  submitting.value = true
  try {
    await updateTermDict(props.term.id, {
      standardTerm: form.standardTerm.trim(),
      source: form.source.trim(),
      priority: Number(form.priority),
      status: Number(form.status),
    })
    emit('update:open', false)
    emit('success')
  } catch (err) {
    // 编辑失败：浮动提示后端透出的错误原因，弹窗保持打开
    const reason = err instanceof ApiError ? err.message : '保存失败，请稍后重试'
    showToast(`术语保存失败：${reason}`, 'error')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="kb-modal">
      <div v-if="open" class="kb-modal-overlay" @click.self="close">
        <div class="kb-modal" role="dialog" aria-modal="true" aria-label="编辑术语">
          <button class="kb-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="kb-modal-title">编辑术语</h2>
          <p class="kb-modal-sub">修改后立即对查询改写生效</p>

          <form class="kb-modal-form" @submit.prevent="handleUpdate">
            <div class="kb-field">
              <label for="term-edit-source">来源词 <i aria-hidden="true">*</i></label>
              <input
                  id="term-edit-source"
                  v-model="form.source"
                  type="text"
                  class="adm-input"
                  placeholder="如：RAG / 检索增强 / 检索增强生成"
                  maxlength="200"
                  autocomplete="off"
                  :disabled="submitting"
              />
              <p class="kb-field-hint">用户输入中出现的原始词、同义词、缩写或黑话</p>
            </div>

            <div class="kb-field">
              <label for="term-edit-standard">标准术语 <i aria-hidden="true">*</i></label>
              <input
                  id="term-edit-standard"
                  v-model="form.standardTerm"
                  type="text"
                  class="adm-input"
                  placeholder="如：检索增强生成"
                  maxlength="100"
                  autocomplete="off"
                  :disabled="submitting"
              />
              <p class="kb-field-hint">归一化后的目标词，改写结果将使用该词</p>
            </div>

            <div class="kb-field-row">
              <div class="kb-field">
                <label for="term-edit-priority">优先级 <i aria-hidden="true">*</i></label>
                <input
                    id="term-edit-priority"
                    v-model="form.priority"
                    type="number"
                    class="adm-input"
                    placeholder="0~100"
                    min="0"
                    max="100"
                    step="1"
                    :disabled="submitting"
                />
              </div>

              <div class="kb-field">
                <label for="term-edit-status">状态 <i aria-hidden="true">*</i></label>
                <CommonSelect
                    id="term-edit-status"
                    v-model="form.status"
                    :options="statusOptions"
                    aria-label="术语状态"
                    :disabled="submitting"
                />
              </div>
            </div>
            <p class="kb-field-hint">同一来源词命中多条时优先级大的生效；停用状态不参与改写</p>

            <div class="kb-modal-actions">
              <button class="adm-btn adm-btn-ghost" type="button" :disabled="submitting" @click="close">取消</button>
              <button class="adm-btn adm-btn-primary" type="submit" :disabled="submitting">
                {{ submitting ? '保存中…' : '保存修改' }}
              </button>
            </div>
          </form>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
/* 遮罩：压暗 + 高斯模糊下方页面 */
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

/* 弹窗被 Teleport 到 body，不在 .adm-shell 作用域内，补全 admin 主题设计变量 */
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
  --adm-shadow-hover: 0 4px 10px rgba(15, 23, 42, 0.07), 0 16px 34px rgba(79, 70, 229, 0.1);

  position: relative;
  width: 440px;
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
  flex: 1;
  min-width: 0;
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

/* 优先级与状态并排一行 */
.kb-field-row {
  display: flex;
  gap: 14px;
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
}
</style>
