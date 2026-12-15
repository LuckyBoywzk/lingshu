<script setup lang="ts">
/**
 * 管理后台布局：白色侧栏（244px，可由顶栏按钮折叠/展开）+ 68px 毛玻璃顶栏
 * （折叠按钮 + 面包屑导航）+ #F5F7FB 卡片式内容区。卡片骨架与设计令牌见
 * admin.css，页面内容通过嵌套路由的 <router-view> 渲染；窄屏（<900px）
 * 侧栏隐藏为抽屉，由顶栏同一按钮唤起。
 */
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { currentUser } from '@/auth/session'
import './admin.css'

const route = useRoute()

/** 窄屏侧栏抽屉开关 */
const sideOpen = ref(false)

/** 桌面端侧栏折叠开关（宽度过渡动画收起/展开） */
const sideCollapsed = ref(false)

/** 顶栏折叠按钮：桌面端切换折叠态，窄屏切换抽屉 */
function toggleSide(): void {
  if (window.matchMedia('(max-width: 900px)').matches) {
    sideOpen.value = !sideOpen.value
  } else {
    sideCollapsed.value = !sideCollapsed.value
  }
}

interface MenuItem {
  path: string
  title: string
  icon: 'overview' | 'kb' | 'users' | 'ai' | 'system'
}

/** 一级菜单：概览 / 知识库 / AI 管理 / 用户管理 / 系统管理 */
const menu: MenuItem[] = [
  { path: '/admin', title: '概览', icon: 'overview' },
  { path: '/admin/kb', title: '知识库', icon: 'kb' },
  { path: '/admin/ai', title: 'AI 管理', icon: 'ai' },
  { path: '/admin/users', title: '用户管理', icon: 'users' },
  { path: '/admin/system', title: '系统管理', icon: 'system' },
]

/** 当前菜单项是否选中：概览为 /admin 根路径，其余按前缀匹配 */
function isActive(item: MenuItem): boolean {
  return item.path === '/admin' ? route.path === '/admin' : route.path.startsWith(item.path)
}

/** 面包屑层级：概览(/admin) → 当前页面；末级为当前页不可点 */
const breadcrumbs = computed(() => {
  const items: { label: string; path: string }[] = [{ label: '概览', path: '/admin' }]
  if (route.path !== '/admin') {
    const current = menu.find((m) => m.path !== '/admin' && route.path.startsWith(m.path))
    if (current) items.push({ label: current.title, path: current.path })
  }
  return items
})

/** 路由切换后收起窄屏抽屉 */
watch(
  () => route.path,
  () => {
    sideOpen.value = false
  },
)

/** 对话首页在新标签页打开，不离开管理后台 */
function openChat(): void {
  window.open('/', '_blank')
}

const displayName = computed(() => currentUser.value?.username ?? '未登录')
const avatarChar = computed(() => displayName.value.slice(0, 1).toUpperCase())
</script>

