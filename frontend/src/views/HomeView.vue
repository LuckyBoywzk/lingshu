<script setup lang="ts">
/**
 * 首页：左侧会话列表 + 右侧对话区，基于 SSE 的流式输出
 *
 * 会话列表来自后端 /conversation 接口；点击会话时从 /message 接口
 * 拉取聊天历史回显，流式过程中的消息仍由内存承载，
 * 会话 ID 与标题从 meta / finish 事件中回填
 */
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { logout } from '@/api/auth'
import { getUser } from '@/auth/session'
import { deleteConversation, listConversations, renameConversation, type ConversationVO } from '@/api/conversation'
import { listMessages, type MessageVO } from '@/api/message'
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
  /** 打字机已渲染的正文字符数（仅 assistant，收尾时一次性补齐） */
  renderedLen: number
  /** 打字机已渲染的思考字符数（仅 assistant） */
  renderedReasoningLen: number
  /** 思考用时（毫秒），正文开始输出时记录；null 表示未记录 */
  thinkMs: number | null
}

interface ConversationItem extends ConversationVO {
  /** 会话的消息：流式消息由内存承载，历史消息点击会话时从后端拉取 */
  messages: ChatMessage[]
  /** 历史消息是否已从后端加载（加载失败保持 false，下次点击重试） */
  historyLoaded: boolean
}

/** 会话列表：进入页面时从后端加载 */
const conversations = ref<ConversationItem[]>([])
/** 会话列表加载中 */
const loadingList = ref(false)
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

// ==================== 打字机效果 ====================

/** 打字机刷新间隔（毫秒） */
const TYPE_INTERVAL = 30
/** 打字机定时器句柄，null 表示未运行 */
let typeTimer: number | null = null
/** 当前正在流式输出的 assistant 消息引用 */
let streamingAssistant: ChatMessage | null = null

/** 单次刷新渲染的字符数：积压越多渲染越快，保证长文本能追上流式速度 */
function typeStep(pending: number): number {
  return Math.max(1, Math.ceil(pending / 8))
}

function startTypewriter(): void {
  if (typeTimer !== null) return
  typeTimer = window.setInterval(() => {
    const msg = streamingAssistant
    if (!msg) return
    let changed = false
    if (msg.renderedReasoningLen < msg.reasoning.length) {
      msg.renderedReasoningLen = Math.min(
        msg.reasoning.length,
        msg.renderedReasoningLen + typeStep(msg.reasoning.length - msg.renderedReasoningLen),
      )
      changed = true
    }
    if (msg.renderedLen < msg.content.length) {
      msg.renderedLen = Math.min(
        msg.content.length,
        msg.renderedLen + typeStep(msg.content.length - msg.renderedLen),
      )
      changed = true
    }
    if (changed) scrollToBottom()
  }, TYPE_INTERVAL)
}

function stopTypewriter(): void {
  if (typeTimer !== null) {
    clearInterval(typeTimer)
    typeTimer = null
  }
}

/** 思考用时展示文案（秒，保底 1 秒） */
function formatThinkTime(msg: ChatMessage): string {
  if (msg.thinkMs == null) return ''
  return String(Math.max(1, Math.round(msg.thinkMs / 1000)))
}

// ==================== 会话列表交互 ====================

/** 进入页面时从后端加载会话列表；失败不阻塞主界面，侧栏展示空态 */
async function loadConversations(): Promise<void> {
  loadingList.value = true
  try {
    const list = await listConversations()
    conversations.value = list.map((c) => ({ ...c, messages: [], historyLoaded: false }))
  } catch {
    conversations.value = []
  } finally {
    loadingList.value = false
  }
}

onMounted(loadConversations)

/** 开始新对话：仅切回空态，会话在首次发送时才真正创建 */
function newConversation(): void {
  if (streaming.value) return
  activeId.value = null
}

/**
 * 切换会话；流式输出中禁止切换，避免更新错乱。
 * 目标会话的历史消息未加载时从后端拉取回显
 */
function switchConversation(conv: ConversationItem): void {
  if (streaming.value || conv.id === activeId.value) return
  activeId.value = conv.id
  if (conv.id && !conv.historyLoaded) {
    void loadHistory(conv)
  }
}

// ==================== 聊天历史回显 ====================

