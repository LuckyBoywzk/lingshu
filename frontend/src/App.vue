<script setup lang="ts">
/**
 * 应用根组件：路由视图 + 全局登录弹窗（auth/loginModal 开关驱动）
 * + 全局浮动提示宿主（utils/toast 统一触发的成功/失败反馈）
 */
import LoginModal from '@/components/LoginModal.vue'
import ToastHost from '@/components/ToastHost.vue'
</script>

<template>
  <router-view />
  <LoginModal />
  <ToastHost />
</template>
