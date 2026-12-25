<script setup lang="ts">
/**
 * 首页：左侧会话列表 + 右侧对话区，基于 SSE 的流式输出
 *
 * 会话列表来自后端 /conversation 接口；点击会话时从 /message 接口
 * 拉取聊天历史回显，流式过程中的消息仍由内存承载，
 * 会话 ID 与标题从 meta / finish 事件中回填
 */
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { logout } from '@/api/auth'
import { currentUser, clearSession } from '@/auth/session'
import { openLoginModal } from '@/auth/loginModal'
import { deleteConversation, listConversations, renameConversation, type ConversationVO } from '@/api/conversation'
import { listMessages, likeMessage, dislikeMessage, type MessageVO } from '@/api/message'
import { renderMarkdown } from '@/utils/markdown'
import logoUrl from '@/assets/logo.svg'
import {
  cancelChat,
  connectChatStream,
} from '@/api/chat'

const route = useRoute()
const router = useRouter()
// 登录态为响应式：登录弹窗成功后界面即时切换，无需刷新页面
const isLoggedIn = computed(() => currentUser.value !== null)
const username = computed(() => currentUser.value?.username ?? '未知用户')
const avatar = computed(() => currentUser.value?.avatar ?? '')

// ==================== 会话数据模型 ====================

type MessageStatus = 'streaming' | 'done' | 'error' | 'canceled'

