<script setup lang="ts">
/**
 * 全局浮动提示宿主：App.vue 挂载一份，渲染 utils/toast 触发的提示。
 *
 * 视觉遵循项目设计系统：白底卡片（--adm-card / --adm-border）+
 * 软色类型徽章（成功绿 / 失败红）+ 底部自动关闭进度条，
 * 样式使用 var(--adm-*, 回退值) 双主题兼容（浮层挂在 body 下，
 * 管理后台内自动继承 .adm-shell 令牌，其他页面走回退值）。
 * 统一位置、统一时长；连续弹出时通过 key 重置过渡与进度动画，
 * 成功/错误仅徽章配色与图标不同。
 */
import { computed } from 'vue'
import { message as toastMessage, seq, hideToast, type as toastType, visible, TOAST_DURATION } from '@/utils/toast'

const iconPath = computed(() =>
    toastType.value === 'error'
        ? 'M12 9v4M12 17h.01M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z'
        : 'M20 6 9 17l-5-5',
)
</script>

<template>
  <Teleport to="body">
    <Transition name="app-toast">
      <div
          v-if="visible"
          :key="seq"
          class="app-toast"
          :class="toastType === 'error' ? 'is-error' : 'is-success'"
          :role="toastType === 'error' ? 'alert' : 'status'"
          :aria-live="toastType === 'error' ? 'assertive' : 'polite'"
      >
        <span class="app-toast-badge" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path :d="iconPath" />
          </svg>
        </span>
        <span class="app-toast-msg">{{ toastMessage }}</span>
        <button class="app-toast-close" type="button" title="关闭" aria-label="关闭提示" @click="hideToast">
          <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
            <line x1="6" y1="6" x2="18" y2="18" />
            <line x1="18" y1="6" x2="6" y2="18" />
          </svg>
        </button>
        <!-- 自动关闭进度条：时长与 utils/toast 的 TOAST_DURATION 保持一致，纯视觉反馈 -->
        <i class="app-toast-progress" aria-hidden="true"></i>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
/* 浮层卡片：与 adm-card 同语言（白底 + 细边框 + 柔和阴影） */
.app-toast {
  position: fixed;
  top: 24px;
  right: 24px;
  z-index: 1200;
  display: flex;
  align-items: center;
  gap: 10px;
  width: calc(100vw - 48px);
  max-width: 400px;
  padding: 12px 12px 14px 14px;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 14px;
  background: var(--adm-card, #ffffff);
  color: var(--adm-text, #0f172a);
  font-size: 13px;
  font-weight: 500;
  box-shadow: var(--adm-shadow-hover, 0 4px 10px rgba(15, 23, 42, 0.07), 0 16px 34px rgba(79, 70, 229, 0.1));
  overflow: hidden;
}

/* 类型徽章：软色底 + 同系深色图标（与列表图标配色规则一致） */
.app-toast-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  flex: none;
  border-radius: 9px;
}

.app-toast.is-success .app-toast-badge {
  background: #ecfdf5;
  color: var(--adm-green, #10b981);
}

.app-toast.is-error .app-toast-badge {
  background: #fef2f2;
  color: #dc2626;
}

.app-toast-msg {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 关闭按钮：与列表图标按钮（kb-icon-btn）同规格的交互反馈 */
.app-toast-close {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.app-toast-close:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.app-toast-close:active {
  transform: scale(0.92);
}

/* 自动关闭进度条：从满宽匀速收缩，与显示时长同步 */
.app-toast-progress {
  position: absolute;
  left: 0;
  bottom: 0;
  width: 100%;
  height: 3px;
  background: currentColor;
  transform-origin: left;
  animation: app-toast-progress-shrink 3000ms linear forwards;
}

.app-toast.is-success .app-toast-progress {
  color: var(--adm-green, #10b981);
}

.app-toast.is-error .app-toast-progress {
  color: #dc2626;
}

@keyframes app-toast-progress-shrink {
  from {
    transform: scaleX(1);
  }
  to {
    transform: scaleX(0);
  }
}

/* 出入场：淡入淡出 + 轻微下滑，与右上角位置方向一致 */
.app-toast-enter-active,
.app-toast-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.app-toast-enter-from,
.app-toast-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

/* 小屏适配：保持顶部展示，左右贴边 16px */
@media (max-width: 480px) {
  .app-toast {
    top: 16px;
    right: 16px;
    width: auto;
    max-width: none;
  }
}

/* 减弱动效：隐藏进度条避免与 JS 计时不同步的视觉误导 */
@media (prefers-reduced-motion: reduce) {
  .app-toast,
  .app-toast-close {
    transition: none;
  }

  .app-toast-progress {
    animation: none;
    opacity: 0;
  }
}
</style>
