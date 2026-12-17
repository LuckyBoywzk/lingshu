/**
 * 全局浮动提示（Toast）状态
 *
 * 全站统一的操作反馈出口：成功/失败均通过 showToast 触发，
 * 由 App.vue 挂载的 ToastHost 渲染，统一样式、位置与显示时长。
 */
import { ref } from 'vue'

export type ToastType = 'success' | 'error'

/** 提示内容与类型（id 用于内容变化时重置动画/计时），由 ToastHost 渲染 */
export const visible = ref(false)
export const message = ref('')
export const type = ref<ToastType>('success')
export const seq = ref(0)

/** 统一显示时长：成功与失败一致，保证交互体验一致 */
export const TOAST_DURATION = 3000

let hideTimer: ReturnType<typeof setTimeout> | undefined

/**
 * 弹出浮动提示
 *
 * @param message 提示内容：失败需说明原因，成功简洁反馈结果
 * @param toastType success=操作成功 / error=请求失败
 */
/** 手动关闭当前提示 */
export function hideToast(): void {
    if (hideTimer) {
        clearTimeout(hideTimer)
        hideTimer = undefined
    }
    visible.value = false
}

export function showToast(msg: string, toastType: ToastType = 'success'): void {
    message.value = msg
    type.value = toastType
    seq.value += 1
    visible.value = true

    if (hideTimer) clearTimeout(hideTimer)
    hideTimer = setTimeout(() => {
        visible.value = false
        hideTimer = undefined
    }, TOAST_DURATION)
}
