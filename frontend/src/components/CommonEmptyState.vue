<script setup lang="ts">
/**
 * 通用空状态组件
 *
 * 内联 SVG 插画（跟随主题色、任意缩放不失真）+ 主标题 + 辅助描述，
 * 可选默认插槽放操作按钮；列表/数据区域无数据时由父级条件渲染。
 */
defineProps<{
  /** 主标题：点明当前无内容状态 */
  title: string
  /** 辅助描述：补充引导信息或操作提示 */
  description?: string
  /** 插画类型：default 通用文档插画 / search 搜索插画 */
  type?: 'default' | 'search'
}>()
</script>

<template>
  <div class="ces" role="status">
    <!-- 插画：default = 文档抽屉 / search = 放大镜文档 -->
    <svg
        class="ces-art"
        :class="{ 'ces-art-search': type === 'search' }"
        viewBox="0 0 160 120"
        fill="none"
        aria-hidden="true"
    >
      <template v-if="type === 'search'">
        <!-- 底部投影 -->
        <ellipse cx="80" cy="102" rx="52" ry="7" fill="currentColor" class="ces-art-shadow" />
        <!-- 文档 -->
        <path d="M56 22h34l14 14v50a6 6 0 0 1-6 6H56a6 6 0 0 1-6-6V28a6 6 0 0 1 6-6Z" fill="#fff" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linejoin="round" />
        <path d="M90 22v14h14" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" />
        <line x1="60" y1="48" x2="80" y2="48" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linecap="round" />
        <line x1="60" y1="58" x2="74" y2="58" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linecap="round" />
        <!-- 放大镜 -->
        <circle cx="98" cy="76" r="16" fill="#fff" stroke="currentColor" class="ces-art-accent" stroke-width="3" />
        <line x1="110" y1="88" x2="122" y2="100" stroke="currentColor" class="ces-art-accent" stroke-width="4" stroke-linecap="round" />
        <line x1="92" y1="72" x2="104" y2="72" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linecap="round" opacity="0.45" />
      </template>
      <template v-else>
        <!-- 底部投影 -->
        <ellipse cx="80" cy="102" rx="52" ry="7" fill="currentColor" class="ces-art-shadow" />
        <!-- 后层文档 -->
        <path d="M96 26h26l12 12v46a5 5 0 0 1-5 5H96a5 5 0 0 1-5-5V31a5 5 0 0 1 5-5Z" fill="#fff" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linejoin="round" opacity="0.5" />
        <!-- 前层文档 -->
        <path d="M44 34h34l14 14v42a6 6 0 0 1-6 6H44a6 6 0 0 1-6-6V40a6 6 0 0 1 6-6Z" fill="#fff" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linejoin="round" />
        <path d="M78 34v14h14" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" />
        <!-- 内容行 -->
        <line x1="50" y1="62" x2="76" y2="62" stroke="currentColor" class="ces-art-accent" stroke-width="3" stroke-linecap="round" />
        <line x1="50" y1="72" x2="70" y2="72" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linecap="round" opacity="0.45" />
        <line x1="50" y1="82" x2="74" y2="82" stroke="currentColor" class="ces-art-stroke" stroke-width="2.5" stroke-linecap="round" opacity="0.45" />
        <!-- 星形点缀 -->
        <path d="M120 44l2.2 4.6 4.6 2.2-4.6 2.2-2.2 4.6-2.2-4.6-4.6-2.2 4.6-2.2Z" fill="currentColor" class="ces-art-accent" opacity="0.7" />
        <circle cx="34" cy="52" r="3" fill="currentColor" class="ces-art-accent" opacity="0.35" />
      </template>
    </svg>

    <p class="ces-title">{{ title }}</p>
    <p v-if="description" class="ces-desc">{{ description }}</p>

    <!-- 可选操作区 -->
    <div v-if="$slots.default" class="ces-actions">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.ces {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 48px 24px 40px;
  text-align: center;
}

/* 插画：跟随主题色描边/点缀，宽度自适应不超出容器 */
.ces-art {
  width: 148px;
  max-width: 60%;
  height: auto;
  color: var(--adm-primary, #6366f1);
  margin-bottom: 20px;
}

.ces-art-shadow {
  opacity: 0.06;
}

.ces-art-stroke {
  opacity: 0.55;
}

.ces-art-accent {
  opacity: 0.85;
}

.ces-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
}

.ces-desc {
  margin: 8px 0 0;
  max-width: 360px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--adm-text-3, #94a3b8);
}

.ces-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 18px;
}

@media (max-width: 480px) {
  .ces {
    padding: 36px 16px 32px;
  }

  .ces-art {
    width: 120px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .ces,
  .ces-art {
    transition: none !important;
  }
}
</style>
