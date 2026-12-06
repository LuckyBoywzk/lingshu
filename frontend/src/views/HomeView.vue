<script setup lang="ts">
/**
 * 首页：左侧会话列表 + 右侧对话区，基于 SSE 的流式输出
 *
 * 会话列表为纯前端内存数据（后端暂无会话列表查询接口），
 * 会话 ID 与标题从 meta / finish 事件中回填
 */
import { computed, nextTick, onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { logout } from '@/api/auth'
import { getUser } from '@/auth/session'
import {
  cancelChat,
  connectChatStream,
} from '@/api/chat'

const router = useRouter()
const user = getUser()
const username = computed(() => user?.username ?? '未知用户')
const avatar = computed(() => user?.avatar ?? '')

// ==================== 会话数据模型 ====================

type MessageStatus = 'streaming' | 'done' | 'error' | 'canceled'

interface ChatMessage {
  role: 'user' | 'assistant'
  content: string
  /** 深度思考内容（仅 assistant） */
  reasoning: string
  /** 思考块是否展开 */
  reasoningOpen: boolean
  status: MessageStatus
}

interface ConversationItem {
  id: string
  title: string
  messages: ChatMessage[]
}

/** 内存会话列表，刷新后清空 */
const conversations = ref<ConversationItem[]>([])
/** 当前激活的会话 ID，null 表示未开始对话（空态） */
const activeId = ref<string | null>(null)

const activeConversation = computed(() =>
  conversations.value.find((c) => c.id === activeId.value) ?? null,
)
const currentMessages = computed(() => activeConversation.value?.messages ?? [])

// ==================== 输入与流式状态 ====================

const input = ref('')
/** 深度思考模式开关 */
const deepThink = ref(false)
/** 是否正在流式输出（输出中发送按钮变停止按钮） */
const streaming = ref(false)
/** 当前流式连接的会话引用（meta 事件回填 ID 前 id 为空） */
let streamingConversation: ConversationItem | null = null
/** 本次流式是否已收到终态事件（finish/error/canceled） */
let terminalReceived = false
let source: EventSource | null = null

const messagesEl = ref<HTMLElement | null>(null)

function scrollToBottom(): void {
  void nextTick(() => {
    messagesEl.value?.scrollTo({ top: messagesEl.value.scrollHeight })
  })
}

// ==================== 会话列表交互 ====================

/** 开始新对话：仅切回空态，会话在首次发送时才真正创建 */
function newConversation(): void {
  if (streaming.value) return
  activeId.value = null
}

/** 切换会话；流式输出中禁止切换，避免更新错乱 */
function switchConversation(conv: ConversationItem): void {
  if (streaming.value || conv.id === activeId.value) return
  activeId.value = conv.id
}

// ==================== 流式对话 ====================

function sendMessage(): void {
  const text = input.value.trim()
  if (!text || streaming.value) return

  // 无激活会话时新建，并立即进列表（标题先用兜底，finish 时更新）。
  // 必须用 reactive 包装：SSE 回调持有的是这里的引用，原始对象上的
  // 属性修改会绕过响应式代理，导致流式内容不触发渲染、收尾时一次性显示
  let conv = activeConversation.value
  if (!conv) {
    conv = reactive({ id: '', title: '新对话', messages: [] })
    conversations.value.push(conv)
    activeId.value = conv.id
  }

  conv.messages.push({ role: 'user', content: text, reasoning: '', reasoningOpen: false, status: 'done' })
  const assistant = reactive<ChatMessage>({ role: 'assistant', content: '', reasoning: '', reasoningOpen: false, status: 'streaming' })
  conv.messages.push(assistant)

  input.value = ''
  streaming.value = true
  terminalReceived = false
  streamingConversation = conv

  const finalize = (status: MessageStatus) => {
    assistant.status = status
    streaming.value = false
    streamingConversation = null
  }

  source = connectChatStream(
    { conversationId: conv.id || undefined, isThinking: deepThink.value, message: text },
    {
      onMeta(e) {
        // 首个事件：回填会话 ID（含新增会话）与兜底标题。
        // 新会话创建时 activeId 暂存空串，这里同步为后端真实 ID，否则激活匹配失效
        conv!.id = e.conversationId
        conv!.title = e.title
        if (activeId.value === '') {
          activeId.value = e.conversationId
        }
      },
      onReasoning(e) {
        assistant.reasoning += e.content
        scrollToBottom()
      },
      onMessage(e) {
        // 正文开始输出后自动收起思考块
        if (assistant.reasoning && assistant.reasoningOpen) {
          assistant.reasoningOpen = false
        }
        assistant.content += e.content
        scrollToBottom()
      },
      onFinish(e) {
        terminalReceived = true
        closeStream()
        // 用 LLM 生成的最终标题更新列表
        if (e.title) conv!.title = e.title
        finalize('done')
        scrollToBottom()
      },
      onError(e) {
        terminalReceived = true
        closeStream()
        if (!assistant.content) {
          assistant.content = `生成失败：${e.message || '未知错误'}`
        } else {
          assistant.content += `\n\n[生成中断：${e.message || '未知错误'}]`
        }
        finalize('error')
        scrollToBottom()
      },
      onCanceled() {
        terminalReceived = true
        closeStream()
        finalize('canceled')
        scrollToBottom()
      },
      onTransportError() {
        // 后端 error 是具名事件，也会触发 error 派发；终态已处理时跳过
        if (terminalReceived) return
        terminalReceived = true
        closeStream()
        if (!assistant.content) {
          assistant.content = '连接中断，请稍后重试'
        } else {
          assistant.content += '\n\n[连接中断]'
        }
        finalize('error')
        scrollToBottom()
      },
    },
  )
}

/** 关闭 SSE 连接（幂等） */
function closeStream(): void {
  source?.close()
  source = null
}

/** 停止生成：调用后端取消接口，等 canceled 事件收尾。
 *  任务已结束时后端返回 false，属正常竞态，忽略即可 */
async function handleStop(): Promise<void> {
  const conv = streamingConversation
  if (!conv?.id) return
  try {
    await cancelChat(conv.id)
  } catch {
    // 取消失败时保持流式状态，由终态事件或断线兜底
  }
}

onBeforeUnmount(closeStream)

// ==================== 输入框交互 ====================

/** Enter 发送、Shift+Enter 换行；中文输入法组词过程不触发发送 */
function onKeydown(e: KeyboardEvent): void {
  if (e.key !== 'Enter' || e.shiftKey || e.isComposing) return
  e.preventDefault()
  sendMessage()
}

function toggleDeepThink(): void {
  if (!streaming.value) deepThink.value = !deepThink.value
}

// ==================== 退出登录 ====================

const loggingOut = ref(false)

async function handleLogout(): Promise<void> {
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

    <div class="home-body">
      <!-- 左侧会话列表 -->
      <aside class="sidebar">
        <button class="new-chat-btn" :disabled="streaming" @click="newConversation">＋ 新对话</button>
        <div class="conv-list">
          <div
            v-for="conv in conversations"
            :key="conv.id || conv.title"
            class="conv-item"
            :class="{ active: conv.id === activeId, disabled: streaming && conv.id !== activeId }"
            :title="conv.title"
            @click="switchConversation(conv)"
          >
            <span class="conv-title">{{ conv.title }}</span>
          </div>
          <div v-if="!conversations.length" class="conv-empty">暂无会话</div>
        </div>
      </aside>

      <!-- 右侧对话区 -->
      <main class="chat-area" :class="{ 'is-empty': !currentMessages.length }">
        <div v-if="!currentMessages.length" class="greeting">
          <h1>灵枢</h1>
          <p>有什么可以帮你？</p>
        </div>

        <div v-else ref="messagesEl" class="messages">
          <div
            v-for="(msg, i) in currentMessages"
            :key="i"
            class="msg-row"
            :class="msg.role"
          >
            <div class="bubble">
              <!-- 思考过程块 -->
              <div
                v-if="msg.role === 'assistant' && msg.reasoning"
                class="reasoning"
                :class="{ open: msg.reasoningOpen }"
              >
                <div class="reasoning-head" @click="msg.reasoningOpen = !msg.reasoningOpen">
                  <span>{{ msg.status === 'streaming' && !msg.content ? '思考中…' : '已深度思考' }}</span>
                  <span class="reasoning-arrow">▾</span>
                </div>
                <div v-show="msg.reasoningOpen" class="reasoning-body">{{ msg.reasoning }}</div>
              </div>
              <!-- 正文 -->
              <div class="msg-content">{{ msg.content || (msg.status === 'streaming' && !msg.reasoning ? '正在思考…' : '') }}</div>
            </div>
          </div>
        </div>

        <!-- 输入框：空态居中，对话时固定底部 -->
        <div class="composer">
          <textarea
            v-model="input"
            class="composer-input"
            rows="2"
            placeholder="输入消息，Enter 发送，Shift + Enter 换行"
            @keydown="onKeydown"
          ></textarea>
          <div class="composer-bar">
            <button class="think-toggle" :class="{ on: deepThink }" :disabled="streaming" @click="toggleDeepThink">
              <span class="think-dot"></span>深度思考
            </button>
            <button v-if="!streaming" class="send-btn" :disabled="!input.trim()" @click="sendMessage">发送</button>
            <button v-else class="stop-btn" @click="handleStop">停止</button>
          </div>
        </div>
      </main>
    </div>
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
  flex-shrink: 0;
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
  min-height: 0;
}

/* ==================== 侧栏 ==================== */

.sidebar {
  width: 240px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  background: #fff;
  border-right: 1px solid #e5e7eb;
  padding: 12px;
}

.new-chat-btn {
  padding: 10px;
  border: 1px solid #dcdfe6;
  border-radius: 8px;
  background: #fff;
  color: #1f2329;
  font-size: 14px;
  cursor: pointer;
  transition: border-color 0.2s, color 0.2s;
}

.new-chat-btn:hover:not(:disabled) {
  border-color: #4d6bfe;
  color: #4d6bfe;
}

.new-chat-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.conv-list {
  flex: 1;
  overflow-y: auto;
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.conv-item {
  padding: 10px 12px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.2s;
}

.conv-item:hover {
  background: #f2f3f5;
}

.conv-item.active {
  background: #e8eefe;
}

.conv-item.disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.conv-title {
  display: block;
  font-size: 14px;
  color: #1f2329;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.conv-empty {
  padding: 16px 12px;
  font-size: 13px;
  color: #86909c;
  text-align: center;
}

/* ==================== 对话区 ==================== */

.chat-area {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.chat-area.is-empty {
  justify-content: center;
  align-items: center;
}

.greeting {
  text-align: center;
  color: #6b7280;
  margin-bottom: 24px;
}

.greeting h1 {
  font-size: 28px;
  color: #1f2329;
  margin-bottom: 8px;
}

.messages {
  flex: 1;
  overflow-y: auto;
  padding: 24px 0;
}

.msg-row {
  display: flex;
  padding: 8px 24px;
}

.msg-row.user {
  justify-content: flex-end;
}

.msg-row.assistant {
  justify-content: flex-start;
}

.bubble {
  max-width: 720px;
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.msg-row.user .bubble {
  background: #4d6bfe;
  color: #fff;
}

.msg-row.assistant .bubble {
  background: #fff;
  color: #1f2329;
  border: 1px solid #e5e7eb;
}

/* 思考过程块 */

.reasoning {
  margin-bottom: 8px;
  border-radius: 8px;
  background: #f7f8fa;
  border: 1px solid #e5e7eb;
  overflow: hidden;
}

.reasoning-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 10px;
  font-size: 13px;
  color: #86909c;
  cursor: pointer;
  user-select: none;
}

.reasoning-arrow {
  transition: transform 0.2s;
}

.reasoning.open .reasoning-arrow {
  transform: rotate(180deg);
}

.reasoning-body {
  padding: 8px 10px;
  font-size: 13px;
  line-height: 1.7;
  color: #6b7280;
  white-space: pre-wrap;
  border-top: 1px solid #e5e7eb;
  max-height: 300px;
  overflow-y: auto;
}

/* ==================== 输入框 ==================== */

.composer {
  width: min(720px, calc(100% - 48px));
  margin: 0 24px 20px;
  background: #fff;
  border: 1px solid #dcdfe6;
  border-radius: 14px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
  padding: 12px;
  flex-shrink: 0;
}

.chat-area.is-empty .composer {
  margin-bottom: 0;
}

.composer-input {
  width: 100%;
  border: none;
  outline: none;
  resize: none;
  font-size: 14px;
  line-height: 1.6;
  color: #1f2329;
  font-family: inherit;
}

.composer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
}

.think-toggle {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border: 1px solid #dcdfe6;
  border-radius: 16px;
  background: #fff;
  color: #4e5969;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.think-toggle:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.think-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #c9cdd4;
  transition: background 0.2s;
}

.think-toggle.on {
  border-color: #4d6bfe;
  color: #4d6bfe;
  background: #f0f4ff;
}

.think-toggle.on .think-dot {
  background: #4d6bfe;
}

.send-btn,
.stop-btn {
  padding: 7px 20px;
  border: none;
  border-radius: 8px;
  color: #fff;
  font-size: 14px;
  cursor: pointer;
  transition: opacity 0.2s;
}

.send-btn {
  background: #4d6bfe;
}

.send-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.send-btn:hover:not(:disabled) {
  opacity: 0.9;
}

.stop-btn {
  background: #f53f3f;
}

.stop-btn:hover {
  opacity: 0.9;
}
</style>
