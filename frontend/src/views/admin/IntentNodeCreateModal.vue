<script setup lang="ts">
/**
 * 新增意图节点弹窗
 *
 * 与术语字典弹窗同风格：遮罩高斯模糊、✕/遮罩/ESC 关闭（提交中禁止关闭）；
 * 提交调用 POST /api/intent/tree，成功后关闭弹窗并通知父级刷新意图树。
 * 父节点由两种入口决定：行内「添加子意图」锁定父节点；页头「新增意图」
 * 打开时可从下拉选择父节点（空 = 创建一级根节点），层级随之自动推导。
 */
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { createIntentNode, INTENT_KIND_OPTIONS, type IntentTreeVO } from '@/api/intentNode'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'
import CommonSelect from '@/components/CommonSelect.vue'

const props = defineProps<{
  open: boolean
  /** 行内「添加子意图」带入的父节点；null 表示由弹窗内下拉自选 */
  parentNode: IntentTreeVO | null
  /** 弹窗内父节点下拉选项（含「根节点」空选项，level 为选项在树中的层级），由视图层根据当前树扁平化生成 */
  parentOptions: { value: string; label: string; level: number }[]
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'success'): void
}>()

/** 状态选项（与后端 enabled 取值 1 启用 / 0 停用对齐） */
const enabledOptions = [
  { value: '1', label: '启用' },
  { value: '0', label: '停用' },
]

const form = reactive({
  intentCode: '',
  /** 意图类型：0 系统内置 / 1 知识库（CommonSelect 字符串值，提交转数字） */
  kind: '0',
  name: '',
  /** 父节点 intentCode，空串表示根节点；锁定时始终为 parentNode.intentCode */
  parentCode: '',
  description: '',
  /** 示例问题：每行一条 */
  examples: '',
  sortOrder: '10',
  enabled: '1',
})

const submitting = ref(false)

/** 父节点是否被锁定（行内「添加子意图」入口） */
const parentLocked = computed(() => !!props.parentNode)

/** 层级自动推导：根节点为 1，子节点为父层级 + 1 */
const computedLevel = computed(() => {
  if (parentLocked.value) return (props.parentNode?.level ?? 0) + 1
  const parent = props.parentOptions.find((o) => o.value === form.parentCode)
  return parent && parent.level > 0 ? parent.level + 1 : 1
})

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
        form.intentCode = ''
        form.kind = '0'
        form.name = ''
        form.parentCode = props.parentNode?.intentCode ?? ''
        form.description = ''
        form.examples = ''
        form.sortOrder = '10'
        form.enabled = '1'
        document.addEventListener('keydown', onEsc)
      } else {
        document.removeEventListener('keydown', onEsc)
      }
    },
)

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})

/** 前置校验：与后端建表字段口径一致，返回第一条错误提示；通过则返回 null */
function validate(): string | null {
  const code = form.intentCode.trim()
  if (!code) return '请输入意图标识'
  if (code.length > 64) return '意图标识不能超过 64 字'
  if (!/^[a-zA-Z][a-zA-Z0-9_-]*$/.test(code)) return '意图标识需以字母开头，仅含字母、数字、下划线或中划线'
  if (!form.name.trim()) return '请输入意图名称'
  if (form.name.trim().length > 64) return '意图名称不能超过 64 字'
  if (form.description.trim().length > 512) return '语义描述不能超过 512 字'
  const sortOrder = Number(form.sortOrder)
  if (!Number.isInteger(sortOrder) || sortOrder < 0) return '同级排序必须是不小于 0 的整数'
  return null
}

