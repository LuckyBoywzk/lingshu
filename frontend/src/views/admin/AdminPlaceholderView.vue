<script setup lang="ts">
/**
 * 管理后台占位页：用户管理 / AI 管理 / 系统管理共用。
 * 标题由路由 meta.title 驱动，卡片为可替换占位区域，
 * 业务结构确认后直接替换网格内容即可。
 */
import { useRoute } from 'vue-router'
import AdminPageHead from './AdminPageHead.vue'

const route = useRoute()
</script>

<template>
  <div class="adm-page">
    <AdminPageHead :title="String(route.meta.title ?? '')" desc="该模块结构待业务确认后填充，以下卡片均可替换">
      <button class="adm-btn adm-btn-ghost" type="button">占位操作</button>
    </AdminPageHead>

    <div class="adm-grid">
      <!-- 统计卡占位 ×4 -->
      <article v-for="i in 4" :key="i" class="adm-card adm-span-3 adm-stat">
        <p class="adm-stat-label">指标 {{ i }}</p>
        <p class="adm-stat-value">—</p>
        <span class="adm-stat-delta tone-muted">待接入</span>
      </article>

      <!-- 空状态占位卡 -->
      <article class="adm-card adm-span-12 ph-empty">
        <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <rect x="3" y="3" width="7" height="9" rx="1.5" />
          <rect x="14" y="3" width="7" height="5" rx="1.5" />
          <rect x="14" y="12" width="7" height="9" rx="1.5" />
          <rect x="3" y="16" width="7" height="5" rx="1.5" />
        </svg>
        <p class="ph-title">{{ route.meta.title }}模块规划中</p>
        <p class="ph-desc">该功能即将上线，页面结构确认后将替换为正式内容</p>
      </article>
    </div>
  </div>
</template>

<style scoped>
.ph-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 64px 24px;
  text-align: center;
  color: var(--adm-text-3, #94a3b8);
}

.ph-title {
  margin: 10px 0 0;
  font-size: 15px;
  font-weight: 500;
  color: var(--adm-text-2, #64748b);
}

.ph-desc {
  margin: 0;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
}
</style>
