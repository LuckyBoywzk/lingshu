/**
 * 路由配置：/login 登录页（公开）、/ 首页新建会话（受保护）、
 * /conversation/:id 会话消息页（受保护，刷新后从 URL 恢复会话）
 */
import { createRouter, createWebHistory } from 'vue-router'
import { getUser } from '@/auth/session'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
    },
    {
      path: '/',
      name: 'home',
      component: () => import('@/views/HomeView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/conversation/:id',
      name: 'conversation',
      component: () => import('@/views/HomeView.vue'),
      meta: { requiresAuth: true },
    },
  ],
})

// 全局守卫：未登录访问受保护页面时重定向到登录页
router.beforeEach((to) => {
  if (to.meta.requiresAuth && !getUser()) {
    return { name: 'login' }
  }
})

export default router