interface ChatMessage {
  /** 消息 ID：历史消息来自接口回显；流式消息由 meta（用户消息）/ finish、canceled（assistant 回复）事件回填 */
  id?: string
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
  /** 反馈状态：up 点赞 / down 点踩 / 未选为空（与后端 t_message_feedback 同步） */
  feedback?: 'up' | 'down' | null
  /** 反馈请求进行中标记（防重复点击触发重复请求/动效异常） */
  feedbackPending?: boolean
  /** token 用量（仅 assistant，来自 finish 事件；历史消息暂无此数据） */
  usage?: { promptTokens: number | null; completionTokens: number | null; totalTokens: number }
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
/** 当前激活的会话 ID，null 表示未开始对话（空态）；由 URL 路由驱动，刷新后可恢复 */
const activeId = ref<string | null>(null)

/** URL 中的会话 ID（/conversation/:id），null 表示新建会话空态 */
const routeId = computed(() => (route.params.id as string | undefined) || null)

const activeConversation = computed(() =>
  conversations.value.find((c) => c.id === activeId.value) ?? null,
)
const currentMessages = computed(() => activeConversation.value?.messages ?? [])

// ==================== 输入与流式状态 ====================

const input = ref('')
/** 深度思考模式开关（默认开启） */
const deepThink = ref(true)
/** 是否正在流式输出（输出中发送按钮变停止按钮） */
const streaming = ref(false)
/** 当前流式连接的会话引用（meta 事件回填 ID 前 id 为空） */
let streamingConversation: ConversationItem | null = null
/** 本次流式是否已收到终态事件（finish/error/canceled） */
let terminalReceived = false
let source: EventSource | null = null

const messagesEl = ref<HTMLElement | null>(null)
/** 对话区容器：用于兜底复位被 scrollIntoView 污染的滚动偏移 */
const chatAreaEl = ref<HTMLElement | null>(null)

// ==================== 自动滚动（贴底跟随） ====================

/** 距底部多少像素内视为"贴底"：贴底时自动跟随最新内容，超出则视为用户主动上滚暂停跟随 */
const STICK_THRESHOLD = 50

/** 是否贴底跟随；用户手动上滚脱离底部后置 false，滚回底部自动恢复 */
let stickToBottom = true

/** 上一帧程序化滚动落点（贴底后的实际 scrollTop），-1 表示尚未滚动过 */
let lastPinnedTop = -1

/** 逐帧贴底滚动循环句柄，null 表示未运行（仅流式输出期间运行） */
let stickRafId: number | null = null

/**
 * 流式输出期间的逐帧贴底滚动：rAF 在每帧绘制前执行，直接读取最新布局并
 * 置底，从机制上消除"事件驱动追赶式滚动"与内容增长之间的竞态，
 * 保证长文本输出全程无中断跟随。
 *
 * 贴底/暂停判定在帧内完成（而非滚动事件里）：内容增长只会增大 scrollHeight、
 * 不改变 scrollTop，因此"scrollTop 小于上次程序化落点"只可能来自用户滚动或
 * 内容收缩后的浏览器钳制，再用距底距离区分二者——判定与内容增长速率完全
 * 解耦，不存在高速输出下误判暂停的时序竞态
 */
function startStickScroll(): void {
  if (stickRafId !== null) return
  const tick = (): void => {
    const el = messagesEl.value
    if (el) {
      const distance = el.scrollHeight - el.scrollTop - el.clientHeight
      if (stickToBottom) {
        if (lastPinnedTop >= 0 && el.scrollTop < lastPinnedTop - 1 && distance > STICK_THRESHOLD) {
          // 用户主动上滚脱离底部：暂停跟随
          stickToBottom = false
        } else {
          el.scrollTop = el.scrollHeight
          lastPinnedTop = el.scrollTop
        }
      } else if (distance < STICK_THRESHOLD) {
        // 用户滚回底部：恢复跟随
        stickToBottom = true
        el.scrollTop = el.scrollHeight
        lastPinnedTop = el.scrollTop
      }
    }
    stickRafId = requestAnimationFrame(tick)
  }
  stickRafId = requestAnimationFrame(tick)
}

function stopStickScroll(): void {
  if (stickRafId !== null) {
    cancelAnimationFrame(stickRafId)
    stickRafId = null
  }
}

/**
 * 滚动到底部。
 * @param force true 表示无视贴底状态强制滚动并恢复跟随（切换会话/发送新消息）
 */
function scrollToBottom(force = false): void {
  if (force) stickToBottom = true
  else if (!stickToBottom) return
  void nextTick(() => {
    const el = messagesEl.value
    if (el) {
      el.scrollTop = el.scrollHeight
      lastPinnedTop = el.scrollTop
    }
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
    if (msg.renderedReasoningLen < msg.reasoning.length) {
      msg.renderedReasoningLen = Math.min(
        msg.reasoning.length,
        msg.renderedReasoningLen + typeStep(msg.reasoning.length - msg.renderedReasoningLen),
      )
    }
    if (msg.renderedLen < msg.content.length) {
      msg.renderedLen = Math.min(
        msg.content.length,
        msg.renderedLen + typeStep(msg.content.length - msg.renderedLen),
      )
    }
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

// ==================== 思考实时计时 ====================

/** 思考计时器句柄，null 表示未运行（同一时刻只有一个流式连接，模块级即可） */
let thinkTimer: number | null = null
/** 思考开始时间戳（首个思考增量到达时刻），null 表示尚未开始思考 */
let reasoningStartAt: number | null = null

/** 思考期间每 500ms 更新一次已耗时，实现"思考中（已 X 秒）"的实时累加 */
function startThinkTicker(): void {
  if (thinkTimer !== null) return
  thinkTimer = window.setInterval(() => {
    const msg = streamingAssistant
    if (msg && reasoningStartAt !== null && !msg.content) {
      msg.thinkMs = Date.now() - reasoningStartAt
    }
  }, 500)
}

function stopThinkTicker(): void {
  if (thinkTimer !== null) {
    clearInterval(thinkTimer)
    thinkTimer = null
  }
}

// ==================== 会话列表交互 ====================

/** 进入页面时从后端加载会话列表；失败不阻塞主界面，侧栏展示空态 */
async function loadConversations(): Promise<void> {
  loadingList.value = true
  try {
    const list = await listConversations()
    conversations.value = list.map((c) => ({ ...c, messages: [], historyLoaded: false }))
    // 刷新恢复：URL 带会话 ID 时校验其有效性，命中则加载历史，无效则回新建会话页
    const rid = routeId.value
    if (rid) {
      const conv = conversations.value.find((c) => c.id === rid)
      if (conv) {
        void loadHistory(conv)
      } else {
        router.replace('/')
      }
    }
  } catch {
    conversations.value = []
  } finally {
    loadingList.value = false
  }
}

// 未登录时不发起会话列表请求，登录成功后由 currentUser watcher 加载
onMounted(() => {
  if (isLoggedIn.value) void loadConversations()
  window.addEventListener('keydown', onGlobalKeydown)
})

/** 登录态变化：登录成功加载会话列表（并校验 URL 会话归属）；退出清空数据回空态 */
watch(currentUser, (user, prev) => {
  if (user && !prev) {
    void loadConversations()
  } else if (!user && prev) {
    conversations.value = []
    activeId.value = null
    if (route.path !== '/') router.replace('/')
  }
})

/** 开始新对话：回到根路由空态，会话在首次发送时才真正创建 */
function newConversation(): void {
  if (streaming.value) return
  // 已在根路由时直接清空（push 同路径不会触发路由 watcher）
  if (route.path === '/') {
    activeId.value = null
  } else {
    router.push('/')
  }
}

/**
 * 切换会话：路由跳转到 /conversation/:id，由路由 watcher 同步激活与历史加载；
 * 流式输出中禁止切换，避免更新错乱
 */
function switchConversation(conv: ConversationItem): void {
  if (streaming.value || conv.id === activeId.value) return
  router.push(`/conversation/${conv.id}`)
}

// ==================== 聊天历史回显 ====================

/** 后端历史消息转前端消息模型：历史消息直接完整渲染，无打字机 */
function mapHistoryMessage(m: MessageVO): ChatMessage {
  return {
    id: m.id,
    role: m.role === 'user' ? 'user' : 'assistant',
    content: m.content ?? '',
    reasoning: m.reasoningContent ?? '',
    reasoningOpen: false,
    status: 'done',
    renderedLen: (m.content ?? '').length,
    renderedReasoningLen: (m.reasoningContent ?? '').length,
    // 历史思考耗时来自后端落库值（秒 → 毫秒），页面刷新后不丢失
    thinkMs: m.reasoningTime != null && m.reasoningTime > 0 ? m.reasoningTime * 1000 : null,
    // 回显当前登录用户的反馈状态（刷新后不丢失）
    feedback: m.feedback === 1 ? 'up' : m.feedback === -1 ? 'down' : null,
  }
}

/** 拉取会话聊天历史；失败保持空态，historyLoaded 不置位以便下次点击重试 */
async function loadHistory(conv: ConversationItem): Promise<void> {
  try {
    const history = await listMessages(conv.id)
    conv.messages = history.map(mapHistoryMessage)
    conv.historyLoaded = true
    scrollToBottom(true)
  } catch {
    // 加载失败保持空态
  }
}

/**
 * 路由 → 状态同步：刷新、前进、后退时从 URL 恢复当前会话。
 * URL 无会话 ID 时进入新建会话空态（仅此场景默认空态）
 */
watch(routeId, (id) => {
  if (streaming.value) {
    // 流式输出中禁止切换，回退 URL 与当前会话保持一致
    if (id !== activeId.value) {
      router.replace(activeId.value ? `/conversation/${activeId.value}` : '/')
    }
    return
  }
  activeId.value = id
  if (id) {
    // 会话列表可能尚未加载完（刷新直入场景），加载完后由 loadConversations 兜底
    const conv = conversations.value.find((c) => c.id === id)
    if (conv && !conv.historyLoaded) {
      void loadHistory(conv)
    }
  }
}, { immediate: true })

// ==================== 重命名与删除 ====================

/** 正在重命名的会话 ID，null 表示无重命名操作 */
const editingId = ref<string | null>(null)
const editingTitle = ref('')
const renameInputEl = ref<HTMLInputElement | null>(null)

/** 函数式 ref：v-for 内的字符串 ref 会被 Vue 收集为数组，需显式赋值保证拿到单个元素 */
function setRenameInputEl(el: unknown): void {
  renameInputEl.value = el as HTMLInputElement | null
}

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

/** 待确认删除的会话（弹窗数据源），null 表示弹窗关闭 */
const deleteTarget = ref<ConversationItem | null>(null)

/** 点击删除按钮：打开居中确认弹窗（替代原生 window.confirm） */
function requestDelete(conv: ConversationItem): void {
  if (streaming.value || !conv.id) return
  deleteTarget.value = conv
}

function cancelDelete(): void {
  deleteTarget.value = null
}

/** 弹窗确认删除：成功后移出列表，若删除的是当前会话则切回空态 */
async function confirmDelete(): Promise<void> {
  const conv = deleteTarget.value
  if (!conv?.id) {
    deleteTarget.value = null
    return
  }
  try {
    await deleteConversation(conv.id)
    conversations.value = conversations.value.filter((c) => c.id !== conv.id)
    if (activeId.value === conv.id) {
      // 删除的是当前会话：回根路由空态，由路由 watcher 清空激活态
      router.replace('/')
    }
  } catch {
    // 删除失败保持列表不变
  } finally {
    deleteTarget.value = null
  }
}

// ==================== 会话标题（内容区左上角展示与重命名） ====================

/** 内容区左上角标题是否处于编辑态 */
const headerEditing = ref(false)
const headerEditingTitle = ref('')
const headerRenameEl = ref<HTMLInputElement | null>(null)

/** 点击标题进入编辑态；流式输出中或会话未落库（无 ID）时不可编辑 */
function startHeaderRename(): void {
  if (streaming.value || !activeConversation.value?.id) return
  headerEditingTitle.value = activeConversation.value.title
  headerEditing.value = true
  void nextTick(() => headerRenameEl.value?.focus())
}

function cancelHeaderRename(): void {
  headerEditing.value = false
}

/** 提交重命名：标题为空或未变化时视为取消，成功后同步侧栏列表项标题 */
async function confirmHeaderRename(): Promise<void> {
  const conv = activeConversation.value
  const title = headerEditingTitle.value.trim()
  headerEditing.value = false
  if (!conv?.id || !title || title === conv.title) return
  try {
    await renameConversation(conv.id, title)
    conv.title = title
  } catch {
    // 重命名失败保持原标题
  }
}

// ==================== 流式对话 ====================

function sendMessage(): void {
  const text = input.value.trim()
  if (!text || streaming.value) return

  // 未登录：弹出登录弹窗，不发起对话；输入内容保留，登录后可直接继续发送
  if (!isLoggedIn.value) {
    openLoginModal()
    return
  }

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

  const userMsg = reactive<ChatMessage>({ role: 'user', content: text, reasoning: '', reasoningOpen: false, status: 'done', renderedLen: 0, renderedReasoningLen: 0, thinkMs: null })
  conv.messages.push(userMsg)
  const assistant = reactive<ChatMessage>({ role: 'assistant', content: '', reasoning: '', reasoningOpen: false, status: 'streaming', renderedLen: 0, renderedReasoningLen: 0, thinkMs: null })
  conv.messages.push(assistant)

  input.value = ''
  streaming.value = true
  terminalReceived = false
  streamingConversation = conv
  streamingAssistant = assistant
  reasoningStartAt = null
  // 新消息从底部开始输出：强制回底并启动逐帧贴底跟随
  scrollToBottom(true)
  startStickScroll()
  startTypewriter()

  const finalize = (status: MessageStatus) => {
    // 打字机收尾：剩余未渲染内容一次性补齐，避免定格式截断
    assistant.renderedReasoningLen = assistant.reasoning.length
    assistant.renderedLen = assistant.content.length
    stopThinkTicker()
    stopStickScroll()
    // 本地计时兜底：取消/断线等收不到 finish 事件时，用本地已累计的值收尾
    if (assistant.reasoning && assistant.thinkMs == null && reasoningStartAt !== null) {
      assistant.thinkMs = Date.now() - reasoningStartAt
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
        // 首个事件：回填会话 ID（含新增会话），标题不随 meta 下发，
        // 缺失时兜底展示为"新对话"，最终标题由 finish 事件回填。
        // 新会话创建时 activeId 暂存空串，这里同步为后端真实 ID 并写入 URL，
        // 使刷新后能停留在该会话消息页
        conv!.id = e.conversationId
        if (!conv!.title) conv!.title = '新对话'
        if (activeId.value === '') {
          activeId.value = e.conversationId
          router.replace(`/conversation/${e.conversationId}`)
        }
      },
      onReasoning(e) {
        // 首个思考增量：记录思考起点并启动实时计时
        if (reasoningStartAt === null) {
          reasoningStartAt = Date.now()
          startThinkTicker()
        }
        // 思考开始时自动展开思考块，实时展示思考过程
        if (!assistant.content && !assistant.reasoningOpen) {
          assistant.reasoningOpen = true
        }
        assistant.reasoning += e.content
      },
      onMessage(e) {
        // 正文开始输出：停止实时计时并结算本地思考用时，自动收起思考块
        if (assistant.reasoning && reasoningStartAt !== null) {
          stopThinkTicker()
          if (assistant.thinkMs == null) {
            assistant.thinkMs = Date.now() - reasoningStartAt
          }
        }
        if (assistant.reasoning && assistant.reasoningOpen) {
          assistant.reasoningOpen = false
        }
        assistant.content += e.content
      },
      onFinish(e) {
        terminalReceived = true
        closeStream()
        stopThinkTicker()
        // 回填本次 assistant 回复的消息 ID，点赞点踩同步依赖该 ID
        assistant.id = e.messageId
        // 用 LLM 生成的最终标题更新列表
        if (e.title) conv!.title = e.title
        // 思考耗时以本地计时器为准（正文首增量时已结算），finish 事件不再携带该字段；
        // 此处兜底覆盖"思考后未收到正文"的边界场景
        if (assistant.reasoning && assistant.thinkMs == null && reasoningStartAt !== null) {
          assistant.thinkMs = Date.now() - reasoningStartAt
        }
        // 记录本次回复的真实 token 用量（SSE finish 事件携带，仅本次会话内展示）
        assistant.usage = {
          promptTokens: e.promptTokens ?? null,
          completionTokens: e.completionTokens ?? null,
          totalTokens: e.totalTokens ?? 0,
        }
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
      onCanceled(e) {
        terminalReceived = true
        closeStream()
        // 取消收尾同样落库了半截回复，回填消息 ID 供点赞点踩同步
        assistant.id = e.messageId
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

onBeforeUnmount(() => {
  closeStream()
  stopThinkTicker()
  stopStickScroll()
  window.removeEventListener('keydown', onGlobalKeydown)
  // 清理导航指示器的滚动防抖定时器
  if (navScrollTimer !== null) {
    clearTimeout(navScrollTimer)
    navScrollTimer = null
  }
  // 清理复制图标复位的定时器
  if (copiedTimer !== null) {
    clearTimeout(copiedTimer)
    copiedTimer = null
  }
})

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

// ==================== 输入框自动增高 ====================

const composerInputEl = ref<HTMLTextAreaElement | null>(null)

/** 输入框最大高度（像素），超出后内部滚动 */
const COMPOSER_MAX_HEIGHT = 160

/** 内容变化后按 scrollHeight 自适应增高，封顶 160px 后内部滚动 */
function autoResizeComposer(): void {
  const el = composerInputEl.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = `${Math.min(el.scrollHeight, COMPOSER_MAX_HEIGHT)}px`
}

watch(input, () => void nextTick(autoResizeComposer))

// ==================== 快捷场景 ====================

interface Scenario {
  title: string
  desc: string
  prompt: string
}

/** 欢迎页 2x2 快捷场景卡片，点击后自动填入示例问题 */
const scenarios: Scenario[] = [
  {
    title: '知识库智能问答',
    desc: '基于已上传文档精准回答，支持答案溯源',
    prompt: '请根据知识库中的文档，回答公司的报销流程和标准是什么，并给出信息来源。',
  },
  {
    title: '文档总结与提炼',
    desc: '快速浓缩长文档，提取核心要点与结论',
    prompt: '请总结知识库中项目需求文档的核心内容，按模块列出关键要点。',
  },
  {
    title: '跨文档对比分析',
    desc: '多文档横向对比，定位差异与风险点',
    prompt: '请对比知识库中新旧两版合同的主要条款差异，并指出需要注意的风险点。',
  },
  {
    title: '知识库使用指南',
    desc: '了解文档入库、检索与引用的工作原理',
    prompt: '请说明灵枢知识库的工作原理：文档是如何解析、分块并向量化入库的？',
  },
]

/** 点击快捷卡片：填入示例问题并聚焦输入框 */
function applyScenario(prompt: string): void {
  input.value = prompt
  void nextTick(() => {
    autoResizeComposer()
    composerInputEl.value?.focus()
  })
}

// ==================== 全局快捷键 ====================

/** ⌘K / Ctrl+K 快捷开启新对话（与侧栏按钮右侧的 kbd 提示对应） */
function onGlobalKeydown(e: KeyboardEvent): void {
  if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    newConversation()
  }
}

// ==================== 侧栏收起与用户菜单 ====================

/** 侧栏是否收起 */
const collapsed = ref(false)

/** 管理后台在新标签页打开，不打断当前对话界面 */
function openAdmin(): void {
  window.open('/admin', '_blank')
}

// ==================== 会话按时间分组 ====================

interface ConversationGroup {
  label: string
  items: ConversationItem[]
}

/** 解析后端 createTime；空值或无法解析时按当前时间处理（如刚创建的新会话） */
function parseCreateTime(time: string): number {
  if (!time) return Date.now()
  const t = new Date(time.replace(' ', 'T')).getTime()
  return Number.isNaN(t) ? Date.now() : t
}

/** 按 今天/昨天/7天内/更早 分组展示；后端列表已按创建时间倒序 */
const groupedConversations = computed<ConversationGroup[]>(() => {
  const now = new Date()
  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
  const dayMs = 24 * 60 * 60 * 1000
  const bounds: Array<{ label: string; from: number }> = [
    { label: '今天', from: startOfToday },
    { label: '昨天', from: startOfToday - dayMs },
    { label: '7天内', from: startOfToday - 7 * dayMs },
    { label: '更早', from: Number.NEGATIVE_INFINITY },
  ]
  const buckets = new Map<string, ConversationItem[]>(bounds.map((b) => [b.label, []]))
  for (const conv of conversations.value) {
    const t = parseCreateTime(conv.createTime)
    const label = bounds.find((b) => t >= b.from)!.label
    buckets.get(label)!.push(conv)
  }
  return bounds
    .filter((b) => (buckets.get(b.label)?.length ?? 0) > 0)
    .map((b) => ({ label: b.label, items: buckets.get(b.label)! }))
})

// ==================== 用户消息导航指示器 ====================

/** 短对话判定阈值：当前会话消息条目总数低于该值（不足三轮问答）时隐藏导航指示器 */
const NAV_MIN_MESSAGES = 6

/** 检测逻辑位于渲染导航指示器之前：computed 先行判定，v-if 直接消费，天然先于组件渲染 */
const navVisible = computed(() => currentMessages.value.length >= NAV_MIN_MESSAGES)

/** 当前会话中的用户消息索引（消息下标 + 内容标题） */
const userMessages = computed(() => {
  const list: Array<{ index: number; content: string }> = []
  currentMessages.value.forEach((msg, i) => {
    if (msg.role === 'user') list.push({ index: i, content: msg.content })
  })
  return list
})

/** 指示器悬浮展开状态 */
const navHover = ref(false)

/** 视口当前停留在第几条用户消息（userMessages 下标，-1 表示未进入任何区间） */
const activeNavIndex = ref(-1)

/** 滚动防抖定时器句柄 */
let navScrollTimer: number | null = null

/** 滚动事件：防抖（100ms）刷新导航指示器激活态，避免高频滚动下重复布局探测。
 * 贴底/暂停判定不在此处做——高速流式下事件派发滞后于内容增长，几何值判定
 * 存在误判暂停的时序竞态，统一由 rAF 逐帧循环判定 */
function onMessagesScroll(): void {
  if (navScrollTimer !== null) clearTimeout(navScrollTimer)
  navScrollTimer = window.setTimeout(() => {
    navScrollTimer = null
    updateActiveNav()
  }, 100)
}

/** 激活规则：视口顶部上方最近的一条用户消息（含已滚出视口顶部的） */
function updateActiveNav(): void {
  const container = messagesEl.value
  const rows = container?.querySelectorAll<HTMLElement>('.msg-row.user')
  if (!container || !rows || !rows.length) {
    activeNavIndex.value = -1
    return
  }
  const containerTop = container.getBoundingClientRect().top
  let active = -1
  rows.forEach((row, i) => {
    if (row.getBoundingClientRect().top - containerTop <= 120) active = i
  })
  activeNavIndex.value = active
}

/** 会话切换或消息条数变化（新发送/历史加载）后等 DOM 渲染完再刷新激活态 */
watch(
  () => [activeId.value, currentMessages.value.length] as const,
  () => void nextTick(updateActiveNav),
)

/** 点击导航项：手动定位到对应用户消息。
 *  不能用 scrollIntoView：它会连带滚动所有可滚动祖先（含 overflow:hidden 的对话区），
 *  把输入框与顶部按钮/标题整体顶出视口，因此只设置消息列表自身的滚动位置 */
function scrollToUserMessage(index: number): void {
  const container = messagesEl.value
  const row = container?.querySelector<HTMLElement>(`.msg-row[data-index="${index}"]`)
  if (!container || !row) return
  // 兜底复位历史版本可能残留的对话区滚动偏移
  const area = chatAreaEl.value
  if (area && area.scrollTop !== 0) area.scrollTop = 0
  container.scrollTo({ top: Math.max(0, row.offsetTop - 8), behavior: 'smooth' })
}

// ==================== 消息操作（复制 / 反馈 / token 用量） ====================

/** 刚复制成功的消息下标（图标短暂切换为对勾） */
const copiedIndex = ref<number | null>(null)
let copiedTimer: number | null = null

/** 复制消息完整内容到剪贴板，成功后图标切换对勾 1.5 秒 */
async function copyMessage(msg: ChatMessage, index: number): Promise<void> {
  try {
    await navigator.clipboard.writeText(msg.content)
    copiedIndex.value = index
    if (copiedTimer !== null) clearTimeout(copiedTimer)
    copiedTimer = window.setTimeout(() => {
      copiedIndex.value = null
      copiedTimer = null
    }, 1500)
  } catch {
    // 剪贴板不可用时静默忽略
  }
}

/** 点赞/点踩：与后端同步（互斥切换，再点一次取消）；乐观更新，失败回滚；请求中忽略重复点击 */
async function toggleFeedback(msg: ChatMessage, value: 'up' | 'down', e: Event): Promise<void> {
  // 防重复：上一次反馈请求未结束时忽略本次点击；无消息 ID（尚未落库回填）时不可反馈
  if (msg.feedbackPending || !msg.id) return
  const prev = msg.feedback ?? null
  const next = prev === value ? null : value

  // 点击动效：移除类后强制重排再重加，保证快速连点也能重新播放动画
  const btn = e.currentTarget as HTMLElement | null
  if (btn) {
    btn.classList.remove('pop')
    void btn.offsetWidth
    btn.classList.add('pop')
  }

  msg.feedbackPending = true
  msg.feedback = next // 乐观更新，请求失败回滚
  try {
    // 取消反馈（再点一次）时仍调用当前已选状态对应的接口，后端同类型再调一次即删除
    const target = next ?? (prev as 'up' | 'down')
    await (target === 'up' ? likeMessage(msg.id) : dislikeMessage(msg.id))
  } catch {
    msg.feedback = prev
  } finally {
    msg.feedbackPending = false
  }
}

/** 点击动效结束后移除动画类，确保下一次点击可重新触发 */
function onFeedbackAnimationEnd(e: Event): void {
  ;(e.currentTarget as HTMLElement | null)?.classList.remove('pop')
}

/** token 用量气泡展开的消息下标（再次点击收起） */
const tokenOpenIndex = ref<number | null>(null)

// ==================== 退出登录 ====================

const loggingOut = ref(false)

async function handleLogout(): Promise<void> {
  if (loggingOut.value) return
  loggingOut.value = true
  try {
    await logout()
    // currentUser 置空后由其 watcher 清空会话数据并回新建会话空态
  } catch {
    // 登出是本地幂等操作：无论后端结果如何都清除本地登录态，避免 token 过期后卡死
    clearSession()
    loggingOut.value = false
  }
}
</script>

<template>
  <div class="home">
    <div class="home-body">
      <!-- 左侧会话列表 -->
      <aside class="sidebar" :class="{ collapsed }">
        <div class="sidebar-inner">
          <div class="sidebar-top">
            <button class="brand" title="回到新对话" @click="newConversation">
              <img class="brand-logo-img" :src="logoUrl" alt="" />
              <span class="brand-name">灵枢</span>
              <span class="brand-badge">AI</span>
            </button>
          </div>

          <button class="new-chat-btn" :disabled="streaming" @click="newConversation">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
              <circle cx="12" cy="12" r="9" />
              <line x1="12" y1="8.5" x2="12" y2="15.5" />
              <line x1="8.5" y1="12" x2="15.5" y2="12" />
            </svg>
            <span class="new-chat-text">开启新对话</span>
            <span class="kbd">⌘K</span>
          </button>

          <div class="conv-list">
            <template v-for="group in groupedConversations" :key="group.label">
              <div class="group-label">
                <span>{{ group.label }}</span>
              </div>
              <div
                v-for="conv in group.items"
                :key="conv.id || conv.title"
                class="conv-item"
                :class="{ active: conv.id === activeId, disabled: streaming && conv.id !== activeId }"
                :title="conv.title"
                @click="switchConversation(conv)"
              >
                <svg class="conv-icon" viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
                </svg>
                <input
                  v-if="editingId === conv.id"
                  :ref="setRenameInputEl"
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
                    <button class="conv-action" title="重命名" @click.stop="startRename(conv)">
                      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M17 3a2.828 2.828 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5L17 3z" /></svg>
                    </button>
                    <button class="conv-action" title="删除" @click.stop="requestDelete(conv)">
                      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h18" /><path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" /><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6" /></svg>
                    </button>
                  </span>
                </template>
              </div>
            </template>
            <div v-if="!conversations.length" class="conv-empty">
              {{ loadingList ? '加载中…' : '暂无会话' }}
            </div>
          </div>

          <!-- 用户信息 + 菜单（未登录时展示登录入口） -->
          <div class="sidebar-footer">
            <button v-if="!isLoggedIn" class="login-entry" @click="openLoginModal">
              <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                <circle cx="12" cy="8" r="4" />
                <path d="M4 20c0-3.3 3.6-5.5 8-5.5s8 2.2 8 5.5" />
              </svg>
              登录
            </button>
            <template v-else>
              <button class="admin-entry" @click="openAdmin">
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="3" y="3" width="7" height="7" rx="1.5" />
                  <rect x="14" y="3" width="7" height="7" rx="1.5" />
                  <rect x="3" y="14" width="7" height="7" rx="1.5" />
                  <rect x="14" y="14" width="7" height="7" rx="1.5" />
                </svg>
                管理系统
              </button>
              <div class="user-card">
                <div class="user-entry">
                  <img v-if="avatar" class="avatar" :src="avatar" alt="头像" />
                  <span v-else class="avatar avatar-fallback">{{ username.slice(0, 1) }}</span>
                  <span class="user-meta">
                    <span class="username">{{ username }}</span>
                    <span class="user-sub">管理员</span>
                  </span>
                </div>
                <!-- 悬浮菜单：悬停/聚焦用户卡片时平滑展示 -->
                <div class="user-pop" role="menu" aria-label="用户菜单">
                  <button class="menu-item" :disabled="loggingOut" @click="handleLogout">
                    <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                      <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
                      <path d="M16 17l5-5-5-5" />
                      <line x1="21" y1="12" x2="9" y2="12" />
                    </svg>
                    {{ loggingOut ? '退出中…' : '退出登录' }}
                  </button>
                </div>
              </div>
            </template>
          </div>
        </div>
      </aside>

      <!-- 右侧对话区 -->
      <main ref="chatAreaEl" class="chat-area" :class="{ 'is-empty': !currentMessages.length }">
        <!-- 侧栏折叠按钮：固定在内容区左上角 -->
        <button class="collapse-btn" :title="collapsed ? '展开侧栏' : '收起侧栏'" @click="collapsed = !collapsed">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
            <line x1="4" y1="7" x2="20" y2="7" />
            <line x1="4" y1="12" x2="20" y2="12" />
            <line x1="4" y1="17" x2="20" y2="17" />
          </svg>
        </button>

        <!-- 当前会话标题：点击就地重命名 -->
        <div v-if="currentMessages.length && activeConversation" class="conv-title-bar">
          <input
            v-if="headerEditing"
            ref="headerRenameEl"
            v-model="headerEditingTitle"
            class="conv-title-input"
            @keydown.enter.prevent="confirmHeaderRename"
            @keydown.esc.prevent="cancelHeaderRename"
            @blur="confirmHeaderRename"
          />
          <button v-else class="conv-title-text" title="点击修改标题" @click="startHeaderRename">
            <span class="conv-title-label">{{ activeConversation.title || '新对话' }}</span>
            <svg class="conv-title-edit-icon" viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <path d="M17 3a2.828 2.828 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5L17 3z" />
            </svg>
          </button>
        </div>

        <!-- 欢迎页空状态 -->
        <div v-if="!currentMessages.length" class="welcome">
          <div class="welcome-badge">
            <img :src="logoUrl" alt="灵枢" />
          </div>
          <h1 class="welcome-title">你好，我是 <span class="grad-text">灵枢</span></h1>
          <p class="welcome-sub">基于知识库的智能问答，支持文档检索、答案溯源与深度推理</p>
        </div>

        <!-- 消息列表 -->
        <div v-else ref="messagesEl" class="messages" @scroll.passive="onMessagesScroll">
          <div
            v-for="(msg, i) in currentMessages"
            :key="i"
            class="msg-row"
            :class="msg.role"
            :data-index="i"
          >
            <img v-if="msg.role === 'assistant'" class="ai-avatar" :src="logoUrl" alt="" />
            <div class="msg-main">
              <div class="bubble">
                <!-- 思考过程块（可折叠） -->
                <div
                  v-if="msg.role === 'assistant' && msg.reasoning"
                  class="reasoning"
                  :class="{ open: msg.reasoningOpen }"
                >
                  <div class="reasoning-head" @click="msg.reasoningOpen = !msg.reasoningOpen">
                    <span class="reasoning-label" :class="{ thinking: msg.status === 'streaming' && !msg.content }">
                      <svg class="reasoning-icon" viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                        <path d="M12 3l1.9 5.1a2 2 0 0 0 1.2 1.2L20 11l-4.9 1.9a2 2 0 0 0-1.2 1.2L12 19l-1.9-4.9a2 2 0 0 0-1.2-1.2L4 11l4.9-1.7a2 2 0 0 0 1.2-1.2L12 3z" />
                      </svg>
                      <template v-if="msg.status === 'streaming' && !msg.content">正在深度思考{{ msg.thinkMs != null ? `（${formatThinkTime(msg)} 秒）` : '...' }}</template>
                      <template v-else>已深度思考<template v-if="msg.thinkMs != null">（用时 {{ formatThinkTime(msg) }} 秒）</template></template>
                    </span>
                    <span class="reasoning-arrow">▾</span>
                  </div>
                  <div v-show="msg.reasoningOpen" class="reasoning-body" :class="{ streaming: msg.status === 'streaming' && !msg.content }">{{ msg.reasoning.slice(0, msg.renderedReasoningLen) }}</div>
                </div>
                <!-- 正文（打字机逐字渲染）：用户消息纯文本气泡，AI 消息 Markdown 白卡排版 -->
                <div class="msg-content">
                  <template v-if="msg.role === 'user'">{{ msg.content }}</template>
                  <template v-else-if="msg.content"><div class="markdown-body" :class="{ streaming: msg.status === 'streaming' }" v-html="renderMarkdown(msg.content.slice(0, msg.renderedLen))"></div></template>
                  <template v-else-if="msg.status === 'streaming' && !msg.reasoning"><span class="thinking-dots"><span class="dot"></span><span class="dot"></span><span class="dot"></span></span></template>
                </div>
              </div>

              <!-- 消息操作区：复制 / 点赞点踩 / token 用量（流式输出中隐藏） -->
              <div v-if="msg.role === 'user' || msg.status !== 'streaming'" class="msg-actions">
                <button class="msg-action-btn" :title="copiedIndex === i ? '已复制' : '复制'" @click="copyMessage(msg, i)">
                  <svg v-if="copiedIndex === i" viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6L9 17l-5-5" /></svg>
                  <svg v-else viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="11" height="11" rx="2" /><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" /></svg>
                </button>
                <template v-if="msg.role === 'assistant'">
                  <button class="msg-action-btn" :class="{ active: msg.feedback === 'up' }" title="点赞" @click="toggleFeedback(msg, 'up', $event)" @animationend="onFeedbackAnimationEnd">
                    <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 9V5a3 3 0 0 0-3-3l-4 9v11h11.28a2 2 0 0 0 2-1.7l1.38-9a2 2 0 0 0-2-2.3zM7 22H4a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2h3" /></svg>
                  </button>
                  <button class="msg-action-btn" :class="{ active: msg.feedback === 'down' }" title="点踩" @click="toggleFeedback(msg, 'down', $event)" @animationend="onFeedbackAnimationEnd">
                    <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M10 15v4a3 3 0 0 0 3 3l4-9V2h-11.28a2 2 0 0 0-2 1.7l-1.38 9a2 2 0 0 0 2 2.3zM17 2h3a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-3" /></svg>
                  </button>
                  <span v-if="msg.usage" class="token-wrap">
                    <button class="msg-action-btn" title="token 用量" @click="tokenOpenIndex = tokenOpenIndex === i ? null : i">
                      <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><ellipse cx="12" cy="5" rx="9" ry="3" /><path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3" /><path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5" /></svg>
                    </button>
                    <span v-if="tokenOpenIndex === i" class="token-tip">
                      Prompt {{ msg.usage.promptTokens ?? '-' }} · 输出 {{ msg.usage.completionTokens ?? '-' }} · 总计 {{ msg.usage.totalTokens }} tokens
                    </span>
                  </span>
                </template>
              </div>
            </div>
          </div>
        </div>

        <!-- 右侧用户消息导航指示器：短对话时隐藏，常态短横线，悬浮展开标题面板 -->
        <Transition name="nav-fade">
          <div
            v-if="navVisible"
            class="msg-nav"
            :class="{ expanded: navHover }"
            @mouseenter="navHover = true"
            @mouseleave="navHover = false"
          >
            <button
              v-for="(item, i) in userMessages"
              :key="item.index"
              class="nav-item"
              :class="{ active: i === activeNavIndex }"
              :title="item.content"
              @click="scrollToUserMessage(item.index)"
            >
              <span class="nav-text">{{ item.content }}</span>
              <span class="nav-line"></span>
            </button>
          </div>
        </Transition>

        <!-- 输入框：空态居中，对话时固定底部 -->
        <div class="composer">
          <textarea
            ref="composerInputEl"
            v-model="input"
            class="composer-input"
            rows="1"
            placeholder="输入你的问题，Enter 发送，Shift + Enter 换行..."
            @keydown="onKeydown"
          ></textarea>
          <div class="composer-bar">
            <div class="composer-tools">
              <button class="tool-capsule" :class="{ on: deepThink }" :disabled="streaming" @click="toggleDeepThink">
                <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M12 3l1.9 5.1a2 2 0 0 0 1.2 1.2L20 11l-4.9 1.9a2 2 0 0 0-1.2 1.2L12 19l-1.9-4.9a2 2 0 0 0-1.2-1.2L4 11l4.9-1.7a2 2 0 0 0 1.2-1.2L12 3z" />
                </svg>
                深度思考
                <span class="capsule-dot"></span>
              </button>
            </div>
            <div class="composer-send">
              <span v-if="!streaming" class="send-hint">Enter 发送</span>
              <button v-if="!streaming" class="send-btn" :disabled="!input.trim()" @click="sendMessage">
                发送
                <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                  <line x1="12" y1="19" x2="12" y2="5" />
                  <path d="M5 12l7-7 7 7" />
                </svg>
              </button>
              <button v-else class="stop-btn" @click="handleStop">
                <svg viewBox="0 0 24 24" width="13" height="13" fill="currentColor">
                  <rect x="6" y="6" width="12" height="12" rx="2" />
                </svg>
                停止
              </button>
            </div>
          </div>
        </div>

        <!-- 快捷场景卡片（仅欢迎页展示） -->
        <div v-if="!currentMessages.length" class="scene-grid">
          <button v-for="(s, idx) in scenarios" :key="s.title" class="scene-card" :class="`scene-${idx}`" @click="applyScenario(s.prompt)">
            <span class="scene-icon">
              <svg v-if="idx === 0" viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7" /><path d="M21 21l-4.3-4.3" /></svg>
              <svg v-else-if="idx === 1" viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" /><path d="M14 2v6h6" /><line x1="9" y1="13" x2="15" y2="13" /><line x1="9" y1="17" x2="13" y2="17" /></svg>
              <svg v-else-if="idx === 2" viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="16" rx="2" /><line x1="12" y1="4" x2="12" y2="20" /><line x1="6" y1="9" x2="9" y2="9" /><line x1="6" y1="13" x2="9" y2="13" /><line x1="15" y1="9" x2="18" y2="9" /><line x1="15" y1="13" x2="18" y2="13" /></svg>
              <svg v-else viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M2 4h6a4 4 0 0 1 4 4v12a3 3 0 0 0-3-3H2z" /><path d="M22 4h-6a4 4 0 0 0-4 4v12a3 3 0 0 1 3-3h7z" /></svg>
            </span>
            <span class="scene-text">
              <span class="scene-title">{{ s.title }}</span>
              <span class="scene-desc">{{ s.desc }}</span>
            </span>
          </button>
        </div>
      </main>
    </div>

    <!-- 删除确认弹窗：遮罩点击取消，弹窗水平垂直居中，背景高斯模糊 -->
    <Transition name="dialog">
      <div v-if="deleteTarget" class="dialog-overlay" @click.self="cancelDelete">
        <div class="dialog" role="alertdialog" aria-modal="true">
          <div class="dialog-title">删除后，该对话将不可恢复</div>
          <div class="dialog-desc">删除的对话不会保留任何记录，请谨慎操作</div>
          <div class="dialog-actions">
            <button class="dialog-btn cancel" @click="cancelDelete">取消</button>
            <button class="dialog-btn confirm" @click="confirmDelete">确认删除</button>
          </div>
        </div>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.home {
  display: flex;
  height: 100vh;
  background: #f8f9fc;
  font-family: 'Inter', 'PingFang SC', 'Microsoft YaHei', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif;
}

.home-body {
  flex: 1;
  display: flex;
  min-height: 0;
  min-width: 0;
}

/* ==================== 侧栏 ==================== */

.sidebar {
  width: 268px;
  flex-shrink: 0;
  overflow: hidden;
  background: rgba(255, 255, 255, 0.78);
  backdrop-filter: blur(20px);
  -webkit-backdrop-filter: blur(20px);
  border-right: 1px solid rgba(226, 232, 240, 0.7);
  transition: width 0.25s ease;
}

.sidebar.collapsed {
  width: 0;
  border-right-color: transparent;
}

.sidebar-inner {
  width: 268px;
  height: 100%;
  display: flex;
  flex-direction: column;
  padding: 14px 12px 12px;
  box-sizing: border-box;
}

.sidebar-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  padding: 0 2px;
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
}

.brand-logo-img {
  width: 32px;
  height: 32px;
  flex: none;
  border-radius: 9px;
  box-shadow: 0 4px 10px rgba(99, 102, 241, 0.28);
}

.brand-name {
  font-size: 17px;
  font-weight: 700;
  color: #0f172a;
  letter-spacing: 0.5px;
}

.brand-badge {
  font-size: 10px;
  font-weight: 600;
  line-height: 1;
  color: #6366f1;
  background: #eef2ff;
  border-radius: 999px;
  padding: 3px 6px;
}

.avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  object-fit: cover;
}

.avatar-fallback {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  font-size: 14px;
}

.user-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.username {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #0f172a;
  font-size: 13px;
  font-weight: 600;
}

.user-sub {
  font-size: 12px;
  color: #94a3b8;
}

/* 悬浮用户菜单：与管理后台用户弹层同款，悬停/聚焦时平滑展示 */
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
  border: 1px solid rgba(226, 232, 240, 0.9);
  border-radius: 12px;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.07), 0 16px 34px rgba(99, 102, 241, 0.1);
  opacity: 0;
  visibility: hidden;
  transform: translateY(6px);
  transition: opacity 0.16s ease, transform 0.16s ease, visibility 0.16s;
}

.user-card:hover .user-pop,
.user-card:focus-within .user-pop {
  opacity: 1;
  visibility: visible;
  transform: translateY(0);
}

.menu-item {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: #334155;
  font-size: 13px;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}

.menu-item svg {
  flex: none;
  color: #64748b;
}

.menu-item:hover:not(:disabled) {
  background: #eef2ff;
  color: #4f46e5;
}

.menu-item:disabled {
  color: #94a3b8;
  cursor: not-allowed;
}

.new-chat-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border: 1px solid rgba(226, 232, 240, 0.9);
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.85);
  color: #0f172a;
  font-size: 14px;
  font-weight: 500;
  font-family: inherit;
  cursor: pointer;
  flex-shrink: 0;
  transition: background 0.2s ease, border-color 0.2s ease, color 0.2s ease, box-shadow 0.2s ease;
}

.new-chat-text {
  flex: 1;
  text-align: left;
}

.kbd {
  font-size: 11px;
  line-height: 1;
  color: #94a3b8;
  background: #f1f5f9;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  padding: 3px 6px;
  transition: background 0.2s, color 0.2s;
}

.new-chat-btn:hover:not(:disabled) {
  background: #eef2ff;
  border-color: #c7d2fe;
  color: #4f46e5;
}

.new-chat-btn:hover:not(:disabled) .kbd {
  background: #fff;
  color: #6366f1;
}

.group-label {
  padding: 16px 6px 6px;
  font-size: 12px;
  color: #94a3b8;
}

.new-chat-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.conv-list {
  flex: 1;
  overflow-y: auto;
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.sidebar-footer {
  position: relative;
  flex-shrink: 0;
  margin-top: 8px;
  padding-top: 10px;
  border-top: 1px solid rgba(226, 232, 240, 0.8);
  display: flex;
  flex-direction: column;
  gap: 4px;
}

/* 未登录时的登录入口：样式与"开启新对话"按钮保持一致 */
.login-entry {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  width: 100%;
  padding: 10px;
  box-sizing: border-box;
  border: 1px solid rgba(226, 232, 240, 0.9);
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.85);
  color: #0f172a;
  font-size: 14px;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.2s, border-color 0.2s, color 0.2s, box-shadow 0.2s;
}

.login-entry:hover {
  background: #eef2ff;
  border-color: #c7d2fe;
  color: #4f46e5;
}

/* 管理系统入口：与管理后台「返回对话」按钮同款同高 */
.admin-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  box-sizing: border-box;
  padding: 8px 12px;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: #64748b;
  font-family: inherit;
  font-size: 13px;
  text-align: left;
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.admin-entry:hover {
  background: #f1f4f9;
  color: #0f172a;
}

.user-entry {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  min-width: 0;
  box-sizing: border-box;
  padding: 6px 12px;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.2s;
}

.user-entry:hover {
  background: #f1f4f9;
}

.conv-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 10px;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.2s;
}

