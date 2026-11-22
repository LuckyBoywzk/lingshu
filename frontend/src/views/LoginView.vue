<script setup lang="ts">
/**
 * 登录页：用户名 + 密码登录（无注册入口），成功后跳转首页
 */
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '@/api/auth'
import { ApiError } from '@/api/request'

const router = useRouter()

const form = reactive({
  username: '',
  password: '',
})

const loading = ref(false)
const errorMsg = ref('')

/** 必填校验：任一为空阻止提交并提示 */
function validate(): string {
  if (!form.username.trim()) return '请输入用户名'
  if (!form.password) return '请输入密码'
  return ''
}

async function handleLogin() {
  errorMsg.value = validate()
  if (errorMsg.value || loading.value) return

  loading.value = true
  try {
    await login(form.username.trim(), form.password)
    router.replace({ name: 'home' })
  } catch (err) {
    // 登录失败：展示后端透出的错误消息，停留在登录页
    errorMsg.value = err instanceof ApiError ? err.message : '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <h1 class="brand">灵枢</h1>
      <p class="subtitle">登录以开始对话</p>

      <form class="login-form" @submit.prevent="handleLogin">
        <div class="form-item">
          <label for="username">用户名</label>
          <input
            id="username"
            v-model="form.username"
            type="text"
            name="username"
            autocomplete="username"
            placeholder="请输入用户名"
          />
        </div>

        <div class="form-item">
          <label for="password">密码</label>
          <input
            id="password"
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
</template>

<style scoped>
.login-page {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100vh;
  background: var(--color-background);
}

.login-card {
  width: 360px;
  padding: 48px 40px;
  background: #fff;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  box-shadow: 0 4px 24px rgba(0, 0, 0, 0.04);
}

.brand {
  font-size: 28px;
  font-weight: 600;
  text-align: center;
  letter-spacing: 4px;
  color: var(--color-text);
}

.subtitle {
  margin: 8px 0 32px;
  text-align: center;
  font-size: 14px;
  color: var(--color-text-secondary);
}

.form-item {
  margin-bottom: 20px;
}

.form-item label {
  display: block;
  margin-bottom: 6px;
  font-size: 13px;
  color: var(--color-text);
}

.form-item input {
  width: 100%;
  height: 42px;
  padding: 0 12px;
  border: 1px solid #dcdfe6;
  border-radius: 8px;
  font-size: 14px;
  color: var(--color-text);
  outline: none;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.form-item input:focus {
  border-color: var(--color-accent);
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
  background: var(--color-accent);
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

@media (max-width: 480px) {
  .login-card {
    width: calc(100% - 32px);
    padding: 36px 24px;
  }
}
</style>
