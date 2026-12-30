<script setup lang="ts">
/**
 * 意图树导航节点（递归组件）：左右主从布局的左侧树导航。
 * 行内容：展开/折叠开关 + 意图名称（停用节点置灰并带「停用」角标），
 * 点击行向父级冒泡 select 事件；选中态由父级传入的 selectedCode 匹配渲染，
 * 详情展示与操作统一放在右侧详情面板。
 */
import { computed, ref } from 'vue'
import type { IntentTreeVO } from '@/api/intentNode'

const props = defineProps<{
  /** 当前节点 */
  node: IntentTreeVO
  /** 树深度（根为 0），用于行缩进 */
  depth: number
  /** 当前选中节点的 intentCode */
  selectedCode: string | null
}>()

const emit = defineEmits<{
  (e: 'select', node: IntentTreeVO): void
}>()

/** 子节点展开状态：默认展开 */
const expanded = ref(true)

const children = computed(() => props.node.children ?? [])
const hasChildren = computed(() => children.value.length > 0)
const selected = computed(() => props.node.intentCode === props.selectedCode)
</script>

<template>
  <li class="itn-item">
    <!-- 导航行：点击选中，开关区域拦截点击避免误触发行选中 -->
    <div
        class="itn-row"
        :class="{ 'itn-row-selected': selected, 'itn-row-off': node.enabled !== 1 }"
        :style="{ paddingLeft: `calc(10px + ${depth * 18}px)` }"
        role="button"
        tabindex="0"
        :title="node.name"
        @click="emit('select', node)"
        @keydown.enter="emit('select', node)"
        @keydown.space.prevent="emit('select', node)"
    >
      <!-- 展开/折叠开关：无子节点时用占位保持缩进对齐 -->
      <span
          v-if="hasChildren"
          class="itn-toggle"
          :class="{ open: expanded }"
          role="button"
          tabindex="-1"
          :aria-label="expanded ? '折叠子节点' : '展开子节点'"
          @click.stop="expanded = !expanded"
      >
        <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m9 6 6 6-6 6" />
        </svg>
      </span>
      <span v-else class="itn-toggle itn-toggle-empty" aria-hidden="true"></span>

      <span class="itn-name">{{ node.name }}</span>
      <span v-if="node.kind === 1" class="itn-type-badge">知识库</span>
      <span v-if="node.enabled !== 1" class="itn-off-badge">停用</span>
    </div>

    <!-- 子节点列表 -->
    <ul v-if="hasChildren && expanded" class="itn-children">
      <IntentTreeNode
          v-for="child in children"
          :key="child.intentCode"
          :node="child"
          :depth="depth + 1"
          :selected-code="selectedCode"
          @select="emit('select', $event)"
      />
    </ul>
  </li>
</template>

<style scoped>
.itn-item,
.itn-children {
  margin: 0;
  padding: 0;
  list-style: none;
}

/* ===== 导航行 ===== */
.itn-row {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 10px;
  border-radius: 8px;
  color: var(--adm-text-2, #64748b);
  font-size: 13px;
  cursor: pointer;
  user-select: none;
  transition: background 0.2s ease, color 0.2s ease;
}

.itn-row:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.itn-row:focus-visible {
  outline: 2px solid var(--adm-primary, #6366f1);
  outline-offset: -2px;
}

/* 选中态：主色软底 */
.itn-row-selected,
.itn-row-selected:hover {
  background: var(--adm-primary-soft, #eef2ff);
  color: var(--adm-primary-deep, #4f46e5);
  font-weight: 600;
}

/* 停用节点置灰 */
.itn-row-off {
  color: var(--adm-text-3, #94a3b8);
}

/* 展开/折叠开关 */
.itn-toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border-radius: 5px;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  flex: none;
  transition: background 0.2s ease, color 0.2s ease;
}

.itn-toggle:hover {
  background: #e2e8f0;
  color: var(--adm-text, #0f172a);
}

.itn-row-selected .itn-toggle {
  color: var(--adm-primary-deep, #4f46e5);
}

.itn-toggle svg {
  transition: transform 0.2s ease;
}

.itn-toggle.open svg {
  transform: rotate(90deg);
}

/* 无子节点时的缩进占位 */
.itn-toggle-empty {
  cursor: default;
}

/* 名称 */
.itn-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 停用角标 */
.itn-off-badge {
  flex: none;
  padding: 1px 6px;
  border-radius: 999px;
  background: #f1f5f9;
  color: var(--adm-text-3, #94a3b8);
  font-size: 10px;
  font-weight: 500;
}

/* 知识库意图角标：琥珀色，与停用角标同规格 */
.itn-type-badge {
  flex: none;
  padding: 1px 6px;
  border-radius: 999px;
  background: #fffbeb;
  color: #b45309;
  font-size: 10px;
  font-weight: 500;
}

@media (prefers-reduced-motion: reduce) {
  .itn-row,
  .itn-toggle,
  .itn-toggle svg {
    transition: none !important;
    animation: none !important;
  }
}
</style>