async function handleCreate(): Promise<void> {
  const error = validate()
  if (error) {
    showToast(error, 'error')
    return
  }
  if (submitting.value) return

  submitting.value = true
  try {
    // 示例问题：按行拆分去重空行，序列化为 JSON 数组字符串（与建表 examples 口径一致）
    const exampleLines = form.examples
        .split('\n')
        .map((line) => line.trim())
        .filter(Boolean)
    await createIntentNode({
      intentCode: form.intentCode.trim(),
      kind: Number(form.kind) as 0 | 1,
      name: form.name.trim(),
      level: computedLevel.value,
      parentCode: form.parentCode || null,
      description: form.description.trim(),
      examples: exampleLines.length ? JSON.stringify(exampleLines) : '',
      sortOrder: Number(form.sortOrder),
      enabled: Number(form.enabled),
    })
    emit('update:open', false)
    emit('success')
  } catch (err) {
    // 新增失败（如意图标识重复等）：浮动提示后端透出的错误原因，弹窗保持打开
    const reason = err instanceof ApiError ? err.message : '创建失败，请稍后重试'
    showToast(`意图创建失败：${reason}`, 'error')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="kb-modal">
      <div v-if="open" class="kb-modal-overlay" @click.self="close">
        <div class="kb-modal" role="dialog" aria-modal="true" aria-label="新增意图">
          <button class="kb-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="kb-modal-title">新增意图</h2>
          <p class="kb-modal-sub">意图节点将用于 RAG 流程中的意图识别分类</p>

          <form class="kb-modal-form" @submit.prevent="handleCreate">
            <div class="kb-field">
              <label for="intent-create-name">意图名称 <i aria-hidden="true">*</i></label>
              <input
                  id="intent-create-name"
                  v-model="form.name"
                  type="text"
                  class="adm-input"
                  placeholder="如：知识库问答"
                  maxlength="64"
                  autocomplete="off"
                  :disabled="submitting"
              />
            </div>

            <div class="kb-field">
              <label for="intent-create-code">意图标识 <i aria-hidden="true">*</i></label>
              <input
                  id="intent-create-code"
                  v-model="form.intentCode"
                  type="text"
                  class="adm-input adm-input-mono"
                  placeholder="如：kb_qa / chitchat"
                  maxlength="64"
                  autocomplete="off"
                  :disabled="submitting"
              />
              <p class="kb-field-hint">意图树内唯一，父子关联与识别结果均使用该标识</p>
            </div>

            <div class="kb-field">
              <label for="intent-create-kind">意图类型</label>
              <CommonSelect
                  id="intent-create-kind"
                  v-model="form.kind"
                  :options="INTENT_KIND_OPTIONS"
                  aria-label="意图类型"
                  :disabled="submitting"
              />
              <p class="kb-field-hint">知识库意图命中后才触发知识库检索；系统内置意图由模型直接回答</p>
            </div>

            <div class="kb-field">
              <label for="intent-create-parent">父节点</label>
              <input
                  v-if="parentLocked"
                  id="intent-create-parent"
                  type="text"
                  class="adm-input"
                  :value="parentNode ? `${parentNode.name}（${parentNode.intentCode}）` : ''"
                  readonly
                  disabled
              />
              <CommonSelect
                  v-else
                  id="intent-create-parent"
                  v-model="form.parentCode"
                  :options="parentOptions"
                  aria-label="选择父节点"
                  :disabled="submitting"
              />
              <p class="kb-field-hint">留空创建一级根节点；层级将自动推导为 L{{ computedLevel }}</p>
            </div>

            <div class="kb-field">
              <label for="intent-create-desc">语义描述</label>
              <textarea
                  id="intent-create-desc"
                  v-model="form.description"
                  class="adm-input adm-textarea"
                  placeholder="描述该意图覆盖的问题范围，将作为 LLM 意图分类的判断依据"
                  maxlength="512"
                  rows="3"
                  :disabled="submitting"
              ></textarea>
            </div>

            <div class="kb-field">
              <label for="intent-create-examples">示例问题</label>
              <textarea
                  id="intent-create-examples"
                  v-model="form.examples"
                  class="adm-input adm-textarea"
                  placeholder="每行一条示例问题，如：&#10;RAG是什么技术？&#10;文档分块的overlap参数有什么作用？"
                  rows="4"
                  :disabled="submitting"
              ></textarea>
              <p class="kb-field-hint">作为意图识别的 few-shot 素材，建议 2~5 条</p>
            </div>

            <div class="kb-field-row">
              <div class="kb-field">
                <label for="intent-create-sort">同级排序 <i aria-hidden="true">*</i></label>
                <input
                    id="intent-create-sort"
                    v-model="form.sortOrder"
                    type="number"
                    class="adm-input"
                    placeholder="0~999"
                    min="0"
                    max="999"
                    step="1"
                    :disabled="submitting"
                />
              </div>

              <div class="kb-field">
                <label for="intent-create-enabled">状态 <i aria-hidden="true">*</i></label>
                <CommonSelect
                    id="intent-create-enabled"
                    v-model="form.enabled"
                    :options="enabledOptions"
                    aria-label="意图状态"
                    :disabled="submitting"
                />
              </div>
            </div>
            <p class="kb-field-hint">同级排序越小越靠前；停用状态不参与意图识别</p>

            <div class="kb-modal-actions">
              <button class="adm-btn adm-btn-ghost" type="button" :disabled="submitting" @click="close">取消</button>
              <button class="adm-btn adm-btn-primary" type="submit" :disabled="submitting">
                {{ submitting ? '创建中…' : '创建意图' }}
              </button>
            </div>
          </form>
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

/* 排序与状态并排一行 */
.kb-field-row {
  display: flex;
  gap: 14px;
}

/* 文本输入框/文本域与 CommonSelect 触发器完全一致的边框样式 */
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

/* 多行文本域：统一内边距与行高，resize 仅限纵向 */
.kb-field .adm-textarea {
  padding: 9px 12px;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.6;
  color: var(--adm-text, #0f172a);
  resize: vertical;
  min-height: 64px;
}

/* 意图标识输入框使用等宽字体 */
.adm-input-mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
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
