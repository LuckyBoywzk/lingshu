<script setup lang="ts">
/**
 * 通用分页组件（全局复用，列表型页面统一接入）
 *
 * 能力：
 * - v-model:page 当前页码、v-model:pageSize 每页条数、total 总条数
 * - 页码导航（自动折叠省略号）、上/下一页、每页条数切换、页码跳转
 * - @change 事件在页码或条数变化后触发，供列表页刷新数据
 * - 默认插槽：在控件区左侧追加自定义内容（如批量操作、统计说明）
 *
 * 样式通过 CSS 变量跟随宿主主题：管理后台自动继承 .adm-shell 的
 * --adm-* 设计令牌，其他页面使用内置回退值。
 */
import { computed, ref } from 'vue'
import CommonSelect from '@/components/CommonSelect.vue'

interface Props {
  page: number
  pageSize: number
  total: number
  pageSizes?: number[]
  showTotal?: boolean
  showSizes?: boolean
  showJumper?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  pageSizes: () => [5, 10, 20, 50],
  showTotal: true,
  showSizes: true,
  showJumper: true,
})

const emit = defineEmits<{
  'update:page': [value: number]
  'update:pageSize': [value: number]
  change: []
}>()

const totalPages = computed(() => Math.max(1, Math.ceil(props.total / props.pageSize)))

/** 当前页展示的记录区间：左闭右开换算，无数据时两端均为 0 */
const rangeStart = computed(() => (props.total === 0 ? 0 : (props.page - 1) * props.pageSize + 1))
const rangeEnd = computed(() => Math.min(props.page * props.pageSize, props.total))

type PageCell = number | 'ellipsis-left' | 'ellipsis-right'

/** 页码折叠：总页数 ≤7 全展示，否则保留首尾页并压缩中间窗口 */
const cells = computed<PageCell[]>(() => {
  const t = totalPages.value
  const p = props.page
  if (t <= 7) {
    return Array.from({ length: t }, (_, i) => i + 1)
  }
  const list: PageCell[] = [1]
  let start = Math.max(2, p - 1)
  let end = Math.min(t - 1, p + 1)
  if (p <= 3) {
    start = 2
    end = 4
  }
  if (p >= t - 2) {
    start = t - 3
    end = t - 1
  }
  if (start > 2) list.push('ellipsis-left')
  for (let i = start; i <= end; i++) list.push(i)
  if (end < t - 1) list.push('ellipsis-right')
  list.push(t)
  return list
})

/** 跳页并自动钳制到合法范围 */
function go(target: number): void {
  const next = Math.min(totalPages.value, Math.max(1, target))
  if (next === props.page) return
  emit('update:page', next)
  emit('change')
}

/** 每页条数下拉选项 */
const sizeOptions = computed(() =>
    props.pageSizes.map((s) => ({ value: String(s), label: `${s} 条/页` })),
)

/** 每页条数切换：重置回第 1 页避免越界 */
function onSizeChange(value: string): void {
  const size = Number(value)
  if (size === props.pageSize) return
  emit('update:pageSize', size)
  if (props.page !== 1) emit('update:page', 1)
  emit('change')
}

/** 页码跳转输入 */
const jumperInput = ref('')

function jump(): void {
  const n = Number.parseInt(jumperInput.value, 10)
  jumperInput.value = ''
  if (Number.isNaN(n)) return
  go(n)
}
</script>

<template>
  <nav class="pag" aria-label="分页导航">
    <!-- 扩展插槽：自定义内容 / 交互 -->
    <div v-if="$slots.default" class="pag-extra">
      <slot />
    </div>

    <span v-if="showTotal" class="pag-total">显示第 {{ rangeStart }} - {{ rangeEnd }} 条，共 {{ total }} 条记录</span>

    <div class="pag-right">
      <CommonSelect
          v-if="showSizes"
          id="pag-size-select"
          class="pag-size-select"
          :model-value="String(pageSize)"
          :options="sizeOptions"
          aria-label="每页条数"
          @update:model-value="onSizeChange"
      />

      <div class="pag-pages">
        <button class="pag-btn" type="button" :disabled="page <= 1" aria-label="上一页" @click="go(page - 1)">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <polyline points="15 18 9 12 15 6" />
          </svg>
        </button>
        <template v-for="(cell, i) in cells" :key="`${cell}-${i}`">
          <span v-if="typeof cell === 'string'" class="pag-ellipsis" aria-hidden="true">…</span>
          <button
              v-else
              class="pag-btn pag-num"
              type="button"
              :class="{ active: cell === page }"
              :aria-current="cell === page ? 'page' : undefined"
              @click="go(cell)"
          >
            {{ cell }}
          </button>
        </template>
        <button class="pag-btn" type="button" :disabled="page >= totalPages" aria-label="下一页" @click="go(page + 1)">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <polyline points="9 18 15 12 9 6" />
          </svg>
        </button>
      </div>

      <span v-if="showJumper && totalPages > 1" class="pag-jumper">
        跳至
        <input
            v-model="jumperInput"
            class="pag-input"
            type="number"
            min="1"
            :max="totalPages"
            aria-label="页码跳转"
            placeholder="页码"
            @keydown.enter="jump"
            @blur="jump"
        />
        页
      </span>
    </div>
  </nav>
