<script setup lang="ts">
/**
 * 管理后台页头：标题 + 说明文字 + 右侧操作按钮区（默认插槽）。
 * 样式由 admin.css 的 .adm-page-head 系列提供，各占位页共用。
 */
defineProps<{
  title: string
  desc?: string
}>()
</script>

<template>
  <header class="adm-page-head">
    <div>
      <h1 class="adm-page-title">{{ title }}</h1>
      <p v-if="desc" class="adm-page-desc">{{ desc }}</p>
    </div>
    <div class="adm-page-actions">
      <slot />
    </div>
  </header>
</template>