/** 后端历史消息转前端消息模型：历史消息直接完整渲染，无打字机 */
function mapHistoryMessage(m: MessageVO): ChatMessage {
  return {
    role: m.role === 'user' ? 'user' : 'assistant',
    content: m.content ?? '',
    reasoning: m.reasoningContent ?? '',
    reasoningOpen: false,
    status: 'done',
    renderedLen: (m.content ?? '').length,
    renderedReasoningLen: (m.reasoningContent ?? '').length,
    thinkMs: null,
  }
}

/** 拉取会话聊天历史；失败保持空态，historyLoaded 不置位以便下次点击重试 */
async function loadHistory(conv: ConversationItem): Promise<void> {
  try {
    const history = await listMessages(conv.id)
    conv.messages = history.map(mapHistoryMessage)
    conv.historyLoaded = true
    scrollToBottom()
  } catch {
    // 加载失败保持空态
  }
}

// ==================== 重命名与删除 ====================

/** 正在重命名的会话 ID，null 表示无重命名操作 */
const editingId = ref<string | null>(null)
const editingTitle = ref('')
const renameInputEl = ref<HTMLInputElement | null>(null)

function startRename(conv: ConversationItem): void {
  if (streaming.value || !conv.id) return
  editingId.value = conv.id
  editingTitle.value = conv.title
  void nextTick(() => renameInputEl.value?.focus())
}

function cancelRename(): void {
  editingId.value = null
}

/** 提交重命名：标题为空视为取消，成功后更新列表项标题 */
async function confirmRename(): Promise<void> {
  const id = editingId.value
  const title = editingTitle.value.trim()
  editingId.value = null
  if (!id || !title) return
  const conv = conversations.value.find((c) => c.id === id)
  if (!conv || title === conv.title) return
  try {
    await renameConversation(id, title)
    conv.title = title
  } catch {
    // 重命名失败保持原标题
  }
}

/** 删除会话：成功后移出列表，若删除的是当前会话则切回空态 */
async function handleDelete(conv: ConversationItem): Promise<void> {
  if (streaming.value || !conv.id) return
  if (!window.confirm(`确定删除会话「${conv.title}」吗？`)) return
  try {
    await deleteConversation(conv.id)
    conversations.value = conversations.value.filter((c) => c.id !== conv.id)
    if (activeId.value === conv.id) {
      activeId.value = null
    }
  } catch {
    // 删除失败保持列表不变
  }
}

// ==================== 流式对话 ====================

