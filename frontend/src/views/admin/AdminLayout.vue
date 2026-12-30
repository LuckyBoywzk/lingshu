<script setup lang="ts">
/**
 * 管理后台布局：白色侧栏（244px，可由顶栏按钮折叠/展开）+ 68px 毛玻璃顶栏
 * （折叠按钮 + 面包屑导航）+ #F5F7FB 卡片式内容区。卡片骨架与设计令牌见
 * admin.css，页面内容通过嵌套路由的 <router-view> 渲染；窄屏（<900px）
 * 侧栏隐藏为抽屉，由顶栏同一按钮唤起。
 */
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { currentUser } from '@/auth/session'
import { logout } from '@/api/auth'
import { showToast } from '@/utils/toast'
import logoUrl from '@/assets/logo.svg'
import './admin.css'

const route = useRoute()
const router = useRouter()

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

interface MenuChild {
  path: string
  title: string
}

interface MenuItem {
  path: string
  title: string
  icon: 'overview' | 'kb' | 'users' | 'ai' | 'system' | 'term' | 'intent'
  /** 分组辅助说明小字：渲染在该菜单项上方，用于功能区域划分 */
  caption?: string
  children?: MenuChild[]
}

/** 菜单图标内联路径（stroke 等属性在模板统一声明） */
const ICONS: Record<MenuItem['icon'], string> = {
  overview:
      '<rect x="3" y="3" width="7" height="9" rx="1.5" /><rect x="14" y="3" width="7" height="5" rx="1.5" /><rect x="14" y="12" width="7" height="9" rx="1.5" /><rect x="3" y="16" width="7" height="5" rx="1.5" />',
  kb: '<ellipse cx="12" cy="5" rx="9" ry="3" /><path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5" /><path d="M3 12c0 1.66 4 3 9 3s9-1.34 9-3" />',
  users:
      '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" /><circle cx="9" cy="7" r="4" /><path d="M22 21v-2a4 4 0 0 0-3-3.87" /><path d="M16 3.13a4 4 0 0 1 0 7.75" />',
  ai: '<rect x="4" y="8" width="16" height="12" rx="2.5" /><path d="M12 8V4" /><circle cx="12" cy="3" r="1" /><circle cx="9" cy="13" r="1" /><circle cx="15" cy="13" r="1" /><path d="M9.5 17h5" />',
  term:
      '<path d="M2 3h6a4 4 0 0 1 4 4v14a3 3 0 0 0-3-3H2z" /><path d="M22 3h-6a4 4 0 0 0-4 4v14a3 3 0 0 1 3-3h7z" /><path d="M6 8h2" /><path d="M16 8h2" />',
  intent:
      '<rect x="9" y="2.5" width="6" height="5" rx="1.5" /><rect x="2.5" y="16.5" width="6" height="5" rx="1.5" /><rect x="15.5" y="16.5" width="6" height="5" rx="1.5" /><path d="M12 7.5V11" /><path d="M5.5 16.5V14a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v2.5" /><path d="M12 11v3" />',
  system:
      '<path d="M4 21v-7" /><path d="M4 10V3" /><path d="M12 21v-9" /><path d="M12 8V3" /><path d="M20 21v-5" /><path d="M20 12V3" /><line x1="2" y1="14" x2="6" y2="14" /><line x1="10" y1="8" x2="14" y2="8" /><line x1="18" y1="16" x2="22" y2="16" />',
}

/**
 * 一级菜单：概览 / AI 管理 / 意图管理（含二级）/ 知识库 / 术语字典 / 用户管理（含二级）/ 系统管理
 * caption 为分组说明小字：工作台（概览）、AI 能力（意图管理与知识库）、平台管理（用户与系统）
 */
