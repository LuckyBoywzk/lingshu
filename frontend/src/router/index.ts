/**
 * 路由配置：/ 首页新建会话、/conversation/:id 会话消息页。
 * 未登录同样可浏览首页（登录通过全局弹窗完成，不再有独立登录页）
 */
import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'home',
      component: () => import('@/views/HomeView.vue'),
    },
    {
      path: '/conversation/:id',
      name: 'conversation',
      component: () => import('@/views/HomeView.vue'),
    },
  ],
})

export default router
