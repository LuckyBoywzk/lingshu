/**
 * 路由配置：/ 首页新建会话、/conversation/:id 会话消息页、/admin 管理后台。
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
    {
      path: '/admin',
      component: () => import('@/views/admin/AdminLayout.vue'),
      children: [
        {
          path: '',
          name: 'admin-overview',
          component: () => import('@/views/admin/AdminPlaceholderView.vue'),
          meta: { title: '概览' },
        },
        {
          // 意图管理无独立页面：父路径重定向到默认二级菜单「意图节点」
          path: 'intent',
          redirect: '/admin/intent/node',
        },
        {
          path: 'intent/node',
          name: 'admin-intent-node',
          component: () => import('@/views/admin/AdminIntentNodeView.vue'),
          meta: { title: '意图节点' },
        },
        {
          path: 'intent/list',
          name: 'admin-intent-list',
          component: () => import('@/views/admin/AdminIntentListView.vue'),
          meta: { title: '意图列表' },
        },
        {
          path: 'kb',
          name: 'admin-kb',
          component: () => import('@/views/admin/AdminKbView.vue'),
          meta: { title: '知识库' },
        },
        {
          path: 'kb/:id/docs',
          name: 'admin-kb-docs',
          component: () => import('@/views/admin/AdminKbDocsView.vue'),
          meta: { title: '文档管理' },
        },
        {
          path: 'kb/:id/docs/:docId',
          name: 'admin-kb-doc-chunks',
          component: () => import('@/views/admin/AdminKbChunksView.vue'),
          meta: { title: '分块列表', parent: 'admin-kb-docs' },
        },
        {
          path: 'users',
          name: 'admin-user-list',
          component: () => import('@/views/admin/AdminUserListView.vue'),
          meta: { title: '用户列表' },
        },
        {
          path: 'users/role',
          name: 'admin-user-role',
          component: () => import('@/views/admin/AdminPlaceholderView.vue'),
          meta: { title: '角色权限' },
        },
        {
          path: 'ai',
          name: 'admin-ai',
          component: () => import('@/views/admin/AdminPlaceholderView.vue'),
          meta: { title: 'AI 管理' },
        },
        {
          path: 'ai/term-dict',
          name: 'admin-ai-term-dict',
          component: () => import('@/views/admin/AdminTermDictView.vue'),
          meta: { title: '术语字典' },
        },
        {
          path: 'system',
          name: 'admin-system',
          component: () => import('@/views/admin/AdminPlaceholderView.vue'),
          meta: { title: '系统管理' },
        },
      ],
    },
  ],
})

export default router