function sendMessage(): void {
  const text = input.value.trim()
  if (!text || streaming.value) return

  // 无激活会话时新建，并立即进列表（标题先用兜底，finish 时更新）。
  let conv = activeConversation.value
  if (!conv) {
    // 必须用 reactive 包装：SSE 回调持有的是这里的引用，原始对象上的
    // 属性修改会绕过响应式代理，导致流式内容不触发渲染、收尾时一次性显示
    conv = reactive({ id: '', title: '新对话', status: 'generating', createTime: '', messages: [], historyLoaded: true })
    // 新会话置顶，与后端列表的时间倒序保持一致
    conversations.value.unshift(conv)
    activeId.value = conv.id
  }

  conv.messages.push({ role: 'user', content: text, reasoning: '', reasoningOpen: false, status: 'done', renderedLen: 0, renderedReasoningLen: 0, thinkMs: null })
  const assistant = reactive<ChatMessage>({ role: 'assistant', content: '', reasoning: '', reasoningOpen: false, status: 'streaming', renderedLen: 0, renderedReasoningLen: 0, thinkMs: null })
  conv.messages.push(assistant)

  input.value = ''
  streaming.value = true
  terminalReceived = false
  streamingConversation = conv
  streamingAssistant = assistant
  const thinkStartedAt = Date.now()
  startTypewriter()

  const finalize = (status: MessageStatus) => {
    // 打字机收尾：剩余未渲染内容一次性补齐，避免定格式截断
    assistant.renderedReasoningLen = assistant.reasoning.length
    assistant.renderedLen = assistant.content.length
    if (assistant.reasoning && assistant.thinkMs == null) {
      assistant.thinkMs = Date.now() - thinkStartedAt
    }
    assistant.status = status
    streaming.value = false
    streamingConversation = null
    streamingAssistant = null
    stopTypewriter()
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
        // 思考开始时自动展开思考块，实时展示思考过程
        if (!assistant.content && !assistant.reasoningOpen) {
          assistant.reasoningOpen = true
        }
        assistant.reasoning += e.content
        scrollToBottom()
      },
      onMessage(e) {
        // 正文开始输出：记录思考用时，并自动收起思考块
        if (assistant.reasoning && assistant.thinkMs == null) {
          assistant.thinkMs = Date.now() - thinkStartedAt
        }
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
            <input
              v-if="editingId === conv.id"
              ref="renameInputEl"
              v-model="editingTitle"
              class="conv-rename-input"
              @click.stop
              @keydown.enter.prevent="confirmRename"
              @keydown.esc.prevent="cancelRename"
              @blur="confirmRename"
            />
            <template v-else>
              <span class="conv-title">{{ conv.title }}</span>
              <span v-if="conv.id" class="conv-actions">
                <button class="conv-action" title="重命名" @click.stop="startRename(conv)">✎</button>
                <button class="conv-action" title="删除" @click.stop="handleDelete(conv)">✕</button>
              </span>
            </template>
          </div>
          <div v-if="!conversations.length" class="conv-empty">
            {{ loadingList ? '加载中…' : '暂无会话' }}
          </div>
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
              <!-- 思考过程块（可折叠） -->
              <div
                v-if="msg.role === 'assistant' && msg.reasoning"
                class="reasoning"
                :class="{ open: msg.reasoningOpen }"
              >
                <div class="reasoning-head" @click="msg.reasoningOpen = !msg.reasoningOpen">
                  <span class="reasoning-label" :class="{ thinking: msg.status === 'streaming' && !msg.content }">
                    <span class="reasoning-icon">✳</span>
                    <template v-if="msg.status === 'streaming' && !msg.content">思考中…</template>
                    <template v-else>已思考<template v-if="msg.thinkMs != null">（用时 {{ formatThinkTime(msg) }} 秒）</template></template>
                  </span>
                  <span class="reasoning-arrow">▾</span>
                </div>
                <div v-show="msg.reasoningOpen" class="reasoning-body">{{ msg.reasoning.slice(0, msg.renderedReasoningLen) }}</div>
              </div>
              <!-- 正文（打字机逐字渲染） -->
              <div class="msg-content">
                <template v-if="msg.role === 'user'">{{ msg.content }}</template>
                <template v-else-if="msg.content">{{ msg.content.slice(0, msg.renderedLen) }}<span v-if="msg.status === 'streaming'" class="type-cursor"></span></template>
                <template v-else-if="msg.status === 'streaming' && !msg.reasoning">正在思考…<span class="type-cursor"></span></template>
              </div>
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
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 4px;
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
  min-width: 0;
}

/* 悬浮才显示的会话操作按钮 */
.conv-actions {
  display: inline-flex;
  gap: 2px;
  flex-shrink: 0;
  opacity: 0;
  transition: opacity 0.15s;
}

.conv-item:hover .conv-actions {
  opacity: 1;
}

.conv-action {
  width: 22px;
  height: 22px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #86909c;
  font-size: 12px;
  line-height: 1;
  cursor: pointer;
}

.conv-action:hover {
  background: #e5e6eb;
  color: #1f2329;
}

.conv-rename-input {
  flex: 1;
  min-width: 0;
  padding: 4px 6px;
  border: 1px solid #4d6bfe;
  border-radius: 6px;
  outline: none;
  font-size: 13px;
  color: #1f2329;
  font-family: inherit;
  background: #fff;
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

/* 思考过程块（DeepSeek 风格：标题行 + 左侧竖线正文） */

.reasoning {
  margin-bottom: 8px;
}

.reasoning-head {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: #8a8f99;
  cursor: pointer;
  user-select: none;
  padding: 2px 0;
}

.reasoning-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.reasoning-label.thinking {
  animation: think-pulse 1.2s ease-in-out infinite;
}

.reasoning-icon {
  color: #4d6bfe;
  font-size: 13px;
}

@keyframes think-pulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.45;
  }
}

.reasoning-arrow {
  font-size: 11px;
  transition: transform 0.2s;
}

.reasoning.open .reasoning-arrow {
  transform: rotate(180deg);
}

.reasoning-body {
  margin-top: 4px;
  margin-left: 5px;
  border-left: 2px solid #e5e7eb;
  padding: 2px 0 2px 12px;
  font-size: 13px;
  line-height: 1.8;
  color: #6b7280;
  white-space: pre-wrap;
  max-height: 300px;
  overflow-y: auto;
}

/* 打字机光标 */

.type-cursor {
  display: inline-block;
  width: 2px;
  height: 1em;
  margin-left: 2px;
  vertical-align: -0.15em;
  background: currentColor;
  animation: cursor-blink 0.9s step-start infinite;
}

@keyframes cursor-blink {
  50% {
    opacity: 0;
  }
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