<template>
  <div class="adm-shell">
    <aside class="adm-side" :class="{ open: sideOpen, collapsed: sideCollapsed }">
      <div class="side-inner">
      <div class="side-brand">
        <span class="brand-orb" aria-hidden="true"></span>
        <span class="brand-text">灵枢<small>管理后台</small></span>
      </div>

      <nav class="side-menu">
        <router-link
          v-for="item in menu"
          :key="item.path"
          :to="item.path"
          class="menu-item"
          :class="{ active: isActive(item) }"
        >
          <svg v-if="item.icon === 'overview'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="3" width="7" height="9" rx="1.5" />
            <rect x="14" y="3" width="7" height="5" rx="1.5" />
            <rect x="14" y="12" width="7" height="9" rx="1.5" />
            <rect x="3" y="16" width="7" height="5" rx="1.5" />
          </svg>
          <svg v-else-if="item.icon === 'kb'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <ellipse cx="12" cy="5" rx="9" ry="3" />
              <path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5" />
              <path d="M3 12c0 1.66 4 3 9 3s9-1.34 9-3" />
            </svg>
            <svg v-else-if="item.icon === 'users'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
              <circle cx="9" cy="7" r="4" />
              <path d="M22 21v-2a4 4 0 0 0-3-3.87" />
              <path d="M16 3.13a4 4 0 0 1 0 7.75" />
            </svg>
            <svg v-else-if="item.icon === 'ai'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <rect x="4" y="8" width="16" height="12" rx="2.5" />
              <path d="M12 8V4" />
              <circle cx="12" cy="3" r="1" />
              <circle cx="9" cy="13" r="1" />
              <circle cx="15" cy="13" r="1" />
              <path d="M9.5 17h5" />
            </svg>
            <svg v-else viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M4 21v-7" />
              <path d="M4 10V3" />
              <path d="M12 21v-9" />
              <path d="M12 8V3" />
              <path d="M20 21v-5" />
              <path d="M20 12V3" />
              <line x1="2" y1="14" x2="6" y2="14" />
              <line x1="10" y1="8" x2="14" y2="8" />
              <line x1="18" y1="16" x2="22" y2="16" />
            </svg>
            <span class="menu-text">{{ item.title }}</span>
          </router-link>
      </nav>

      <div class="side-foot">
        <button class="back-chat" title="返回对话" @click="openChat">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
          </svg>
          返回对话
        </button>
        <div class="side-user">
          <img v-if="currentUser?.avatar" class="user-avatar" :src="currentUser.avatar" alt="" />
          <span v-else class="user-avatar user-avatar-fallback" aria-hidden="true">{{ avatarChar }}</span>
          <div class="user-meta">
            <p class="user-name">{{ displayName }}</p>
            <p class="user-role">管理员</p>
          </div>
        </div>
      </div>
      </div>
    </aside>

    <div v-if="sideOpen" class="side-backdrop" @click="sideOpen = false"></div>

    <div class="adm-body">
      <header class="adm-topbar">
        <button class="icon-btn" title="切换侧边栏" aria-label="切换侧边栏" @click="toggleSide">
          <svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="4" width="18" height="16" rx="2.5" />
            <line x1="9.5" y1="4" x2="9.5" y2="20" />
          </svg>
        </button>
        <nav class="breadcrumb" aria-label="面包屑导航">
          <template v-for="(crumb, i) in breadcrumbs" :key="crumb.path">
            <span v-if="i > 0" class="crumb-sep" aria-hidden="true">/</span>
            <router-link
              v-if="i < breadcrumbs.length - 1"
              :to="crumb.path"
              class="crumb-link"
            >{{ crumb.label }}</router-link>
            <span v-else class="crumb-current" aria-current="page">{{ crumb.label }}</span>
          </template>
        </nav>
        <div class="topbar-actions">
          <button class="icon-btn" title="通知" aria-label="通知">
            <svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
              <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
            </svg>
            <span class="dot" aria-hidden="true"></span>
          </button>
          <button class="icon-btn" title="设置" aria-label="设置">
            <svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z" />
              <circle cx="12" cy="12" r="3" />
            </svg>
          </button>
          <img v-if="currentUser?.avatar" class="topbar-avatar" :src="currentUser.avatar" alt="" />
          <span v-else class="topbar-avatar topbar-avatar-fallback" aria-hidden="true">{{ avatarChar }}</span>
        </div>
      </header>

      <main class="adm-main">
        <div class="adm-content">
          <router-view v-slot="{ Component }">
            <Transition name="adm-fade" mode="out-in">
              <component :is="Component" />
            </Transition>
          </router-view>
        </div>
      </main>
    </div>
  </div>
</template>

<style scoped>
/* ===== 侧栏 ===== */
.adm-side {
  width: 244px;
  flex: none;
  background: #fff;
  border-right: 1px solid var(--adm-border);
  overflow: hidden;
  transition: width 0.25s ease, border-color 0.25s ease;
}

/* 桌面端折叠：宽度收起为 0，内容由固定宽度内层承载避免挤压重排 */
.adm-side.collapsed {
  width: 0;
  border-right-color: transparent;
}

.side-inner {
  width: 244px;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.side-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 20px 20px 14px;
}

/* 品牌光球：延续主站的渐变光球 + 轨道环 */
.brand-orb {
  position: relative;
  width: 24px;
  height: 24px;
  flex: none;
  border-radius: 50%;
  background: radial-gradient(circle at 35% 30%, #fff, #8fd3ff 55%, #4f7cff);
  box-shadow: 0 0 10px rgba(79, 124, 255, 0.55), inset 0 1px 2px rgba(255, 255, 255, 0.85);
}

.brand-orb::after {
  content: '';
  position: absolute;
  inset: -4px;
  border-radius: 50%;
  border: 1px solid rgba(143, 211, 255, 0.45);
  transform: rotate(-22deg) scaleY(0.62);
}

.brand-text {
  display: flex;
  align-items: baseline;
  gap: 6px;
  font-size: 16px;
  font-weight: 650;
  color: var(--adm-text);
  white-space: nowrap;
}

.brand-text small {
  font-size: 12px;
  font-weight: 400;
  color: var(--adm-text-3);
}

/* ===== 分组菜单 ===== */
.side-menu {
  flex: 1;
  overflow-y: auto;
  padding: 6px 0 8px;
}

.menu-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 2px 12px;
  padding: 10px 14px;
  border-radius: 10px;
  color: var(--adm-text-2);
  font-size: 14px;
  text-decoration: none;
  white-space: nowrap;
  transition: background 0.2s ease, color 0.2s ease;
}