const menu: MenuItem[] = [
  { path: '/admin', title: '概览', icon: 'overview', caption: '工作台' },
  { path: '/admin/ai', title: 'AI 管理', icon: 'ai', caption: 'AI 能力' },
  {
    path: '/admin/intent',
    title: '意图管理',
    icon: 'intent',
    children: [
      { path: '/admin/intent/node', title: '意图节点' },
      { path: '/admin/intent/list', title: '意图列表' },
    ],
  },
  { path: '/admin/kb', title: '知识库', icon: 'kb' },
  { path: '/admin/ai/term-dict', title: '术语字典', icon: 'term' },
  {
    path: '/admin/users',
    title: '用户管理',
    icon: 'users',
    caption: '平台管理',
    children: [
      { path: '/admin/users', title: '用户列表' },
      { path: '/admin/users/role', title: '角色权限' },
    ],
  },
  { path: '/admin/system', title: '系统管理', icon: 'system' },
]

/** 手风琴：当前展开的父级菜单路径（同时最多一个，null 为全部收起） */
const expandedPath = ref<string | null>(null)

/** 展开/收起某个带二级菜单的父项 */
function toggleExpand(item: MenuItem): void {
  expandedPath.value = expandedPath.value === item.path ? null : item.path
}

/** 折叠态二级菜单浮层：hover 父项时在侧栏右侧弹出（fixed 定位，视口防溢出） */
const flyout = ref<{ item: MenuItem; top: number; left: number } | null>(null)
const flyoutEl = ref<HTMLElement | null>(null)
let flyoutTimer: number | undefined

function showFlyout(item: MenuItem, e: MouseEvent): void {
  if (!sideCollapsed.value || !item.children) return
  clearTimeout(flyoutTimer)
  const rect = (e.currentTarget as HTMLElement).getBoundingClientRect()
  flyout.value = { item, top: Math.max(8, rect.top - 6), left: rect.right + 8 }
  void nextTick(() => {
    const el = flyoutEl.value
    if (!el || !flyout.value) return
    const maxTop = window.innerHeight - el.offsetHeight - 8
    if (flyout.value.top > maxTop) {
      flyout.value = { ...flyout.value, top: Math.max(8, maxTop) }
    }
  })
}

/** 离开父项后延迟收起，留出移入浮层的时间 */
function scheduleHideFlyout(): void {
  clearTimeout(flyoutTimer)
  flyoutTimer = window.setTimeout(() => {
    flyout.value = null
  }, 120)
}

function keepFlyout(): void {
  clearTimeout(flyoutTimer)
}

/** 展开态不显示浮层 */
watch(sideCollapsed, (v) => {
  if (!v) flyout.value = null
})

/** 当前菜单项是否选中：概览为 /admin 根路径；其余按前缀匹配，且有多条前缀命中时仅最长的那条高亮（如 /admin/ai/term-dict 不应连带 AI 管理高亮） */
function isActive(item: MenuItem): boolean {
  if (item.path === '/admin') return route.path === '/admin'
  if (!route.path.startsWith(item.path)) return false
  const hasLongerMatch = menu.some(
      (m) => m.path !== '/admin' && m.path !== item.path
          && m.path.length > item.path.length && route.path.startsWith(m.path),
  )
  return !hasLongerMatch
}

/**
 * 面包屑层级：随路由实时推导（computed 依赖 route，跳转即刷新）。
 * 结构：控制台（根）→ 一级菜单 → 上级路由链（由 meta.parent 命名路由逐级推导）→ 当前页。
 * 末级为当前页不可点，其余层级均可点击跳转。
 */
const breadcrumbs = computed(() => {
  const items: { label: string; path: string }[] = [{ label: '控制台', path: '/admin' }]
  if (route.path === '/admin') return items

  // 一级菜单层级
  const current = menu.find((m) => m.path !== '/admin' && route.path.startsWith(m.path))
  if (current) items.push({ label: current.title, path: current.path })

  // 上级路由链：从当前路由的 meta.parent 命名路由向上逐级解析，
  // 与末级同名的层级不重复追加（父路由 name 在 router 配置中声明）
  let parentName = typeof route.meta?.parent === 'string' ? route.meta.parent : ''
  while (parentName) {
    const resolved = router.resolve({ name: parentName, params: route.params })
    const title = typeof resolved.meta?.title === 'string' ? resolved.meta.title : ''
    const lastLabel = items[items.length - 1]?.label ?? ''
    if (title && title !== lastLabel) items.push({ label: title, path: resolved.path })
    parentName = typeof resolved.meta?.parent === 'string' ? resolved.meta.parent : ''
  }

  // 当前页层级：路由 meta.title 与末级同名时不重复追加
  const pageTitle = typeof route.meta?.title === 'string' ? route.meta.title : ''
  const lastLabel = items[items.length - 1]?.label ?? ''
  if (pageTitle && pageTitle !== lastLabel) {
    items.push({ label: pageTitle, path: route.path })
  }
  return items
})

