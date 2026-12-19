<script setup lang="ts">
/**
 * 新增用户弹窗
 *
 * 与知识库弹窗同风格：遮罩高斯模糊、✕/遮罩/ESC 关闭（提交中禁止关闭）；
 * 提交调用 POST /api/user/add，成功后关闭弹窗并通知父级刷新列表
 */
import { onBeforeUnmount, reactive, ref, watch } from 'vue'
import { addUser } from '@/api/user'
import { ApiError } from '@/api/request'
import { showToast } from '@/utils/toast'
import CommonSelect from '@/components/CommonSelect.vue'

/** 可选角色（与后端用户角色取值一致） */
const roleOptions = [
  { value: 'admin', label: '管理员（admin）' },
  { value: 'user', label: '普通用户（user）' },
]

const props = defineProps<{ open: boolean }>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'success'): void
}>()

const form = reactive({
  username: '',
  password: '',
  role: '',
})

const submitting = ref(false)

/** 关闭弹窗：提交进行中不允许关闭，避免状态错乱 */
function close(): void {
  if (submitting.value) return
  emit('update:open', false)
}

function onEsc(e: KeyboardEvent): void {
  if (e.key === 'Escape') close()
}

/** 每次打开重置表单并注册 ESC 监听，关闭时移除 */
watch(
    () => props.open,
    (open) => {
      if (open) {
        form.username = ''
        form.password = ''
        form.role = ''
        document.addEventListener('keydown', onEsc)
      } else {
        document.removeEventListener('keydown', onEsc)
      }
    },
)

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onEsc)
})

