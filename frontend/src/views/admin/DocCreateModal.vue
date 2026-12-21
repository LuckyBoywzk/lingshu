<script setup lang="ts">
/**
 * 新增文档弹窗：上传文件到当前知识库
 *
 * 表单字段：文件（必选，pdf/md/txt/docx/xlsx/csv，≤50MB，支持点击
 * 选择或拖拽到文件区）+ 分块配置
 * （chunkSize / overlap / tolerance，默认值来自 GET /knowledge/doc/chunk-config）；
 * 校验通过后调用 POST /knowledge/doc/upload/{kbId}，成功 emit('success')。
 */
import { onBeforeUnmount, reactive, ref, watch } from 'vue'
import { getChunkConfig, uploadDocument, type ChunkConfig } from '@/api/document'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'

const props = defineProps<{
  open: boolean
  /** 目标知识库 ID（路由 :id） */
  kbId: string
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'success'): void
}>()

/** 后端允许的文件类型（Tika 按 MIME 校验，此处做前置提示） */
const ACCEPT = '.pdf,.md,.txt,.docx,.xlsx,.csv'
/** 与后端 spring.servlet.multipart.max-file-size 一致 */
const MAX_FILE_SIZE = 50 * 1024 * 1024

const fileInput = ref<HTMLInputElement | null>(null)
const form = reactive({
  file: null as File | null,
  chunkSize: 1024,
  overlap: 128,
  tolerance: 3,
})

const submitting = ref(false)
/** 分块配置默认值是否已加载（打开过一次后不再重复请求） */
const configLoaded = ref(false)

/** 关闭弹窗：提交进行中不允许关闭，避免状态错乱 */
function close(): void {
  if (submitting.value) return
  emit('update:open', false)
}

function onEsc(e: KeyboardEvent): void {
  if (e.key === 'Escape') close()
}

/** 打开时拉取默认分块配置并注册 ESC 监听，关闭时移除 */
watch(
    () => props.open,
    (open) => {
      if (open) {
        document.addEventListener('keydown', onEsc)
        if (!configLoaded.value) {
          getChunkConfig()
              .then((config: ChunkConfig) => {
                form.chunkSize = config.chunkSize
                form.overlap = config.overlap
                form.tolerance = config.tolerance
                configLoaded.value = true
              })
              .catch(() => showToast('分块默认配置加载失败，已使用内置默认值', 'error'))
        }
      } else {
        document.removeEventListener('keydown', onEsc)
        clearFile()
      }
    },
)

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})

function pickFile(): void {
  fileInput.value?.click()
}

function onFileChange(e: Event): void {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  if (file) setFile(file)
}

/** 写入待上传文件（点击选择与拖拽投放共用）：校验扩展名后赋值 */
function setFile(file: File): void {
  const dot = file.name.lastIndexOf('.')
  const ext = dot >= 0 ? file.name.slice(dot).toLowerCase() : ''
  if (!ACCEPT.split(',').includes(ext)) {
    showToast('仅支持 pdf / md / txt / docx / xlsx / csv 文件', 'error')
    return
  }
  form.file = file
}

/** 拖拽悬停高亮 */
const dragging = ref(false)

function onDragOver(e: DragEvent): void {
  if (submitting.value) return
  e.preventDefault()
  dragging.value = true
}

function onDragLeave(e: DragEvent): void {
  // 进入子元素时也会触发 dragleave，仅在与目标无父子关系时取消高亮
  const target = e.currentTarget
  if (target instanceof HTMLElement && e.relatedTarget instanceof Node && target.contains(e.relatedTarget)) return
  dragging.value = false
}

function onDrop(e: DragEvent): void {
  e.preventDefault()
  dragging.value = false
  if (submitting.value) return
  const file = e.dataTransfer?.files?.[0]
  if (file) setFile(file)
}

/** 移除已选文件并清空 input 值，保证重复选择同一文件可再次触发 change */
function clearFile(): void {
  form.file = null
  if (fileInput.value) fileInput.value.value = ''
}