.conv-icon {
  flex: none;
  color: #94a3b8;
  transition: color 0.2s;
}

.conv-item:hover {
  background: #f1f5f9;
}

.conv-item.active {
  background: #eef2ff;
}

.conv-item.active .conv-title {
  color: #4f46e5;
  font-weight: 500;
}

.conv-item.active .conv-icon {
  color: #6366f1;
}

.conv-item.disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.conv-title {
  display: block;
  flex: 1;
  min-width: 0;
  font-size: 13px;
  color: #334155;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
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
  width: 24px;
  height: 24px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #94a3b8;
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.conv-action:hover {
  background: #e2e8f0;
  color: #0f172a;
}

.conv-rename-input {
  flex: 1;
  min-width: 0;
  padding: 4px 6px;
  border: 1px solid #6366f1;
  border-radius: 6px;
  outline: none;
  font-size: 13px;
  color: #0f172a;
  font-family: inherit;
  background: #fff;
}

.conv-empty {
  padding: 16px 12px;
  font-size: 13px;
  color: #94a3b8;
  text-align: center;
}

/* ==================== 对话区 ==================== */

.chat-area {
  position: relative;
  isolation: isolate;
  /* 裁剪环境光晕伪元素的负偏移溢出，避免撑出右侧/底部空白滚动区域 */
  overflow: hidden;
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  min-height: 0;
  /* 网格点背景：24px 间距的细微圆点，透明基底透出 .home 底色；
     环境光晕为 z-index:-1 伪元素，绘制顺序在背景之上、内容之下，互不遮挡 */
  background-image: radial-gradient(circle, rgba(15, 23, 42, 0.08) 1.2px, transparent 1.2px);
  background-size: 24px 24px;
}

/* 环境光晕：顶部偏左靛蓝径向渐变 + 右下角极淡青蓝光晕 */
.chat-area::before {
  content: '';
  position: absolute;
  top: -140px;
  left: -60px;
  width: 560px;
  height: 480px;
  background: radial-gradient(circle, rgba(99, 102, 241, 0.13), transparent 65%);
  pointer-events: none;
  z-index: -1;
}

.chat-area::after {
  content: '';
  position: absolute;
  right: -140px;
  bottom: -160px;
  width: 520px;
  height: 460px;
  background: radial-gradient(circle, rgba(14, 165, 233, 0.07), transparent 65%);
  pointer-events: none;
  z-index: -1;
}

/* ==================== 侧栏折叠按钮 ==================== */

/* 固定在内容区左上角的侧栏折叠开关 */
.collapse-btn {
  position: absolute;
  top: 12px;
  left: 14px;
  width: 32px;
  height: 32px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: #64748b;
  cursor: pointer;
  z-index: 5;
  transition: background 0.2s, color 0.2s;
}

.collapse-btn:hover {
  background: #f1f5f9;
  color: #334155;
}

/* ==================== 会话标题条 ==================== */

/* 内容区左上角：折叠按钮右侧展示当前会话标题，点击就地重命名 */
.conv-title-bar {
  position: absolute;
  top: 12px;
  left: 54px;
  z-index: 5;
  max-width: min(420px, calc(100% - 90px));
}

.conv-title-text {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 100%;
  height: 32px;
  padding: 0 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.2s;
}

.conv-title-text:hover {
  background: #f1f5f9;
}

.conv-title-label {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  line-height: 20px;
  font-weight: 600;
  color: #0f172a;
}

.conv-title-edit-icon {
  flex: none;
  color: #94a3b8;
  opacity: 0;
  transition: opacity 0.2s;
}

.conv-title-text:hover .conv-title-edit-icon {
  opacity: 1;
}

.conv-title-input {
  width: 320px;
  max-width: 100%;
  height: 32px;
  padding: 0 10px;
  border: 1px solid #6366f1;
  border-radius: 8px;
  outline: none;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.12);
  font-size: 14px;
  font-weight: 600;
  color: #0f172a;
  font-family: inherit;
  background: #fff;
}