async function handleCreate(): Promise<void> {
  const username = form.username.trim()
  const password = form.password
  const role = form.role

  // 必填校验：任一为空以浮动提示说明原因并阻止提交
  if (!username) {
    showToast('请输入用户名', 'error')
    return
  }
  if (!password) {
    showToast('请输入初始密码', 'error')
    return
  }
  if (!role) {
    showToast('请选择角色', 'error')
    return
  }
  if (submitting.value) return

  submitting.value = true
  try {
    await addUser({ username, password, role })
    emit('update:open', false)
    emit('success')
  } catch (err) {
    // 新增失败（如用户名重复）：浮动提示后端透出的错误原因，弹窗保持打开
    const reason = err instanceof ApiError ? err.message : '创建失败，请稍后重试'
    showToast(`用户创建失败：${reason}`, 'error')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="kb-modal">
      <div v-if="open" class="kb-modal-overlay" @click.self="close">
        <div class="kb-modal" role="dialog" aria-modal="true" aria-label="新增用户">
          <button class="kb-modal-close" type="button" title="关闭" aria-label="关闭" @click="close">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <line x1="6" y1="6" x2="18" y2="18" />
              <line x1="18" y1="6" x2="6" y2="18" />
            </svg>
          </button>

          <h2 class="kb-modal-title">新增用户</h2>
          <p class="kb-modal-sub">创建后用户可使用用户名与初始密码登录</p>

          <form class="kb-modal-form" @submit.prevent="handleCreate">
            <div class="kb-field">
              <label for="user-create-username">用户名 <i aria-hidden="true">*</i></label>
              <input
                  id="user-create-username"
                  v-model="form.username"
                  type="text"
                  class="adm-input"
                  placeholder="如：zhangsan"
                  maxlength="50"
                  autocomplete="off"
                  :disabled="submitting"
              />
            </div>

            <div class="kb-field">
              <label for="user-create-password">初始密码 <i aria-hidden="true">*</i></label>
              <input
                  id="user-create-password"
                  v-model="form.password"
                  type="password"
                  class="adm-input"
                  placeholder="请输入初始密码"
                  maxlength="64"
                  autocomplete="new-password"
                  :disabled="submitting"
              />
              <p class="kb-field-hint">密码加密存储，创建后可由管理员重置</p>
            </div>

            <div class="kb-field">
              <label for="user-create-role">角色 <i aria-hidden="true">*</i></label>
              <CommonSelect
                  id="user-create-role"
                  v-model="form.role"
                  :options="roleOptions"
                  placeholder="请选择角色"
                  :disabled="submitting"
              />
              <p class="kb-field-hint">管理员可访问管理后台全部功能</p>
            </div>

            <div class="kb-modal-actions">
              <button class="adm-btn adm-btn-ghost" type="button" :disabled="submitting" @click="close">取消</button>
              <button class="adm-btn adm-btn-primary" type="submit" :disabled="submitting">
                {{ submitting ? '创建中…' : '创建用户' }}
              </button>
            </div>
          </form>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
/* 遮罩：压暗 + 高斯模糊下方页面，弹窗关闭后随元素卸载同步消失 */
.kb-modal-overlay {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  background: rgba(15, 23, 42, 0.4);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
}

.kb-modal {
  /* 弹窗被 Teleport 到 body，不在 .adm-shell 作用域内，
     在此补全 admin 主题设计变量，保证内部 adm-* 类正确取色 */
  --adm-primary: #6366f1;
  --adm-primary-deep: #4f46e5;
  --adm-primary-soft: #eef2ff;
  --adm-text: #0f172a;
  --adm-text-2: #64748b;
  --adm-text-3: #94a3b8;
  --adm-bg: #f5f7fb;
  --adm-card: #ffffff;
  --adm-border: #e9edf5;
  --adm-shadow: 0 1px 2px rgba(15, 23, 42, 0.04), 0 4px 14px rgba(15, 23, 42, 0.04);
  --adm-shadow-hover: 0 4px 10px rgba(15, 23, 42, 0.07), 0 16px 34px rgba(79, 70, 229, 0.1);

  position: relative;
  width: 420px;
  max-height: calc(100vh - 32px);
  overflow-y: auto;
  padding: 28px 28px 24px;
  background: #fff;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 14px;
  box-shadow: 0 16px 48px rgba(15, 23, 42, 0.22);
}

.kb-modal-close {
  position: absolute;
  top: 14px;
  right: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--adm-text-3, #94a3b8);
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.kb-modal-close:hover {
  background: #f1f5f9;
  color: var(--adm-text, #0f172a);
}

.kb-modal-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: var(--adm-text, #0f172a);
}

.kb-modal-sub {
  margin: 6px 0 20px;
  font-size: 13px;
  color: var(--adm-text-3, #94a3b8);
}

.kb-field {
  margin-bottom: 16px;
}

.kb-field label {
  display: block;
  margin-bottom: 6px;
  font-size: 13px;
  color: var(--adm-text-2, #64748b);
}

.kb-field label i {
  font-style: normal;
  color: #e5484d;
}

/* 文本输入框与 CommonSelect 触发器完全一致的边框样式：
   颜色/粗细/圆角/悬停/聚焦均对齐 */
.kb-field .adm-input {
  width: 100%;
  box-sizing: border-box;
  border: 1px solid var(--adm-border, #e9edf5);
  border-radius: 11px;
}

.kb-field .adm-input:hover:not(:disabled) {
  border-color: #c7d2fe;
}

.kb-field .adm-input:focus {
  border-color: var(--adm-primary, #6366f1);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
}

.kb-field .adm-input:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.kb-field-hint {
  margin: 5px 0 0;
  font-size: 12px;
  color: var(--adm-text-3, #94a3b8);
}

.kb-modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 22px;
}

/* 弹窗出入场：遮罩淡入淡出，卡片轻微上浮缩放 */
.kb-modal-enter-active,
.kb-modal-leave-active {
  transition: opacity 0.25s ease;
}

.kb-modal-enter-active .kb-modal,
.kb-modal-leave-active .kb-modal {
  transition: transform 0.25s ease;
}

.kb-modal-enter-from,
.kb-modal-leave-to {
  opacity: 0;
}

.kb-modal-enter-from .kb-modal {
  transform: scale(0.96) translateY(10px);
}

.kb-modal-leave-to .kb-modal {
  transform: scale(0.98);
}

/* 小屏适配：弹窗占满视口宽度减去边距 */
@media (max-width: 480px) {
  .kb-modal {
    width: 100%;
    padding: 24px 20px;
  }
}
</style>
