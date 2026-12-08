/**
 * 登录弹窗全局开关
 *
 * 弹窗组件由 App.vue 全局挂载（仅渲染一份），任意位置通过
 * openLoginModal / closeLoginModal 控制显隐：侧栏登录按钮、
 * 未登录发送门槛、API 层 401 兜底等场景均复用同一弹窗
 */
import { ref } from 'vue'

/** 弹窗是否可见 */
export const loginModalVisible = ref(false)

/** 打开登录弹窗 */
export function openLoginModal(): void {
  loginModalVisible.value = true
}

/** 关闭登录弹窗 */
export function closeLoginModal(): void {
  loginModalVisible.value = false
}