/** 路由切换后：收起窄屏抽屉，并让当前路由所在分组保持展开（手风琴跟随路由） */
watch(
    () => route.path,
    (p) => {
      sideOpen.value = false
      flyout.value = null
      const parent = menu.find((m) => m.children && m.path !== '/admin' && p.startsWith(m.path))
      expandedPath.value = parent ? parent.path : null
    },
    { immediate: true },
)

/** 对话首页在新标签页打开，不离开管理后台 */
function openChat(): void {
  window.open('/', '_blank')
}

const displayName = computed(() => currentUser.value?.username ?? '未登录')
const avatarChar = computed(() => displayName.value.slice(0, 1).toUpperCase())

/** 用户卡片悬浮菜单：个人设置入口（功能规划中） */
function handleProfile(): void {
  showToast('个人设置功能开发中')
}

/** 退出登录：调用后端登出接口并回到对话首页 */
async function handleLogout(): Promise<void> {
  try {
    await logout()
    showToast('已退出登录')
  } catch {
    // 登出接口失败也清理本地登录态，避免卡在后台
    showToast('退出登录失败，已返回首页', 'error')
  } finally {
    void router.push('/')
  }
}
</script>

<template>
  <div class="adm-shell">
    <aside class="adm-side" :class="{ open: sideOpen, collapsed: sideCollapsed }">
      <div class="side-inner">
        <div class="side-brand">
          <img class="brand-logo" :src="logoUrl" alt="" />
          <span class="brand-text">灵枢<small>管理后台</small></span>
        </div>

        <nav class="side-menu">
          <template v-for="item in menu" :key="item.path">
            <!-- 分组说明小字：弱化中性色，标识下方菜单项的功能范畴 -->
            <p v-if="item.caption" class="menu-caption">{{ item.caption }}</p>
            <!-- 带二级菜单的父项（手风琴，同时最多展开一个；折叠态 hover 弹出浮层） -->
            <div
                v-if="item.children"
                class="menu-group"
                :class="{ open: expandedPath === item.path }"
                @mouseenter="showFlyout(item, $event)"
                @mouseleave="scheduleHideFlyout"
            >
              <button
                  type="button"
                  class="menu-item menu-parent"
                  :class="{ active: isActive(item) }"
                  @click="toggleExpand(item)"
              >
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" v-html="ICONS[item.icon]"></svg>
                <span class="menu-text">{{ item.title }}</span>
                <svg class="menu-chevron" viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="m6 9 6 6 6-6" />
                </svg>
              </button>
              <div class="menu-sub">
                <div class="menu-sub-inner">
                  <router-link
                      v-for="child in item.children"
                      :key="child.path"
                      :to="child.path"
                      class="menu-sub-item"
                      :class="{ active: route.path === child.path }"
                  >{{ child.title }}</router-link>
                </div>
              </div>
            </div>
            <!-- 单页菜单项 -->
            <router-link
                v-else
                :to="item.path"
                class="menu-item"
                :class="{ active: isActive(item) }"
            >
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" v-html="ICONS[item.icon]"></svg>
              <span class="menu-text">{{ item.title }}</span>
            </router-link>
          </template>
        </nav>

        <div class="side-foot">
          <button class="back-chat" @click="openChat">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
            </svg>
            <span class="menu-text">返回对话</span>
          </button>
          <div class="user-card">
            <div class="side-user">
              <img v-if="currentUser?.avatar" class="user-avatar" :src="currentUser.avatar" alt="" />
              <span v-else class="user-avatar user-avatar-fallback" aria-hidden="true">{{ avatarChar }}</span>
              <div class="user-meta">
                <p class="user-name">{{ displayName }}</p>
                <p class="user-role">管理员</p>
              </div>
            </div>
            <!-- 悬浮菜单：唯一身份入口，悬停/聚焦展示个人设置与退出登录 -->
            <div class="user-pop" role="menu" aria-label="用户菜单">
              <button class="user-pop-item" type="button" role="menuitem" @click="handleProfile">
                <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <circle cx="12" cy="8" r="4" />
                  <path d="M5 21c0-3.9 3.1-7 7-7s7 3.1 7 7" />
                </svg>
                个人设置
              </button>
              <button class="user-pop-item user-pop-danger" type="button" role="menuitem" @click="handleLogout">
                <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
                  <polyline points="16 17 21 12 16 7" />
                  <line x1="21" y1="12" x2="9" y2="12" />
                </svg>
                退出登录
              </button>
            </div>
          </div>
        </div>
      </div>
    </aside>

    <div v-if="sideOpen" class="side-backdrop" @click="sideOpen = false"></div>

    <!-- 折叠态二级菜单浮层（fixed 定位，脱离侧栏滚动容器避免裁切） -->
    <div
        v-if="flyout && flyout.item.children"
        ref="flyoutEl"
        class="menu-flyout"
        :style="{ top: flyout.top + 'px', left: flyout.left + 'px' }"
        @mouseenter="keepFlyout"
        @mouseleave="scheduleHideFlyout"
    >
      <p class="menu-flyout-title">{{ flyout.item.title }}</p>
      <router-link
          v-for="child in flyout.item.children"
          :key="child.path"
          :to="child.path"
          class="menu-flyout-item"
          :class="{ active: route.path === child.path }"
      >{{ child.title }}</router-link>
    </div>

    <div class="adm-body">
      <header class="adm-topbar">
        <button
            class="sidebar-toggle"
            :class="{ collapsed: sideCollapsed }"
            :title="sideCollapsed ? '展开侧边栏' : '收起侧边栏'"
            aria-label="切换侧边栏"
            @click="toggleSide"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="3" width="18" height="18" rx="2.5" />
            <path d="M9 3v18" />
            <path class="toggle-arrow" d="M16 15l-3-3 3-3" />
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
          <button class="global-search" type="button" title="全局搜索" @click="showToast('全局快捷搜索开发中')">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            <span class="gs-text">搜索</span>
            <kbd class="gs-kbd" aria-hidden="true">⌘K</kbd>
          </button>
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
        </div>
      </header>

      <main class="adm-main">
        <div class="adm-content">
          <router-view v-slot="{ Component }">
            <Transition name="adm-fade" mode="out-in">
              <!-- 按路由路径 key：占位页（概览/用户列表等）复用同一组件，
                   不加 key 时同组件路由切换会被原地复用导致入场动画不触发 -->
              <component :is="Component" :key="route.path" />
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
  transition: width 0.28s cubic-bezier(0.4, 0, 0.2, 1), border-color 0.28s ease;
}