/* ==================== 用户消息导航指示器 ==================== */

/* 常态：右侧垂直居中的短横线列，常驻展示 */
.msg-nav {
  position: absolute;
  right: 10px;
  top: 50%;
  transform: translateY(-50%);
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 12px;
  max-width: 260px;
  padding: 10px;
  border: 1px solid transparent;
  border-radius: 12px;
  background: transparent;
  box-shadow: none;
  z-index: 20;
  transition: background 0.25s ease, border-color 0.25s ease, box-shadow 0.25s ease, padding 0.25s ease;
}

/* 悬浮展开为消息标题面板 */
.msg-nav.expanded {
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  border-color: rgba(226, 232, 240, 0.9);
  box-shadow: 0 8px 28px rgba(15, 23, 42, 0.12);
}

.nav-item {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
  max-width: 100%;
}

.nav-text {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 0;
  margin-left: 0;
  opacity: 0;
  font-size: 13px;
  font-family: inherit;
  color: #4e5969;
  transition: max-width 0.25s ease, opacity 0.25s ease, margin-left 0.25s ease, color 0.2s;
}

.msg-nav.expanded .nav-text {
  max-width: 200px;
  margin-left: 8px;
  opacity: 1;
}

.nav-item.active .nav-text {
  color: #6366f1;
}

