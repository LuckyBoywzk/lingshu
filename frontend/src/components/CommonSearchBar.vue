<script setup lang="ts">
/**
 * 通用搜索栏组件（全局复用，列表型页面统一接入）
 *
 * 能力：
 * - v-model 双向绑定搜索关键词，输入实时触发（父级做实时匹配）
 * - 输入联想建议：suggestions 传入候选词列表，聚焦且有候选时展示下拉，
 *   点击候选项回填关键词并触发 select 事件；Escape 关闭
 * - 默认插槽 #filters：在输入框与搜索按钮之间放置筛选条件（下拉/开关等）
 * - 搜索按钮触发 search 事件；自带清空按钮
 *
 * 样式通过 CSS 变量跟随宿主主题：管理后台自动继承 .adm-shell 的
 * --adm-* 设计令牌，其他页面使用内置回退值。
 */
import { computed, ref } from 'vue'

interface Props {
  modelValue: string
  placeholder?: string
  suggestions?: string[]
}

const props = withDefaults(defineProps<Props>(), {
  placeholder: '搜索',
  suggestions: () => [],
})

const emit = defineEmits<{
  'update:modelValue': [value: string]
  search: []
  select: [value: string]
}>()

const focused = ref(false)

/** 聚焦且有关键词与候选时展示联想下拉 */
const showSuggestions = computed(
    () => focused.value && props.modelValue.trim().length > 0 && props.suggestions.length > 0,
)

function onInput(event: Event): void {
  emit('update:modelValue', (event.target as HTMLInputElement).value)
}

function clearKeyword(): void {
  emit('update:modelValue', '')
  emit('search')
}

function pickSuggestion(value: string): void {
  emit('update:modelValue', value)
  emit('select', value)
  focused.value = false
}

function triggerSearch(): void {
  emit('search')
  focused.value = false
}
</script>

<template>
  <div class="csb">
    <div class="csb-field" :class="{ focus: focused }">
      <svg class="csb-icon" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
        <circle cx="11" cy="11" r="8" />
        <line x1="21" y1="21" x2="16.65" y2="16.65" />
      </svg>
      <input
          class="csb-input"
          type="text"
          :value="modelValue"
          :placeholder="placeholder"
          aria-label="搜索关键词"
          @input="onInput"
          @focus="focused = true"
          @blur="focused = false"
          @keydown.escape="focused = false"
          @keydown.enter="triggerSearch"
      />
      <button v-if="modelValue" class="csb-clear" type="button" title="清空" aria-label="清空搜索" @mousedown.prevent @click="clearKeyword">
        <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
          <line x1="18" y1="6" x2="6" y2="18" />
          <line x1="6" y1="6" x2="18" y2="18" />
        </svg>
      </button>

      <!-- 联想建议下拉：mousedown.prevent 防止输入框失焦在点击前触发 -->
      <Transition name="csb-drop">
        <ul v-if="showSuggestions" class="csb-suggestions" role="listbox" aria-label="搜索建议">
          <li
              v-for="s in suggestions"
              :key="s"
              class="csb-suggestion"
              role="option"
              :aria-selected="s === modelValue"
              @mousedown.prevent="pickSuggestion(s)"
          >
            <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            {{ s }}
          </li>
        </ul>
      </Transition>
    </div>

    <!-- 筛选条件插槽 -->
    <div v-if="$slots.filters" class="csb-filters">
      <slot name="filters" />
    </div>

    <button class="csb-btn" type="button" @click="triggerSearch">
      <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
        <circle cx="11" cy="11" r="8" />
        <line x1="21" y1="21" x2="16.65" y2="16.65" />
      </svg>
      搜索
    </button>
  </div>
</template>

<style scoped>
.csb {
  --csb-primary: var(--adm-primary, #6366f1);
  --csb-primary-deep: var(--adm-primary-deep, #4f46e5);
  --csb-primary-soft: var(--adm-primary-soft, #eef2ff);
  --csb-border: var(--adm-border, #e9edf5);
  --csb-text: var(--adm-text, #0f172a);
  --csb-text-2: var(--adm-text-2, #64748b);
  --csb-text-3: var(--adm-text-3, #94a3b8);
  --csb-bg: var(--adm-bg, #f5f7fb);

  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}

/* ===== 搜索输入框 ===== */
.csb-field {
  position: relative;
  flex: 1;
  min-width: 200px;
  display: flex;
  align-items: center;
  gap: 8px;
  height: 38px;
  padding: 0 12px;
  background: var(--csb-bg);
  border: 1px solid var(--csb-border);
  border-radius: 11px;
  color: var(--csb-text-3);
  transition: border-color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
}

.csb-field.focus {
  border-color: var(--csb-primary);
  background: #fff;
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--csb-primary) 12%, transparent);
}

.csb-icon {
  flex: none;
}

.csb-input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  outline: none;
  font-family: inherit;
  font-size: 13px;
  color: var(--csb-text);
}

.csb-input::placeholder {
  color: var(--csb-text-3);
}

.csb-clear {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  flex: none;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--csb-text-3);
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.csb-clear:hover {
  background: rgba(15, 23, 42, 0.08);
  color: var(--csb-text);
}

/* ===== 联想建议下拉 ===== */
.csb-suggestions {
  position: absolute;
  top: calc(100% + 6px);
  left: 0;
  right: 0;
  z-index: 30;
  margin: 0;
  padding: 6px;
  list-style: none;
  background: #fff;
  border: 1px solid var(--csb-border);
  border-radius: 12px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.12);
  max-height: 220px;
  overflow-y: auto;
}

.csb-suggestion {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 12px;
  border-radius: 8px;
  font-size: 13px;
  color: var(--csb-text-2);
  cursor: pointer;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: background 0.15s ease, color 0.15s ease;
}

.csb-suggestion:hover {
  background: var(--csb-primary-soft);
  color: var(--csb-primary-deep);
}

.csb-drop-enter-active,
.csb-drop-leave-active {
  transition: opacity 0.16s ease, transform 0.16s ease;
}

.csb-drop-enter-from,
.csb-drop-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

/* ===== 筛选区与搜索按钮 ===== */
.csb-filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
}

.csb-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 38px;
  padding: 0 18px;
  flex: none;
  border: none;
  border-radius: 11px;
  background: linear-gradient(135deg, #818cf8, #6366f1);
  color: #fff;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  box-shadow: 0 6px 16px rgba(99, 102, 241, 0.32), inset 0 1px 0 rgba(255, 255, 255, 0.25);
  transition: background 0.2s ease, transform 0.2s ease, box-shadow 0.2s ease;
}

.csb-btn:hover {
  background: linear-gradient(135deg, #7482f7, #4f46e5);
  transform: translateY(-1px);
  box-shadow: 0 8px 20px rgba(79, 70, 229, 0.36), inset 0 1px 0 rgba(255, 255, 255, 0.25);
}

.csb-btn:active {
  transform: translateY(0) scale(0.97);
}

/* ===== 键盘焦点 ===== */
/* 输入框聚焦态由 .csb-field 统一呈现（主色边框 + 光圈），
   输入框自身不再叠加 outline，避免出现内部多余边框 */
.csb button:focus-visible {
  outline: 2px solid var(--csb-primary);
  outline-offset: 2px;
}

.csb input:focus-visible {
  outline: none;
}

@media (prefers-reduced-motion: reduce) {
  .csb * {
    transition: none !important;
  }
}
</style>