/* 桌面端折叠：72px 图标栏（非 0 宽），文字隐藏、图标居中 */
.adm-side.collapsed {
  width: 72px;
}

@media (min-width: 901px) {
  /* 折叠态允许用户悬浮菜单溢出到侧栏右侧，不被栏宽裁切 */
  .adm-side.collapsed {
    overflow: visible;
  }

  /* 文字平滑收起：max-width + opacity 过渡（不用 display:none，避免位置跳动）。
     不压 line-height：行高瞬间归零会让文字字形垂直压叠成一条线，
     各元素行高已固定且不高于图标/光球高度，折叠前后高度恒定。
     opacity 加快到 0.12s：折叠时文字在宽度收拢前期即淡出，避免字形被裁切产生残字闪烁 */
  .adm-side.collapsed .brand-text,
  .adm-side.collapsed .menu-text,
  .adm-side.collapsed .user-meta {
    max-width: 0;
    opacity: 0;
    /* 折叠方向（本规则为目标态）：文字快速淡出 */
    transition: max-width 0.28s cubic-bezier(0.4, 0, 0.2, 1), opacity 0.12s ease;
  }

  /* Logo 光球居中：24px 内边距 + 24px 光球 = 72px 栏宽内恰好居中 */
  .adm-side.collapsed .side-brand {
    padding-left: 24px;
    padding-right: 24px;
  }

  /* 菜单项收窄为 44px 图标钮：左右 14px 外边距水平居中（44 + 28 = 72），
     左内边距 13px 使 18px 图标恰好居中（(44-18)/2 = 13） */
  .adm-side.collapsed .menu-item {
    width: 44px;
    margin: 2px 14px;
    padding: 10px 13px;
    gap: 0;
  }

  .adm-side.collapsed .menu-chevron {
    display: none;
  }

  /* 折叠态不展示内联二级菜单 */
  .adm-side.collapsed .menu-sub {
    display: none;
  }

  /* 折叠态隐藏分组说明小字：高度与内边距过渡到 0，菜单项平滑上移无跳动 */
  .adm-side.collapsed .menu-caption {
    height: 0;
    padding-top: 0;
    padding-bottom: 0;
    opacity: 0;
  }

  /* 折叠态：左侧竖条隐藏，改为图标底部 16x2 圆角短横线 */
  .adm-side.collapsed .menu-item.active::before {
    display: none;
  }

  .adm-side.collapsed .menu-item.active::after {
    content: '';
    position: absolute;
    left: 50%;
    bottom: 4px;
    width: 16px;
    height: 2px;
    border-radius: 2px;
    transform: translateX(-50%);
    background: linear-gradient(90deg, #818cf8, #6366f1);
  }

  /* 用户卡片：头像居中（16 + 2 = 18 = (72-36)/2）；垂直保留 -6px 负 margin
     抵消 6px 内边距，折叠前后卡片外部高度恒为头像的 36px 不变 */
  .adm-side.collapsed .side-user {
    margin: -6px 2px;
    padding: 6px 0;
  }

  /* 折叠态用户悬浮菜单：贴侧栏右侧弹出 */
  .adm-side.collapsed .user-pop {
    left: calc(100% + 10px);
    right: auto;
    bottom: 0;
    width: 150px;
    transform: translateX(-6px);
  }

  .adm-side.collapsed .user-card:hover .user-pop,
  .adm-side.collapsed .user-card:focus-within .user-pop {
    transform: none;
  }
}

.side-inner {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.side-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 20px 20px 14px;
  transition: padding 0.28s cubic-bezier(0.4, 0, 0.2, 1);
}

/* 品牌 logo：24px 与折叠态居中规则联动（24px 图 + 24px 左右内边距 = 72px 栏宽） */
.brand-logo {
  width: 24px;
  height: 24px;
  flex: none;
}

.brand-text {
  display: flex;
  align-items: baseline;
  gap: 6px;
  font-size: 16px;
  /* 与 24px 光球等高：折叠态文字盒子不改变品牌区高度 */
  line-height: 24px;
  font-weight: 650;
  color: var(--adm-text);
  white-space: nowrap;
  max-width: 200px;
  overflow: hidden;
  /* 展开方向（本规则为目标态）：opacity 延迟 0.12s，等容器宽度打开后再淡入，避免文字在窄容器中闪现残字 */
  transition: max-width 0.28s cubic-bezier(0.4, 0, 0.2, 1), opacity 0.16s ease 0.12s;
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
  /* 折叠态 44px 菜单钮 + 28px 边距恰好占满 72px 栏宽，border-box 下内容区差 1px，
     显式隐藏横向滚动避免底部出现水平滚动条 */
  overflow-x: hidden;
  padding: 6px 0 8px;
}

.menu-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  width: calc(100% - 24px);
  margin: 2px 12px;
  padding: 10px 14px;
  border-radius: 10px;
  color: var(--adm-text-2);
  font-size: 14px;
  text-decoration: none;
  white-space: nowrap;
  transition:
      background 0.2s ease,
      color 0.2s ease,
      width 0.28s cubic-bezier(0.4, 0, 0.2, 1),
      margin 0.28s cubic-bezier(0.4, 0, 0.2, 1),
      padding 0.28s cubic-bezier(0.4, 0, 0.2, 1),
      gap 0.28s cubic-bezier(0.4, 0, 0.2, 1);
}

