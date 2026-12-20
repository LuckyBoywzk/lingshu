<script setup lang="ts">
/**
 * 通用下拉选择：自绘触发器 + 弹出列表，替代原生 <select>，
 * 视觉与 admin 主题统一（indigo 主色、11px 圆角、adm-input 高度）。
 *
 * 可访问性：
 * - 触发器 role="combobox"（aria-haspopup/aria-expanded/aria-controls），
 *   列表 role="listbox"，选项 role="option" + aria-selected；
 * - 键盘操作：Enter/Space/↓/↑ 打开或移动高亮，Home/End 跳边界，
 *   Enter/Space 选中，Esc 关闭（不冒泡，避免连带关闭上层弹窗），Tab 移出即关闭；
 * - 焦点始终保持在触发器上，通过 aria-activedescendant 同步高亮项；
 * - 点击组件外部自动关闭。
 */
import { computed, onBeforeUnmount, ref, watch } from 'vue'

export interface SelectOption {
  value: string
  label: string
  /** 禁用项：置灰展示、不可选中，键盘导航自动跳过 */
  disabled?: boolean
}

const props = defineProps<{
  /** 用作触发器元素 id，可与表单 label 的 for 关联 */
  id?: string
  modelValue: string
  options: SelectOption[]
  placeholder?: string
  disabled?: boolean
  /** 无障碍名称：标注触发器与弹出列表的用途（如「状态筛选」「每页条数」） */
  ariaLabel?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
}>()

const rootEl = ref<HTMLElement | null>(null)
const triggerEl = ref<HTMLButtonElement | null>(null)
const open = ref(false)
/** 键盘/悬停高亮的选项下标 */
const activeIndex = ref(-1)

const listboxId = computed(() => `${props.id ?? 'common-select'}-listbox`)

const selectedLabel = computed(
    () => props.options.find((o) => o.value === props.modelValue)?.label ?? '',
)

const activeOptionId = computed(() =>
    open.value && activeIndex.value >= 0 ? `${listboxId.value}-option-${activeIndex.value}` : undefined,
)

function openList(): void {
  if (props.disabled || open.value) return
  open.value = true
  // 打开时高亮当前选中项，无选中则停在第一个可用项
  const current = props.options.findIndex((o) => o.value === props.modelValue)
  activeIndex.value = current >= 0 ? current : firstEnabledIndex()
}

/** 关闭下拉；refocus 为 false 时不回收焦点（如点击外部、Tab 移出场景） */
function close(refocus = true): void {
  if (!open.value) return
  open.value = false
  activeIndex.value = -1
  if (refocus) triggerEl.value?.focus()
}

function toggle(): void {
  if (open.value) close()
  else openList()
}

function select(option: SelectOption): void {
  if (option.disabled) return
  emit('update:modelValue', option.value)
  close()
}

function firstEnabledIndex(): number {
  const index = props.options.findIndex((o) => !o.disabled)
  return index >= 0 ? index : -1
}

function move(delta: number): void {
  const count = props.options.length
  if (!count) return
  // 跳过禁用项；全部禁用时停在原地
  let index = activeIndex.value
  for (let i = 0; i < count; i++) {
    index = (index + delta + count) % count
    if (!props.options[index]?.disabled) {
      activeIndex.value = index
      return
    }
  }
}

function onTriggerKeydown(e: KeyboardEvent): void {
  if (props.disabled) return
  const active = activeIndex.value >= 0 ? props.options[activeIndex.value] : undefined
  switch (e.key) {
    case 'Enter':
    case ' ':
      e.preventDefault()
      if (open.value && active) select(active)
      else openList()
      break
    case 'ArrowDown':
      e.preventDefault()
      if (open.value) move(1)
      else openList()
      break
    case 'ArrowUp':
      e.preventDefault()
      if (open.value) move(-1)
      else openList()
      break
    case 'Home':
      if (open.value) {
        e.preventDefault()
        activeIndex.value = 0
      }
      break
    case 'End':
      if (open.value) {
        e.preventDefault()
        activeIndex.value = props.options.length - 1
      }
      break
    case 'Escape':
      // 仅在下拉打开时拦截 Esc 并阻止冒泡，避免连带关闭上层弹窗
      if (open.value) {
        e.preventDefault()
        e.stopPropagation()
        close()
      }
      break
    case 'Tab':
      close(false)
      break
  }
}

function onDocPointerDown(e: PointerEvent): void {
  if (open.value && rootEl.value && !rootEl.value.contains(e.target as Node)) close(false)
}

watch(open, (isOpen) => {
  if (isOpen) document.addEventListener('pointerdown', onDocPointerDown, true)
  else document.removeEventListener('pointerdown', onDocPointerDown, true)
})

onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', onDocPointerDown, true)
})
</script>

<template>
  <div ref="rootEl" class="cselect" :class="{ 'is-open': open, 'is-disabled': disabled }">
    <button
        :id="id"
        ref="triggerEl"
        type="button"
        class="cselect-trigger"
        role="combobox"
        aria-haspopup="listbox"
        :aria-expanded="open"
        :aria-controls="listboxId"
        :aria-activedescendant="activeOptionId"
        :aria-label="ariaLabel"
        :disabled="disabled"
        @click="toggle"
        @keydown="onTriggerKeydown"
    >
      <span class="cselect-value" :class="{ 'is-placeholder': !selectedLabel }">
        {{ selectedLabel || placeholder || '请选择' }}
      </span>
      <svg class="cselect-chevron" viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="m6 9 6 6 6-6" />
      </svg>
    </button>

    <Transition name="cselect-pop">
      <ul v-if="open" :id="listboxId" class="cselect-pop" role="listbox" :aria-label="ariaLabel || placeholder || '选项列表'">
        <li
            v-for="(option, index) in options"
            :id="`${listboxId}-option-${index}`"
            :key="option.value"
            class="cselect-option"
            :class="{ 'is-active': index === activeIndex, 'is-selected': option.value === modelValue, 'is-disabled': option.disabled }"
            role="option"
            :aria-selected="option.value === modelValue"
            :aria-disabled="option.disabled || undefined"
            @pointerenter="!option.disabled && (activeIndex = index)"
            @click="select(option)"
        >
          <span class="cselect-option-label">{{ option.label }}</span>
          <svg v-if="option.value === modelValue" class="cselect-check" viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M20 6 9 17l-5-5" />
          </svg>
        </li>
      </ul>
    </Transition>
  </div>
</template>

<style scoped>
.cselect {
  position: relative;
  width: 100%;
}

/* ===== 触发器：与 .adm-input 同规格（36px 高、11px 圆角、13px 字号） ===== */
.cselect-trigger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  height: 36px;
  padding: 0 10px 0 12px;
  box-sizing: border-box;
  background: #fff;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 11px;
  font-family: inherit;
  font-size: 13px;
  text-align: left;
  color: var(--adm-text, #0f172a);
  cursor: pointer;
  outline: none;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.cselect-trigger:hover:not(:disabled) {
  border-color: #c7d2fe;
}

.cselect-trigger:focus-visible {
  border-color: var(--adm-primary, #6366f1);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.cselect.is-open .cselect-trigger {
  border-color: var(--adm-primary, #6366f1);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.cselect.is-disabled .cselect-trigger {
  opacity: 0.6;
  cursor: not-allowed;
}

.cselect-value {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cselect-value.is-placeholder {
  color: var(--adm-text-3, #94a3b8);
}

/* 展开箭头：打开时旋转 180° */
.cselect-chevron {
  flex: none;
  color: var(--adm-text-3, #94a3b8);
  transition: transform 0.2s ease;
}

.cselect.is-open .cselect-chevron {
  transform: rotate(180deg);
}

/* ===== 弹出列表：白底卡片，边框/圆角/阴影与 adm-card 同源 ===== */
.cselect-pop {
  position: absolute;
  top: calc(100% + 6px);
  left: 0;
  right: 0;
  z-index: 30;
  margin: 0;
  padding: 6px;
  list-style: none;
  background: var(--adm-card, #fff);
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 12px;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.07), 0 16px 34px rgba(79, 70, 229, 0.1);
  max-height: 224px;
  overflow-y: auto;
}

/* ===== 选项：悬停与键盘高亮同态，选中项 indigo 软底色 + 勾选图标 ===== */
.cselect-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 8px;
  font-size: 13px;
  color: var(--adm-text, #0f172a);
  cursor: pointer;
  user-select: none;
  transition: background 0.15s ease, color 0.15s ease;
}

.cselect-option.is-active {
  background: #f1f5f9;
}

/* 禁用项：置灰、不可点 */
.cselect-option.is-disabled {
  color: var(--adm-text-3, #94a3b8);
  cursor: not-allowed;
}

.cselect-option.is-disabled.is-active {
  background: transparent;
}

.cselect-option.is-selected {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-weight: 600;
}

.cselect-option-label {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cselect-check {
  flex: none;
  color: var(--adm-primary-deep, #4f46e5);
}

/* ===== 出入场：淡入 + 轻微上移 ===== */
.cselect-pop-enter-active,
.cselect-pop-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}

.cselect-pop-enter-from,
.cselect-pop-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

/* ===== 小屏适配：弹出层高度随视口收缩 ===== */
@media (max-width: 480px) {
  .cselect-pop {
    max-height: 40vh;
  }
}
</style>