/** 字节转可读大小 */
function formatSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(2)} MB`
}

/** 校验单个数值在合理范围内，非法时返回错误文案 */
function validateRange(name: string, value: number, min: number, max: number): string | null {
  if (!Number.isFinite(value) || !Number.isInteger(value)) return `${name}必须为整数`
  if (value < min || value > max) return `${name}需在 ${min} ~ ${max} 之间`
  return null
}

async function handleCreate(): Promise<void> {
  if (submitting.value) return

  const file = form.file
  if (!file) {
    showToast('请选择要上传的文件', 'error')
    return
  }
  if (file.size > MAX_FILE_SIZE) {
    showToast(`文件大小不能超过 50MB（当前 ${formatSize(file.size)}）`, 'error')
    return
  }

  const configError
      = validateRange('块大小', form.chunkSize, 100, 4096)
      ?? validateRange('重叠度', form.overlap, 0, 1024)
      ?? validateRange('可容忍倍数', form.tolerance, 1, 8)
  if (configError) {
    showToast(configError, 'error')
    return
  }
  if (form.overlap >= form.chunkSize) {
    showToast('重叠度需小于块大小', 'error')
    return
  }

  submitting.value = true
  try {
    await uploadDocument(props.kbId, file, {
      chunkSize: form.chunkSize,
      overlap: form.overlap,
      tolerance: form.tolerance,
    })
    emit('success')
    emit('update:open', false)
    showToast('文档上传成功')
  } catch (err) {
    showToast(err instanceof ApiError ? err.message : '文档上传失败，请稍后重试', 'error')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="kb-modal">
      <div v-if="open" class="kb-modal-overlay" @click.self="close">
        <!-- 弹窗容器拦截拖放默认行为，防止误投到文件区外时浏览器直接打开文件 -->
        <div class="kb-modal" role="dialog" aria-modal="true" aria-label="新增文档" @dragover.prevent @drop.prevent>
          <button class="kb-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="kb-modal-title">新增文档</h2>
          <p class="kb-modal-sub">上传文档文件，入库后进入当前知识库的检索范围</p>

          <form class="kb-modal-form" @submit.prevent="handleCreate">
            <div class="kb-field">
              <label for="doc-create-file">文档文件 <i aria-hidden="true">*</i></label>
              <div
                  id="doc-create-file"
                  class="doc-file-picker"
                  :class="{ 'has-file': form.file, 'dragging': dragging }"
                  role="button"
                  tabindex="0"
                  :aria-disabled="submitting"
                  @click="pickFile"
                  @keydown.enter.prevent="pickFile"
                  @keydown.space.prevent="pickFile"
                  @dragover="onDragOver"
                  @dragleave="onDragLeave"
                  @drop="onDrop"
              >
                <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z" />
                  <path d="M14 2v6h6" />
                  <line x1="12" y1="18" x2="12" y2="12" />
                  <polyline points="9 15 12 12 15 15" />
                </svg>
                <span v-if="form.file" class="doc-file-text">
                  <span class="doc-file-name">{{ form.file.name }}</span>
                  <span class="doc-file-size">{{ formatSize(form.file.size) }}</span>
                </span>
                <span v-else class="doc-file-text">
                  <span class="doc-file-name">点击选择文件或拖拽到此处</span>
                  <span class="doc-file-size">支持 pdf / md / txt / docx / xlsx / csv，≤50MB</span>
                </span>
                <button
                    v-if="form.file && !submitting"
                    class="doc-file-clear"
                    type="button"
                    title="移除文件"
                    aria-label="移除文件"
                    @click.stop="clearFile"
                >
                  <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                    <line x1="6" y1="6" x2="18" y2="18" />
                    <line x1="18" y1="6" x2="6" y2="18" />
                  </svg>
                </button>
              </div>
              <input
                  ref="fileInput"
                  class="doc-file-input"
                  type="file"
                  :accept="ACCEPT"
                  :disabled="submitting"
                  @change="onFileChange"
              />
            </div>

            <div class="doc-config-grid">
              <div class="kb-field">
                <label for="doc-create-chunk-size">块大小</label>
                <input
                    id="doc-create-chunk-size"
                    v-model.number="form.chunkSize"
                    type="number"
                    class="adm-input"
                    min="100"
                    max="4096"
                    :disabled="submitting"
                />
              </div>
              <div class="kb-field">
                <label for="doc-create-overlap">重叠度</label>
                <input
                    id="doc-create-overlap"
                    v-model.number="form.overlap"
                    type="number"
                    class="adm-input"
                    min="0"
                    max="1024"
                    :disabled="submitting"
                />
              </div>
              <div class="kb-field">
                <label for="doc-create-tolerance">可容忍倍数</label>
                <input
                    id="doc-create-tolerance"
                    v-model.number="form.tolerance"
                    type="number"
                    class="adm-input"
                    min="1"
                    max="8"
                    :disabled="submitting"
                />
              </div>
            </div>
            <p class="kb-field-hint">分块参数控制文档切分粒度，可容忍倍数 × 块大小 = 最大容忍度（超出按块大小强制切分），默认值来自系统配置</p>

            <div class="kb-modal-actions">
              <button class="adm-btn adm-btn-ghost" type="button" :disabled="submitting" @click="close">取消</button>
              <button class="adm-btn adm-btn-primary" type="submit" :disabled="submitting">
                {{ submitting ? '上传中…' : '上传文档' }}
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

/* 文件选择器：整块可点击的虚线区域，选中后展示文件名与大小 */
.doc-file-picker {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  box-sizing: border-box;
  padding: 14px 16px;
  border: 1px dashed var(--adm-border, #e9edf5);
  border-radius: 11px;
  background: var(--adm-bg, #f5f7fb);
  color: var(--adm-text-3, #94a3b8);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
}

.doc-file-picker:hover:not(:disabled) {
  border-color: #c7d2fe;
  color: var(--adm-primary, #6366f1);
}

.doc-file-picker:focus-visible {
  outline: none;
  border-color: var(--adm-primary, #6366f1);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.doc-file-picker.has-file {
  border-style: solid;
  border-color: #c7d2fe;
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
}

/* 拖拽悬停：主色高亮提示可投放 */
.doc-file-picker.dragging {
  border-style: solid;
  border-color: var(--adm-primary, #6366f1);
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary, #6366f1);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.doc-file-picker[aria-disabled='true'] {
  opacity: 0.6;
  cursor: not-allowed;
}

.doc-file-text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.doc-file-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.doc-file-size {
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
}

.doc-file-clear {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  flex: none;
  padding: 0;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.doc-file-clear:hover {
  background: #e2e8f0;
  color: var(--adm-text, #0f172a);
}

/* 隐藏的原生 file input，由 .doc-file-picker 代为触发 */
.doc-file-input {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
}

/* 分块配置三列布局 */
.doc-config-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
  margin-bottom: 4px;
}

.kb-field-hint {
  margin: 0 0 16px;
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
