<script setup lang="ts">
/**
 * 全局浮动提示宿主：App.vue 挂载一份，渲染 utils/toast 触发的提示。
 *
 * 统一样式（右上角深色圆角条 + 类型图标）、统一位置、统一时长；
 * 连续弹出时通过 key 重置过渡动画，错误/成功仅图标与强调色不同。
 */
import { computed } from 'vue'
import { message as toastMessage, seq, showToast, hideToast, type as toastType, visible } from '@/utils/toast'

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
        <svg class="app-toast-icon" viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path :d="iconPath" />
        </svg>
        <span class="app-toast-msg">{{ toastMessage }}</span>
        <button class="app-toast-close" type="button" title="关闭" aria-label="关闭提示" @click="hideToast">
          <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
            <line x1="6" y1="6" x2="18" y2="18" />
            <line x1="18" y1="6" x2="6" y2="18" />
          </svg>
        </button>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
/* 统一浮层：右上角展示，进入页面即可见且不遮挡核心内容 */
.app-toast {
  position: fixed;
  top: 24px;
  right: 24px;
  z-index: 1200;
  display: flex;
  align-items: center;
  gap: 9px;
  width: calc(100vw - 48px);
  max-width: 400px;
  padding: 11px 14px 11px 16px;
  border-radius: 11px;
  background: rgba(15, 23, 42, 0.92);
  color: #f8fafc;
  font-size: 13px;
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.28);
}

/* 类型强调色：成功绿 / 失败红 */
.app-toast-icon {
  flex: none;
}

.app-toast.is-success .app-toast-icon {
  color: #34d399;
}

.app-toast.is-error .app-toast-icon {
  color: #f87171;
}

.app-toast-msg {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-toast-close {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: rgba(248, 250, 252, 0.6);
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.app-toast-close:hover {
  background: rgba(248, 250, 252, 0.14);
  color: #f8fafc;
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

/* 小屏适配：同样保持顶部展示，左右贴边 16px */
@media (max-width: 480px) {
  .app-toast {
    top: 16px;
    right: 16px;
    width: auto;
    max-width: none;
  }
}
</style>