</template>

<style scoped>
.pag {
  --pag-primary: var(--adm-primary, #6366f1);
  --pag-primary-deep: var(--adm-primary-deep, #4f46e5);
  --pag-primary-soft: var(--adm-primary-soft, #eef2ff);
  --pag-border: var(--adm-border, #e9edf5);
  --pag-text: var(--adm-text, #0f172a);
  --pag-text-2: var(--adm-text-2, #64748b);
  --pag-text-3: var(--adm-text-3, #94a3b8);

  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px 14px;
  padding-top: 16px;
  font-size: 13px;
  color: var(--pag-text-2);
}

.pag-extra {
  display: flex;
  align-items: center;
  gap: 10px;
}

.pag-total {
  flex: none;
  font-variant-numeric: tabular-nums;
}

/* 右侧控制区：每页条数 + 页码 + 跳转，整体靠右与左侧统计呼应 */
.pag-right {
  margin-left: auto;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px 14px;
}

/* ===== 每页条数切换：复用 CommonSelect，触发器与页码按钮同高 ===== */
.pag-size-select {
  width: 104px;
  flex: none;
}

.pag-size-select :deep(.cselect-trigger) {
  height: 30px;
  border-radius: 8px;
}

/* ===== 页码按钮 ===== */
.pag-pages {
  display: flex;
  align-items: center;
  gap: 6px;
}

.pag-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 30px;
  height: 30px;
  padding: 0 6px;
  background: #fff;
  border: 1px solid var(--pag-border);
  border-radius: 8px;
  font-family: inherit;
  font-size: 13px;
  color: var(--pag-text-2);
  cursor: pointer;
  font-variant-numeric: tabular-nums;
  transition: border-color 0.2s ease, color 0.2s ease, background 0.2s ease;
}

.pag-btn svg {
  display: block;
  flex: none;
}

.pag-btn:hover:not(:disabled) {
  border-color: color-mix(in srgb, var(--pag-primary) 45%, transparent);
  color: var(--pag-primary-deep);
}

.pag-btn:active:not(:disabled) {
  transform: scale(0.96);
}

.pag-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.pag-num.active {
  background: var(--pag-primary-soft);
  border-color: color-mix(in srgb, var(--pag-primary) 45%, transparent);
  color: var(--pag-primary-deep);
  font-weight: 600;
}

.pag-ellipsis {
  min-width: 20px;
  text-align: center;
  color: var(--pag-text-3);
}

/* ===== 页码跳转 ===== */
.pag-jumper {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex: none;
}

.pag-input {
  width: 56px;
  height: 30px;
  padding: 0 8px;
  background: #fff;
  border: 1px solid var(--pag-border);
  border-radius: 8px;
  font-family: inherit;
  font-size: 13px;
  color: var(--pag-text);
  text-align: center;
  outline: none;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.pag-input:focus {
  border-color: var(--pag-primary);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--pag-primary) 12%, transparent);
}

/* 隐藏 number 输入框的步进按钮 */
.pag-input::-webkit-outer-spin-button,
.pag-input::-webkit-inner-spin-button {
  -webkit-appearance: none;
  margin: 0;
}

.pag-input {
  appearance: textfield;
  -moz-appearance: textfield;
}

/* ===== 键盘焦点 ===== */
.pag button:focus-visible,
.pag input:focus-visible {
  outline: 2px solid var(--pag-primary);
  outline-offset: 2px;
}

@media (prefers-reduced-motion: reduce) {
  .pag * {
    transition: none !important;
  }
}
</style>
