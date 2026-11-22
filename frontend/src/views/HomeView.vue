<script setup lang="ts">
/**
 * 首页占位视图：展示登录用户信息与「聊天功能开发中」占位
 */
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { logout } from '@/api/auth'
import { getUser } from '@/auth/session'

const router = useRouter()
const user = getUser()
const username = computed(() => user?.username ?? '未知用户')
const avatar = computed(() => user?.avatar ?? '')

const loggingOut = ref(false)

async function handleLogout() {
  if (loggingOut.value) return
  loggingOut.value = true
  try {
    await logout()
    router.replace({ name: 'login' })
  } catch {
    // 登出接口失败时仍清除本地登录态并回登录页，保证用户可退出
    loggingOut.value = false
  }
}
</script>

<template>
  <div class="home">
    <header class="home-header">
      <span class="brand">灵枢</span>
      <div class="user-area">
        <img v-if="avatar" class="avatar" :src="avatar" alt="头像" />
        <span v-else class="avatar avatar-fallback">{{ username.slice(0, 1) }}</span>
        <span class="username">{{ username }}</span>
        <button class="logout-btn" :disabled="loggingOut" @click="handleLogout">
          {{ loggingOut ? '退出中…' : '退出登录' }}
        </button>
      </div>
    </header>
    <main class="home-body">
      <div class="placeholder">
        <h1>聊天功能开发中</h1>
        <p>登录链路已就绪，聊天界面即将到来。</p>
      </div>
    </main>
  </div>
</template>

<style scoped>
.home {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background: #f7f8fa;
}

.home-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  height: 56px;
  background: #fff;
  border-bottom: 1px solid #e5e7eb;
}

.brand {
  font-size: 20px;
  font-weight: 600;
  color: #1f2329;
}

.user-area {
  display: flex;
  align-items: center;
  gap: 10px;
}

.avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  object-fit: cover;
}

.avatar-fallback {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #4d6bfe;
  color: #fff;
  font-size: 14px;
}

.username {
  color: #1f2329;
  font-size: 14px;
}

.logout-btn {
  padding: 6px 14px;
  border: 1px solid #dcdfe6;
  border-radius: 6px;
  background: #fff;
  color: #4e5969;
  font-size: 13px;
  cursor: pointer;
  transition: border-color 0.2s, color 0.2s;
}

.logout-btn:hover {
  border-color: #4d6bfe;
  color: #4d6bfe;
}

.logout-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.home-body {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.placeholder {
  text-align: center;
  color: #6b7280;
}

.placeholder h1 {
  font-size: 22px;
  color: #1f2329;
  margin-bottom: 8px;
}
</style>