.nav-line {
  flex-shrink: 0;
  width: 18px;
  height: 2px;
  border-radius: 2px;
  background: #c9cdd4;
  transition: background 0.2s, width 0.25s ease;
}

.nav-item:hover .nav-line {
  background: #86909c;
}

.nav-item.active .nav-line {
  background: #6366f1;
}

.msg-nav.expanded .nav-line {
  width: 24px;
}

/* 阈值切换时的淡入淡出：组件绝对定位不参与文档流，过渡仅作用于透明度，无布局抖动 */
.nav-fade-enter-active,
.nav-fade-leave-active {
  transition: opacity 0.25s ease;
}

.nav-fade-enter-from,
.nav-fade-leave-to {
  opacity: 0;
}

.chat-area.is-empty {
  justify-content: center;
  align-items: center;
}

/* ==================== 欢迎页空状态 ==================== */

.welcome {
  position: relative;
  z-index: 1;
  max-width: 760px;
  text-align: center;
  padding: 0 24px;
  margin-bottom: 26px;
}

.welcome-badge {
  width: 56px;
  height: 56px;
  margin: 0 auto 20px;
  border-radius: 18px;
  overflow: hidden;
  box-shadow: 0 14px 34px rgba(99, 102, 241, 0.35);
}

.welcome-badge img {
  display: block;
  width: 100%;
  height: 100%;
}