/* 分组说明小字：弱化中性色，仅占文字宽度，不参与折叠动画（折叠态整体隐藏）。
   全局为 border-box：height 30px = 上内边距 12 + 行高 14 + 下内边距 4 */
.menu-caption {
  margin: 0;
  box-sizing: border-box;
  height: 30px;
  padding: 12px 26px 4px;
  font-size: 11px;
  line-height: 14px;
  letter-spacing: 0.08em;
  color: var(--adm-text-3);
  white-space: nowrap;
  overflow: hidden;
  user-select: none;
  /* 高度与内边距随折叠平滑收拢（替代 display:none，消除菜单项瞬间跳动的闪烁） */
  transition:
      height 0.28s cubic-bezier(0.4, 0, 0.2, 1),
      padding 0.28s cubic-bezier(0.4, 0, 0.2, 1),
      opacity 0.12s ease;
}

/* 父级菜单是 button 元素，重置默认样式以复用 .menu-item 外观 */
button.menu-item {
  border: none;
  background: transparent;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}

.menu-item svg {
  flex: none;
}

/* 菜单文字：折叠时随容器一起平滑收起（nowrap 防止 max-width:0 时逐字竖排换行撑高按钮）；
   line-height 与图标等高，折叠态 line-height:0 不再改变按钮高度 */
