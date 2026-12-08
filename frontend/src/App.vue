<script setup lang="ts">
/**
 * 应用根组件：路由视图 + 全局登录弹窗（由 auth/loginModal 开关驱动）
 */
import LoginModal from '@/components/LoginModal.vue'
</script>

<template>
  <router-view />
  <LoginModal />
</template>