.welcome-title {
  font-size: 32px;
  font-weight: 700;
  color: #0f172a;
  letter-spacing: 0.5px;
}

.grad-text {
  background: linear-gradient(120deg, #6366f1, #8b5cf6);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.welcome-sub {
  margin-top: 10px;
  font-size: 15px;
  color: #64748b;
}

.messages {
  position: relative;
  z-index: 1;
  flex: 1;
  overflow-y: auto;
  /* 关闭浏览器滚动锚定：流式贴底滚动由逐帧 scrollTop 接管，
     避免锚定调整与程序化滚动相互抵消导致跟随中断 */
  overflow-anchor: none;
  padding: 28px 0 12px;
}

/* 自定义细滚动条（5px 圆角） */
.messages::-webkit-scrollbar,
.conv-list::-webkit-scrollbar,
.reasoning-body::-webkit-scrollbar {
  width: 5px;
}

.messages::-webkit-scrollbar-thumb,
.conv-list::-webkit-scrollbar-thumb,
.reasoning-body::-webkit-scrollbar-thumb {
  background: #cbd5e1;
  border-radius: 999px;
}

.messages::-webkit-scrollbar-thumb:hover,
.conv-list::-webkit-scrollbar-thumb:hover,
.reasoning-body::-webkit-scrollbar-thumb:hover {
  background: #94a3b8;
}

.messages {
  scrollbar-width: thin;
  scrollbar-color: #cbd5e1 transparent;
}

.conv-list {
  scrollbar-width: thin;
  scrollbar-color: #cbd5e1 transparent;
}

.msg-row {
  display: flex;
  max-width: 780px;
  margin: 0 auto;
  padding: 10px 24px;
  gap: 10px;
}

.msg-row.user {
  justify-content: flex-end;
}

.msg-row.assistant {
  justify-content: flex-start;
}

/* AI 消息小头像：直接展示项目 logo，无边框底衬 */
.ai-avatar {
  width: 30px;
  height: 30px;
  flex: none;
  margin-top: 2px;
  border-radius: 8px;
}

.msg-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
  max-width: calc(100% - 42px);
}

