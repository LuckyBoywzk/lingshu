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
import logoUrl from '@/assets/logo.svg'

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

          <div class="brand">
            <img class="brand-logo" :src="logoUrl" alt="" />
            <h1 class="brand-name">灵枢</h1>
          </div>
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
  padding: 44px 40px;
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(20px);
  -webkit-backdrop-filter: blur(20px);
  border: 1px solid rgba(226, 232, 240, 0.9);
  border-radius: 20px;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.14), 0 4px 16px rgba(99, 102, 241, 0.08);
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
  color: #94a3b8;
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.modal-close:hover {
  background: #f1f5f9;
  color: #0f172a;
}

.brand {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
}

.brand-logo {
  width: 36px;
  height: 36px;
  flex: none;
  border-radius: 10px;
  box-shadow: 0 4px 12px rgba(99, 102, 241, 0.28);
}

.brand-name {
  font-size: 26px;
  font-weight: 700;
  letter-spacing: 2px;
  color: #0f172a;
}

.subtitle {
  margin: 10px 0 30px;
  text-align: center;
  font-size: 14px;
  color: #64748b;
}

.form-item {
  margin-bottom: 18px;
}

.form-item label {
  display: block;
  margin-bottom: 6px;
  font-size: 13px;
  font-weight: 500;
  color: #334155;
}

.form-item input {
  width: 100%;
  height: 42px;
  padding: 0 12px;
  box-sizing: border-box;
  border: 1px solid rgba(203, 213, 225, 0.9);
  border-radius: 12px;
  font-size: 14px;
  font-family: inherit;
  color: #0f172a;
  background: rgba(248, 249, 252, 0.8);
  outline: none;
  transition: border-color 0.25s ease, box-shadow 0.25s ease, background 0.25s ease;
}

.form-item input:focus {
  border-color: rgba(99, 102, 241, 0.55);
  background: #fff;
  box-shadow: 0 0 0 4px rgba(99, 102, 241, 0.1);
}

.form-item input::placeholder {
  color: #94a3b8;
}

.error-msg {
  margin: -4px 0 12px;
  font-size: 13px;
  color: #ef4444;
}

/* 渐变登录按钮：与对话界面发送按钮同款 */
.submit-btn {
  width: 100%;
  height: 42px;
  border: none;
  border-radius: 12px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  font-size: 15px;
  font-weight: 500;
  font-family: inherit;
  cursor: pointer;
  box-shadow: 0 4px 12px rgba(99, 102, 241, 0.3);
  transition: box-shadow 0.2s ease, transform 0.2s ease, opacity 0.2s ease;
}

.submit-btn:hover:not(:disabled) {
  box-shadow: 0 6px 18px rgba(99, 102, 241, 0.42);
  transform: translateY(-1px);
}

.submit-btn:active:not(:disabled) {
  transform: scale(0.98);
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
