<script setup lang="ts">
/**
 * 登录弹窗：全局唯一，显隐由 auth/loginModal 的开关状态驱动
 *
 * 半透明遮罩对下方页面应用 backdrop-filter 高斯模糊，突出弹窗层级；
 * 支持 ✕ 按钮、点击遮罩、ESC 三种关闭方式，关闭后模糊随弹窗卸载同步消失；
 * 登录成功后写入全局登录态（session 模块），各组件监听 currentUser
 * 自行刷新数据，本组件只负责关闭弹窗
 */
import { onBeforeUnmount, reactive, ref, watch } from 'vue'
import { login } from '@/api/auth'
import { ApiError } from '@/api/request'
import { closeLoginModal, loginModalVisible } from '@/auth/loginModal'

const form = reactive({
  username: '',
  password: '',
})

const loading = ref(false)
const errorMsg = ref('')

/** 关闭弹窗：请求进行中不允许关闭，避免状态错乱 */
function close(): void {
  if (loading.value) return
  closeLoginModal()
}

function onEsc(e: KeyboardEvent): void {
  if (e.key === 'Escape') close()
}

/** 每次打开重置表单；关闭时移除 ESC 监听 */
watch(loginModalVisible, (open) => {
  if (open) {
    form.username = ''
    form.password = ''
    errorMsg.value = ''
    document.addEventListener('keydown', onEsc)
  } else {
    document.removeEventListener('keydown', onEsc)
  }
})

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})

async function handleLogin(): Promise<void> {
  // 必填校验：任一为空阻止提交并提示
  if (!form.username.trim()) {
    errorMsg.value = '请输入用户名'
    return
  }
  if (!form.password) {
    errorMsg.value = '请输入密码'
    return
  }
  if (loading.value) return

  loading.value = true
  errorMsg.value = ''
  try {
    await login(form.username.trim(), form.password)
    closeLoginModal()
  } catch (err) {
    // 登录失败：展示后端透出的错误消息，弹窗保持打开
    errorMsg.value = err instanceof ApiError ? err.message : '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="login-modal">
      <div v-if="loginModalVisible" class="login-modal-overlay" @click.self="close">
        <div class="login-modal" role="dialog" aria-modal="true" aria-label="登录">
          <button class="modal-close" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h1 class="brand">灵枢</h1>
          <p class="subtitle">登录以开始对话</p>

          <form class="login-form" @submit.prevent="handleLogin">
            <div class="form-item">
              <label for="modal-username">用户名</label>
              <input
                id="modal-username"
                v-model="form.username"
                type="text"
                name="username"
                autocomplete="username"
                placeholder="请输入用户名"
              />
            </div>

            <div class="form-item">
              <label for="modal-password">密码</label>
              <input
                id="modal-password"
                v-model="form.password"
                type="password"
                name="password"
                autocomplete="current-password"
                placeholder="请输入密码"
              />
            </div>

            <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>

            <button class="submit-btn" type="submit" :disabled="loading">
              {{ loading ? '登录中…' : '登 录' }}
            </button>
          </form>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
/* 遮罩：压暗 + 高斯模糊下方页面，弹窗关闭后随元素卸载同步消失 */
.login-modal-overlay {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(17, 20, 28, 0.35);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
}

.login-modal {
  position: relative;
  width: 360px;
  padding: 48px 40px;
  background: #fff;
  border: 1px solid var(--color-border, #e5e7eb);
  border-radius: 12px;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.18);
}

.modal-close {
  position: absolute;
  top: 12px;
  right: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: #86909c;
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.modal-close:hover {
  background: #f2f3f5;
  color: #1f2329;
}

.brand {
  font-size: 28px;
  font-weight: 600;
  text-align: center;
  letter-spacing: 4px;
  color: var(--color-text, #1f2329);
}

.subtitle {
  margin: 8px 0 32px;
  text-align: center;
  font-size: 14px;
  color: var(--color-text-secondary, #86909c);
}

.form-item {
  margin-bottom: 20px;
}

.form-item label {
  display: block;
  margin-bottom: 6px;
  font-size: 13px;
  color: var(--color-text, #1f2329);
}

.form-item input {
  width: 100%;
  height: 42px;
  padding: 0 12px;
  box-sizing: border-box;
  border: 1px solid #dcdfe6;
  border-radius: 8px;
  font-size: 14px;
  color: var(--color-text, #1f2329);
  outline: none;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.form-item input:focus {
  border-color: var(--color-accent, #4d6bfe);
  box-shadow: 0 0 0 2px rgba(77, 107, 254, 0.12);
}

.form-item input::placeholder {
  color: #a8abb2;
}

.error-msg {
  margin: -4px 0 12px;
  font-size: 13px;
  color: #e5484d;
}

.submit-btn {
  width: 100%;
  height: 42px;
  border: none;
  border-radius: 8px;
  background: var(--color-accent, #4d6bfe);
  color: #fff;
  font-size: 15px;
  cursor: pointer;
  transition: background-color 0.2s;
}

.submit-btn:hover:not(:disabled) {
  background: #3d5bf5;
}

.submit-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

/* 弹窗出入场：遮罩淡入淡出，卡片轻微上浮缩放 */
.login-modal-enter-active,
.login-modal-leave-active {
  transition: opacity 0.25s ease;
}

.login-modal-enter-active .login-modal,
.login-modal-leave-active .login-modal {
  transition: transform 0.25s ease;
}

.login-modal-enter-from,
.login-modal-leave-to {
  opacity: 0;
}

.login-modal-enter-from .login-modal {
  transform: scale(0.96) translateY(10px);
}

.login-modal-leave-to .login-modal {
  transform: scale(0.98);
}

/* 小屏适配：弹窗与视口边缘留 16px 间距 */
@media (max-width: 480px) {
  .login-modal {
    width: calc(100% - 32px);
    padding: 36px 24px;
  }
}
</style>