.msg-row.user .msg-main {
  align-items: flex-end;
  max-width: 100%;
}

.msg-row.assistant .msg-main {
  align-items: flex-start;
}

/* ==================== 消息操作按钮 ==================== */

.msg-actions {
  display: flex;
  align-items: center;
  gap: 2px;
  margin-top: 6px;
}

.msg-action-btn {
  width: 26px;
  height: 26px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #94a3b8;
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.msg-action-btn:hover {
  background: #f1f5f9;
  color: #475569;
}

.msg-action-btn.active {
  color: #6366f1;
}

.msg-action-btn.active:hover {
  color: #6366f1;
  background: #eef2ff;
}

/* 点赞/点踩点击动效：按下缩小再回弹，250ms，仅 transform 动画不触发重排；
   动画结束后由 animationend 移除 pop 类，下次点击可重新触发 */
.msg-action-btn.pop > svg {
  animation: feedback-pop 0.25s ease;
}

@keyframes feedback-pop {
  0% {
    transform: scale(1);
  }
  35% {
    transform: scale(0.8);
  }
  70% {
    transform: scale(1.12);
  }
  100% {
    transform: scale(1);
  }
}

.token-wrap {
  position: relative;
  display: inline-flex;
  align-items: center;
}

/* token 用量气泡：深色 tooltip 展示在按钮上方 */
.token-tip {
  position: absolute;
  left: 0;
  bottom: calc(100% + 6px);
  white-space: nowrap;
  padding: 6px 10px;
  background: #1f2329;
  color: #fff;
  font-size: 12px;
  border-radius: 6px;
  z-index: 15;
}

.bubble {
  max-width: 100%;
  font-size: 15px;
  line-height: 1.7;
  word-break: break-word;
}

/* 用户消息：靛蓝→紫渐变气泡，右上角小圆角 */
.msg-row.user .bubble {
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  white-space: pre-wrap;
  padding: 10px 16px;
  border-radius: 18px;
  border-top-right-radius: 6px;
  box-shadow: 0 6px 16px rgba(99, 102, 241, 0.28);
}

/* AI 消息无框展示：与用户渐变气泡形成区分 */
.msg-row.assistant .bubble {
  background: transparent;
  border: none;
  padding: 4px 0;
  box-shadow: none;
}

/* ==================== AI 消息 Markdown 排版 ==================== */

.markdown-body {
  line-height: 1.7;
  word-break: break-word;
}

.markdown-body :deep(h1),
.markdown-body :deep(h2),
.markdown-body :deep(h3),
.markdown-body :deep(h4),
.markdown-body :deep(h5),
.markdown-body :deep(h6) {
  margin: 12px 0 6px;
  font-weight: 600;
  line-height: 1.4;
  color: #1f2329;
}

.markdown-body :deep(h1) {
  font-size: 20px;
}

.markdown-body :deep(h2) {
  font-size: 18px;
}

.markdown-body :deep(h3) {
  font-size: 16px;
}

.markdown-body :deep(h4),
.markdown-body :deep(h5),
.markdown-body :deep(h6) {
  font-size: 14px;
}

.markdown-body :deep(p) {
  margin: 4px 0;
}

.markdown-body :deep(ul),
.markdown-body :deep(ol) {
  margin: 4px 0;
  padding-left: 22px;
}

.markdown-body :deep(li) {
  margin: 2px 0;
}

/* 宽松列表（条目间有空行）时 li 内会生成段落，收紧避免行距过大 */
.markdown-body :deep(li > p) {
  margin: 2px 0;
}

/* 列表条目内的块级元素收紧边距：避免序号与内容错位、条目间距过大 */
.markdown-body :deep(li > :first-child) {
  margin-top: 0;
}

.markdown-body :deep(li > :last-child) {
  margin-bottom: 0;
}

.markdown-body :deep(li > h1),
.markdown-body :deep(li > h2),
.markdown-body :deep(li > h3),
.markdown-body :deep(li > h4),
.markdown-body :deep(li > h5),
.markdown-body :deep(li > h6) {
  margin: 4px 0;
}

/* breaks 模式下"1.\n内容"会在条目首段生成空行，导致序号与内容分离，隐藏该孤立换行 */
.markdown-body :deep(li > p > br:first-child) {
  display: none;
}

.markdown-body :deep(blockquote) {
  margin: 6px 0;
  padding: 4px 12px;
  border-left: 3px solid #e0e7ff;
  background: #f8fafc;
  border-radius: 0 6px 6px 0;
  color: #64748b;
}

.markdown-body :deep(blockquote p) {
  margin: 2px 0;
}

.markdown-body :deep(a) {
  color: #6366f1;
  text-decoration: none;
}

.markdown-body :deep(a:hover) {
  text-decoration: underline;
}

.markdown-body :deep(strong) {
  font-weight: 600;
}

/* 行内代码 */
.markdown-body :deep(code) {
  font-family: ui-monospace, SFMono-Regular, Consolas, 'Courier New', monospace;
  background: #f1f5f9;
  padding: 2px 5px;
  border-radius: 4px;
  font-size: 14px;
}

/* 代码块（highlight.js 主题之上统一底色与圆角） */
.markdown-body :deep(pre.hljs) {
  margin: 10px 0;
  padding: 12px 14px;
  background: #f8fafc;
  border: 1px solid #eef2f7;
  border-radius: 10px;
  overflow-x: auto;
}

.markdown-body :deep(pre.hljs code) {
  display: block;
  background: transparent;
  padding: 0;
  font-size: 14px;
  line-height: 1.6;
  white-space: pre;
}

.markdown-body :deep(table) {
  margin: 10px 0;
  width: 100%;
  border-collapse: collapse;
}

.markdown-body :deep(th),
.markdown-body :deep(td) {
  border: 1px solid #e5e7eb;
  padding: 6px 10px;
  font-size: 14px;
  text-align: left;
}

.markdown-body :deep(th) {
  background: #f9fafb;
  font-weight: 600;
}

.markdown-body :deep(hr) {
  border: none;
  border-top: 1px solid #e5e7eb;
  margin: 12px 0;
}

.markdown-body :deep(img) {
  max-width: 100%;
  border-radius: 8px;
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
  color: #94a3b8;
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
  flex: none;
  color: #6366f1;
  display: inline-block;
}

/* 思考内容流式输出期间：星星闪烁特效（缩放 + 旋转 + 透明度呼吸） */
.reasoning-label.thinking .reasoning-icon {
  transform-origin: center;
  animation: star-twinkle 1.4s ease-in-out infinite;
}

@keyframes star-twinkle {
  0%,
  100% {
    transform: scale(1) rotate(0deg);
    opacity: 1;
    filter: drop-shadow(0 0 2px rgba(99, 102, 241, 0.3));
  }
  50% {
    transform: scale(0.72) rotate(-18deg);
    opacity: 0.4;
    filter: drop-shadow(0 0 4px rgba(99, 102, 241, 0.65));
  }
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
  border-left: 2px solid #e0e7ff;
  padding: 2px 0 2px 12px;
  font-size: 13px;
  line-height: 1.8;
  color: #64748b;
  white-space: pre-wrap;
  max-height: 300px;
  overflow-y: auto;
}

/* 流式输出思考内容时去除高度上限：让内容自然撑开外层 messages 容器，
   由外层贴底滚动跟随最新内容；否则外层 scrollHeight 停止增长，贴底滚动失效 */
.reasoning-body.streaming {
  max-height: none;
  overflow-y: visible;
}

/* 等待首个事件到达时的三点跳动加载指示器：
   仅用 transform/opacity 动画，不触发重排，保证各浏览器下流畅 */
.thinking-dots {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 1em;
}

.thinking-dots .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.55;
  animation: dot-bounce 1.2s ease-in-out infinite;
  will-change: transform;
}