.menu-text {
  max-width: 160px;
  overflow: hidden;
  white-space: nowrap;
  line-height: 18px;
  /* 展开方向（本规则为目标态）：opacity 延迟 0.12s，等容器宽度打开后再淡入，避免文字在窄容器中闪现残字 */
  transition: max-width 0.28s cubic-bezier(0.4, 0, 0.2, 1), opacity 0.16s ease 0.12s;
}

/* 返回对话按钮图标为 16px，文字行高同步收窄保持按钮高度恒定 */
.back-chat .menu-text {
  line-height: 16px;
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

/* 选中指示：菜单项内部左缘的紫色小圆角亮条 */
.menu-item.active::before {
  content: '';
  position: absolute;
  left: 0;
  top: 8px;
  bottom: 8px;
  width: 4px;
  border-radius: 4px;
  background: var(--adm-primary);
}

/* ===== 二级菜单（手风琴，grid-template-rows 平滑展开） ===== */
.menu-chevron {
  flex: none;
  margin-left: auto;
  color: var(--adm-text-3);
  transition: transform 0.22s ease;
}

.menu-group.open > .menu-item .menu-chevron {
  transform: rotate(180deg);
}

.menu-sub {
  display: grid;
  grid-template-rows: 0fr;
  transition: grid-template-rows 0.26s cubic-bezier(0.4, 0, 0.2, 1);
}

.menu-group.open > .menu-sub {
  grid-template-rows: 1fr;
}

/* 容器不带上下 padding：0fr 收起时高度才能真正归零，否则 border-left
   会残留一截短线；首尾留白改由子项 margin 提供 */
.menu-sub-inner {
  min-height: 0;
  overflow: hidden;
  margin-left: 34px;
  border-left: 1px solid var(--adm-border);
}

.menu-sub-item:first-child {
  margin-top: 4px;
}

.menu-sub-item:last-child {
  margin-bottom: 8px;
}

.menu-sub-item {
  display: flex;
  align-items: center;
  margin: 2px 12px 2px 8px;
  padding: 8px 12px;
  border-radius: 8px;
  font-size: 13px;
  color: var(--adm-text-3);
  text-decoration: none;
  white-space: nowrap;
  transition: background 0.2s ease, color 0.2s ease;
}

.menu-sub-item:hover {
  background: #f1f4f9;
  color: var(--adm-text);
}

.menu-sub-item.active {
  background: var(--adm-primary-soft);
  color: var(--adm-primary-deep);
  font-weight: 600;
}

/* ===== 折叠态二级菜单浮层 ===== */
.menu-flyout {
  position: fixed;
  z-index: 80;
  width: 170px;
  padding: 6px;
  background: #fff;
  border: 1px solid var(--adm-border);
  border-radius: 12px;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.07), 0 16px 34px rgba(79, 70, 229, 0.1);
}