.menu-item svg {
  flex: none;
}

.menu-item:hover {
  background: #f1f4f9;
  color: var(--adm-text);
}

.menu-item.active {
  background: linear-gradient(90deg, #eef2ff, rgba(238, 242, 255, 0.35));
  color: var(--adm-primary-deep);
  font-weight: 600;
}

/* 左侧 3px 紫色指示条 */
.menu-item.active::before {
  content: '';
  position: absolute;
  left: -12px;
  top: 8px;
  bottom: 8px;
  width: 3px;
  border-radius: 3px;
  background: linear-gradient(180deg, #818cf8, #6366f1);
}

/* ===== 侧栏底部 ===== */
.side-foot {
  padding: 12px 16px 16px;
  border-top: 1px solid var(--adm-border);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.back-chat {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: var(--adm-text-2);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.back-chat:hover {
  background: #f1f4f9;
  color: var(--adm-text);
}

.back-chat svg {
  flex: none;
}

.side-user {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.user-avatar {
  width: 36px;
  height: 36px;
  flex: none;
  border-radius: 50%;
  object-fit: cover;
}

.user-avatar-fallback {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--adm-primary-soft);
  color: var(--adm-primary-deep);
  font-size: 14px;
  font-weight: 600;
}

.user-meta {
  min-width: 0;
}

.user-name {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--adm-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-role {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--adm-text-3);
}

/* ===== 顶栏 ===== */
.adm-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.adm-topbar {
  height: 68px;
  flex: none;
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 0 24px;
  background: rgba(255, 255, 255, 0.72);
  backdrop-filter: blur(12px) saturate(150%);
  -webkit-backdrop-filter: blur(12px) saturate(150%);
  border-bottom: 1px solid var(--adm-border);
}

/* ===== 面包屑导航 ===== */
.breadcrumb {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  font-size: 14px;
  white-space: nowrap;
  overflow: hidden;
}

.crumb-link,
.crumb-current {
  overflow: hidden;
  text-overflow: ellipsis;
}

.crumb-link {
  color: var(--adm-text-2);
  text-decoration: none;
  transition: color 0.2s ease;
}

.crumb-link:hover {
  color: var(--adm-primary-deep);
}

.crumb-sep {
  flex: none;
  font-size: 12px;
  color: var(--adm-text-3);
}

.crumb-current {
  color: var(--adm-text);
  font-weight: 600;
}

.topbar-actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 8px;
}

.icon-btn {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: var(--adm-text-2);
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.icon-btn:hover {
  background: var(--adm-bg);
  color: var(--adm-text);
}

.icon-btn .dot {
  position: absolute;
  top: 8px;
  right: 8px;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--adm-red);
  box-shadow: 0 0 0 2px #fff;
}

.topbar-avatar {
  width: 34px;
  height: 34px;
  flex: none;
  border-radius: 50%;
  object-fit: cover;
  box-shadow: 0 0 0 1px var(--adm-border);
}

.topbar-avatar-fallback {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--adm-primary-soft);
  color: var(--adm-primary-deep);
  font-size: 13px;
  font-weight: 600;
}

/* ===== 内容区 ===== */
.adm-main {
  flex: 1;
  overflow-y: auto;
}

.adm-content {
  padding: 26px 28px 44px;
}

/* ===== 窄屏抽屉 ===== */
.side-backdrop {
  position: fixed;
  inset: 0;
  z-index: 55;
  background: rgba(15, 23, 42, 0.32);
}

@media (max-width: 900px) {
  /* 窄屏：侧栏为固定定位抽屉，折叠态不生效，由抽屉开关控制 */
  .adm-side {
    position: fixed;
    inset: 0 auto 0 0;
    z-index: 60;
    width: 244px;
    transform: translateX(-105%);
    transition: transform 0.22s ease;
    box-shadow: 0 12px 40px rgba(15, 23, 42, 0.18);
  }

  .adm-side.open {
    transform: none;
  }

  .adm-side.collapsed {
    width: 244px;
    border-right-color: var(--adm-border);
  }

  .adm-content {
    padding: 20px 16px 36px;
  }
}
</style>