.thinking-dots .dot:nth-child(2) {
  animation-delay: 0.15s;
}

.thinking-dots .dot:nth-child(3) {
  animation-delay: 0.3s;
}

@keyframes dot-bounce {
  0%,
  60%,
  100% {
    transform: translateY(0);
    opacity: 0.55;
  }
  30% {
    transform: translateY(-5px);
    opacity: 1;
  }
}

/* ==================== 输入框 ==================== */

.composer {
  position: relative;
  z-index: 1;
  width: min(780px, calc(100% - 48px));
  margin: 0 auto 22px;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(20px);
  -webkit-backdrop-filter: blur(20px);
  border: 1px solid rgba(226, 232, 240, 0.9);
  border-radius: 24px;
  box-shadow: 0 10px 34px rgba(15, 23, 42, 0.06);
  padding: 14px 16px 12px;
  flex-shrink: 0;
  transition: border-color 0.25s ease, box-shadow 0.25s ease;
}

/* 聚焦时外发光 + 靛蓝半透明描边 */
.composer:focus-within {
  border-color: rgba(99, 102, 241, 0.45);
  box-shadow: 0 0 0 4px rgba(99, 102, 241, 0.1), 0 14px 40px rgba(99, 102, 241, 0.12);
}

.chat-area.is-empty .composer {
  width: min(760px, calc(100% - 48px));
  margin-bottom: 0;
}

.composer-input {
  width: 100%;
  /* 默认约两行高，输入超过后由 autoResizeComposer 自适应增高（封顶 160px） */
  min-height: 52px;
  max-height: 160px;
  border: none;
  outline: none;
  resize: none;
  font-size: 15px;
  line-height: 1.6;
  color: #0f172a;
  font-family: inherit;
  background: transparent;
}

.composer-input::placeholder {
  color: #94a3b8;
}

.composer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid rgba(226, 232, 240, 0.8);
}

.composer-tools {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 功能胶囊：深度思考 / 联网 */
.tool-capsule {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border: none;
  border-radius: 999px;
  background: #f1f5f9;
  color: #64748b;
  font-size: 13px;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.tool-capsule:hover:not(:disabled) {
  background: #e8edf5;
}

.tool-capsule.on {
  background: #eef2ff;
  color: #4f46e5;
}

.tool-capsule:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.capsule-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #cbd5e1;
  transition: background 0.2s, box-shadow 0.2s;
}

.tool-capsule.on .capsule-dot {
  background: #6366f1;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.15);
}

.composer-send {
  display: flex;
  align-items: center;
  gap: 12px;
}

.send-hint {
  font-size: 12px;
  color: #94a3b8;
}

/* 渐变发送按钮 */
.send-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 18px;
  border: none;
  border-radius: 999px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  font-size: 13px;
  font-weight: 500;
  font-family: inherit;
  cursor: pointer;
  box-shadow: 0 4px 12px rgba(99, 102, 241, 0.3);
  transition: box-shadow 0.2s ease, transform 0.2s ease, opacity 0.2s ease;
}

.send-btn:hover:not(:disabled) {
  box-shadow: 0 6px 18px rgba(99, 102, 241, 0.42);
  transform: translateY(-1px);
}

.send-btn:active:not(:disabled) {
  transform: scale(0.97);
}

.send-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

/* 流式输出中的停止按钮 */
.stop-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 16px;
  border: none;
  border-radius: 999px;
  background: #fee2e2;
  color: #dc2626;
  font-size: 13px;
  font-weight: 500;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.2s ease;
}

.stop-btn:hover {
  background: #fecaca;
}

/* ==================== 快捷场景卡片 ==================== */

.scene-grid {
  position: relative;
  z-index: 1;
  width: min(760px, calc(100% - 48px));
  margin: 20px auto 0;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.scene-card {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  text-align: left;
  padding: 16px;
  border: 1px solid rgba(226, 232, 240, 0.8);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.75);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  cursor: pointer;
  font-family: inherit;
  transition: transform 0.25s ease, box-shadow 0.25s ease, border-color 0.25s ease;
}

.scene-card:hover {
  transform: translateY(-2px);
  border-color: rgba(99, 102, 241, 0.35);
  box-shadow: 0 10px 24px rgba(99, 102, 241, 0.12);
}

.scene-icon {
  width: 36px;
  height: 36px;
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
}

.scene-0 .scene-icon {
  background: #eef2ff;
  color: #6366f1;
}

.scene-1 .scene-icon {
  background: #f5f3ff;
  color: #8b5cf6;
}

.scene-2 .scene-icon {
  background: #f0f9ff;
  color: #0ea5e9;
}

.scene-3 .scene-icon {
  background: #fffbeb;
  color: #f59e0b;
}

.scene-text {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.scene-title {
  font-size: 14px;
  font-weight: 600;
  color: #0f172a;
}

.scene-desc {
  font-size: 12px;
  color: #94a3b8;
}

/* ==================== 删除确认弹窗 ==================== */

/* 遮罩：flex 双向居中 + 高斯模糊背景，padding 兜底小屏时不贴边 */
.dialog-overlay {
  position: fixed;
  inset: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  background: rgba(31, 35, 41, 0.35);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
}

.dialog {
  width: 340px;
  max-width: 100%;
  box-sizing: border-box;
  padding: 20px;
  background: #fff;
  border-radius: 16px;
  box-shadow: 0 8px 32px rgba(15, 23, 42, 0.16);
}

.dialog-title {
  font-size: 16px;
  font-weight: 600;
  color: #1f2329;
}

.dialog-desc {
  margin-top: 6px;
  font-size: 13px;
  color: #86909c;
}

.dialog-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 20px;
}

.dialog-btn {
  padding: 6px 16px;
  border: none;
  border-radius: 16px;
  font-size: 14px;
  cursor: pointer;
  transition: background 0.2s, opacity 0.2s;
}

.dialog-btn.cancel {
  background: transparent;
  color: #4e5969;
}

.dialog-btn.cancel:hover {
  background: #f2f3f5;
  color: #1f2329;
}

.dialog-btn.confirm {
  background: #ef4444;
  color: #fff;
}

.dialog-btn.confirm:hover {
  opacity: 0.9;
}

/* 弹窗过渡：遮罩淡入淡出，卡片同步缩放，隐藏与显示均平滑 */
.dialog-enter-active,
.dialog-leave-active {
  transition: opacity 0.2s ease;
}

.dialog-enter-active .dialog,
.dialog-leave-active .dialog {
  transition: transform 0.2s ease, opacity 0.2s ease;
}

.dialog-enter-from,
.dialog-leave-to {
  opacity: 0;
}

.dialog-enter-from .dialog,
.dialog-leave-to .dialog {
  transform: scale(0.95);
  opacity: 0;
}
</style>

<style>
/*
 * AI 消息流式光标（全局块）：v-html 生成的子元素不带 scoped 属性，
 * 选择器无法在 scoped 块内命中，故放全局并以 .markdown-body.streaming
 * 限定作用范围。
 *
 * 光标通过 ::after 附加到 markdown 最后一个块级元素的文字末尾，
 * 跟随正文位置，不再出现旧方案中独立 span 换行到内容底部的闪烁竖线；
 * 流式结束（finished/error/canceled）时 streaming 类移除，光标自动隐藏。
 */
.markdown-body.streaming > :last-child:not(ul, ol, pre)::after,
.markdown-body.streaming > ul > li:last-child::after,
.markdown-body.streaming > ol > li:last-child::after {
  content: '';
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
</style>