.menu-flyout-title {
  margin: 0;
  padding: 6px 8px 8px;
  border-bottom: 1px solid #f1f5f9;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1px;
  color: var(--adm-text-3);
}

.menu-flyout-item {
  display: flex;
  align-items: center;
  margin-top: 2px;
  padding: 8px 10px;
  border-radius: 8px;
  font-size: 13px;
  color: var(--adm-text-2);
  text-decoration: none;
  transition: background 0.15s ease, color 0.15s ease;
}

.menu-flyout-item:hover {
  background: var(--adm-primary-soft);
  color: var(--adm-primary-deep);
}

.menu-flyout-item.active {
  background: var(--adm-primary-soft);
  color: var(--adm-primary-deep);
  font-weight: 600;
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
  padding: 6px 8px;
  margin: -6px -8px;
  border-radius: 10px;
  cursor: pointer;
  transition:
      background 0.2s ease,
      margin 0.28s cubic-bezier(0.4, 0, 0.2, 1),
      padding 0.28s cubic-bezier(0.4, 0, 0.2, 1);
}

.user-card:hover .side-user {
  background: #f1f4f9;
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
  max-width: 200px;
  overflow: hidden;
  white-space: nowrap;
  /* 展开方向（本规则为目标态）：opacity 延迟 0.12s，等容器宽度打开后再淡入，避免文字在窄容器中闪现残字 */
  transition: max-width 0.28s cubic-bezier(0.4, 0, 0.2, 1), opacity 0.16s ease 0.12s;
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

/* ===== 侧栏折叠按钮：面板 + 分隔线 + 箭头（折叠时箭头翻转） ===== */
.sidebar-toggle {
  width: 36px;
  height: 36px;
  padding: 0;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: #475569;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background 0.18s ease, color 0.18s ease, transform 0.12s ease;
}

.sidebar-toggle:hover {
  background: #eef2ff;
  color: #4f46e5;
}

.sidebar-toggle:active {
  transform: scale(0.94);
}

.sidebar-toggle svg {
  display: block;
  width: 20px;
  height: 20px;
}

.toggle-arrow {
  transform-origin: 14.5px 12px;
  transition: transform 0.2s ease;
}

/* 侧边栏折叠时箭头翻转 */
.sidebar-toggle.collapsed .toggle-arrow {
  transform: rotate(180deg);
}

/* ===== 全局快捷搜索 ===== */
.global-search {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 36px;
  padding: 0 6px 0 12px;
  border: 1px solid var(--adm-border);
  border-radius: 10px;
  background: var(--adm-bg);
  color: var(--adm-text-3);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: border-color 0.2s ease, background 0.2s ease, color 0.2s ease, box-shadow 0.2s ease;
}

.global-search:hover {
  border-color: #c7d2fe;
  background: #fff;
  color: var(--adm-text-2);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.08);
}

.gs-text {
  color: var(--adm-text-3);
}

.gs-kbd {
  padding: 2px 6px;
  border: 1px solid var(--adm-border);
  border-radius: 6px;
  background: #fff;
  font-family: inherit;
  font-size: 11px;
  color: var(--adm-text-3);
}

/* ===== 用户卡片（唯一身份入口）+ 悬浮菜单 ===== */
.user-card {
  position: relative;
}

.user-pop {
  position: absolute;
  left: 0;
  right: 0;
  bottom: calc(100% + 8px);
  z-index: 40;
  padding: 6px;
  background: #fff;
  border: 1px solid var(--adm-border);
  border-radius: 12px;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.07), 0 16px 34px rgba(79, 70, 229, 0.1);
  opacity: 0;
  visibility: hidden;
  transform: translateY(6px);
  transition: opacity 0.16s ease, transform 0.16s ease, visibility 0.16s;
}

.user-card:hover .user-pop,
.user-card:focus-within .user-pop {
  opacity: 1;
  visibility: visible;
  transform: none;
}

.user-pop-item {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--adm-text-2);
  font-family: inherit;
  font-size: 13px;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}

.user-pop-item:hover {
  background: var(--adm-primary-soft);
  color: var(--adm-primary-deep);
}

.user-pop-danger:hover {
  background: #fef2f2;
  color: #dc2626;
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
