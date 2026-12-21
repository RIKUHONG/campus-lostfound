<template>
  <div class="mp">
    <!-- 头部：会话标识 + 完整对话入口 + 新建/关闭 -->
    <header class="mp-head">
      <span class="mp-mark"><AssistantLogo :size="16" /></span>
      <div class="mp-head-main">
        <p class="mp-title">{{ displayTitle }}</p>
        <p class="mp-sub text-muted">实时检索招领 / 寻物 / 指南</p>
      </div>
      <button type="button" class="mp-link" title="在对话页继续本会话" @click="openFull">
        <el-icon :size="12"><FullScreen /></el-icon>
        完整对话
      </button>
      <button type="button" class="mp-icon" title="开启新对话" :disabled="streaming" @click="newConversation">
        <el-icon :size="14"><Plus /></el-icon>
      </button>
      <button type="button" class="mp-icon" title="收起面板" @click="$emit('close')">
        <el-icon :size="14"><Close /></el-icon>
      </button>
    </header>

    <!-- 消息区：最近几条精简渲染 -->
    <div ref="listRef" class="mp-body" @scroll="onScroll">
      <div v-if="bootLoading" class="mp-boot">
        <span class="mp-boot-bar" />
        <span class="mp-boot-text text-muted">正在接入快捷会话…</span>
      </div>

      <div v-else-if="bootError" class="mp-boot">
        <span class="mp-boot-text">{{ bootError }}</span>
        <button type="button" class="mp-link" @click="init">
          <el-icon :size="12"><RefreshRight /></el-icon>
          重试
        </button>
      </div>

      <div v-else-if="!messages.length" class="mp-welcome">
        <p class="mp-welcome-title">有什么在找的？直接问</p>
        <p class="mp-welcome-desc text-muted">回答实时引用平台在架数据，命中物品会给出可点击的卡片</p>
        <div class="mp-suggests">
          <button
            v-for="question in SUGGESTIONS"
            :key="question"
            type="button"
            class="mp-suggest"
            @click="send(question)"
          >
            {{ question }}
          </button>
        </div>
      </div>

      <div v-else class="mp-list">
        <MiniMessageItem
          v-for="(message, index) in messages"
          :key="message.key"
          :message="message"
          :busy="streaming"
          :can-regenerate="!streaming && index === lastAssistantIndex"
          @ask="send"
          @regenerate="onRegenerate"
          @close-panel="$emit('close')"
        />
      </div>
    </div>

    <!-- 输入区 -->
    <footer class="mp-composer">
      <div class="mp-input" :class="{ 'is-focus': focused }">
        <textarea
          ref="textareaRef"
          v-model="draft"
          rows="1"
          class="mp-textarea"
          maxlength="2000"
          placeholder="问问失物招领相关问题，如：校园卡丢了怎么认领"
          @input="autoGrow"
          @focus="focused = true"
          @blur="focused = false"
          @keydown.enter.exact.prevent="onEnter"
        />
        <button v-if="streaming" type="button" class="mp-stop" title="停止生成" @click="stop">
          <el-icon :size="13"><VideoPause /></el-icon>
        </button>
        <button
          v-else
          type="button"
          class="mp-send"
          :disabled="!draft.trim()"
          title="发送（Enter）"
          @click="submit"
        >
          <el-icon :size="14"><Promotion /></el-icon>
        </button>
      </div>
      <p class="mp-note text-muted">Enter 发送 · Shift + Enter 换行 · 完整体验前往对话页</p>
    </footer>
  </div>
</template>

<script setup>
/**
 * 悬浮助手迷你面板：与 /assistant 主对话页共用同一组会话与对话接口
 * 固定使用"快捷会话"（随面板记忆复用，也出现在主页面会话列表）；
 * 面板挂载时加载最近消息，SSE 仅在面板存活期间建立，卸载即断开
 */
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Close, FullScreen, Plus, Promotion, RefreshRight, VideoPause } from '@element-plus/icons-vue'
import AssistantLogo from '@/components/chat/AssistantLogo.vue'
import MiniMessageItem from './MiniMessageItem.vue'
import { useAssistantStream } from '@/composables/useAssistantStream'
import { useUserStore } from '@/stores/user'
import {
  createChatSessionApi,
  getAssistantMessagesApi,
  getChatSessionsApi,
  renameChatSessionApi
} from '@/api/assistant'

const emit = defineEmits(['close'])

const QUICK_TITLE = '快捷会话'
/** 面板初始展示的最近消息条数（新消息在其后继续追加） */
const WINDOW_SIZE = 6
const SUGGESTIONS = [
  '图书馆有人捡到白色耳机吗',
  '校园卡丢了怎么认领',
  '钥匙串有没有招领'
]

const router = useRouter()
const userStore = useUserStore()
const { streaming, start, stop } = useAssistantStream()

/* ---------- 快捷会话 ---------- */

const session = ref(null)
const bootLoading = ref(false)
const bootError = ref('')
const messages = ref([])
const draft = ref('')
const focused = ref(false)
const textareaRef = ref(null)

let seed = 0
const messageKey = () => `mp${Date.now()}-${seed++}`

const genSessionId = () =>
  window.crypto?.randomUUID
    ? window.crypto.randomUUID()
    : `lf-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`

// 快捷会话 id 按用户隔离记忆（浏览器会话内），换账号自动失效
const storageKey = () => `lf-quick-session:${userStore.user?.id ?? 'me'}`
const readStored = () => sessionStorage.getItem(storageKey())

const displayTitle = computed(() => {
  const title = session.value?.title
  return !title || title === '新对话' ? QUICK_TITLE : title
})

const createQuickSession = async () => {
  const sessionId = genSessionId()
  const res = await createChatSessionApi(sessionId)
  if (!res.success) throw new Error(res.message || '会话创建失败')
  const target = res.data
  // 固定"快捷会话"标题：后端自动命名只作用于默认标题，重命名后保持不变
  const rename = await renameChatSessionApi(sessionId, QUICK_TITLE).catch(() => null)
  if (rename?.success) target.title = QUICK_TITLE
  sessionStorage.setItem(storageKey(), sessionId)
  return target
}

const loadHistory = async () => {
  const sessionId = session.value?.sessionId
  if (!sessionId) return
  const res = await getAssistantMessagesApi(sessionId).catch(() => null)
  const list = res?.success ? res.data || [] : []
  messages.value = list.slice(-WINDOW_SIZE).map((item) => ({ ...item, key: messageKey() }))
}

const init = async () => {
  bootLoading.value = true
  bootError.value = ''
  try {
    const stored = readStored()
    if (stored) {
      const res = await getChatSessionsApi().catch(() => null)
      const list = res?.success ? res.data || [] : []
      session.value = list.find((s) => s.sessionId === stored) || null
    }
    if (!session.value) {
      session.value = await createQuickSession()
      messages.value = []
      return
    }
    await loadHistory()
  } catch (e) {
    bootError.value = e?.message || '助手初始化失败，请稍后重试'
  } finally {
    bootLoading.value = false
    scrollToBottom(true)
  }
}

const newConversation = async () => {
  stop()
  bootLoading.value = true
  try {
    session.value = await createQuickSession()
    messages.value = []
    draft.value = ''
  } catch (e) {
    ElMessage.error(e?.message || '新建会话失败')
  } finally {
    bootLoading.value = false
    nextTick(() => textareaRef.value?.focus())
  }
}

const openFull = () => {
  emit('close')
  const query = session.value?.sessionId ? { session: session.value.sessionId } : {}
  router.push({ path: '/assistant', query })
}

/* ---------- 对话 ---------- */

const lastAssistantIndex = computed(() => {
  for (let i = messages.value.length - 1; i >= 0; i--) {
    if (messages.value[i].role === 'assistant') return i
  }
  return -1
})

const send = (text, options = {}) => {
  const content = String(text || '').trim()
  if (!content || streaming.value || !session.value) return
  if (!options.regenerate) {
    messages.value.push({ key: messageKey(), role: 'user', content, createTime: null })
  }
  const reply = start(session.value.sessionId, content, { regenerate: options.regenerate })
  reply.key = messageKey()
  messages.value.push(reply)
  scrollToBottom(true)
}

const onRegenerate = () => {
  if (streaming.value) return
  const lastUser = [...messages.value].reverse().find((m) => m.role === 'user')
  if (!lastUser) return
  while (messages.value.length && messages.value[messages.value.length - 1].role === 'assistant') {
    messages.value.pop()
  }
  send(lastUser.content, { regenerate: true })
}

/* ---------- 输入 ---------- */

const autoGrow = async () => {
  await nextTick()
  const el = textareaRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = `${Math.min(el.scrollHeight, 66)}px`
}

const submit = () => {
  const text = draft.value.trim()
  if (!text || streaming.value) return
  draft.value = ''
  autoGrow()
  send(text)
}

// 中文输入法选词回车不发送
const onEnter = (event) => {
  if (event.isComposing) return
  submit()
}

/* ---------- 滚动跟随 ---------- */

const listRef = ref(null)
const stickToBottom = ref(true)

const onScroll = () => {
  const el = listRef.value
  if (!el) return
  stickToBottom.value = el.scrollHeight - el.scrollTop - el.clientHeight < 60
}

const scrollToBottom = (force = false) => {
  nextTick(() => {
    const el = listRef.value
    if (!el || (!force && !stickToBottom.value)) return
    el.scrollTop = el.scrollHeight
  })
}

watch(
  () => {
    const last = messages.value[messages.value.length - 1]
    return `${messages.value.length}|${last?.content?.length ?? 0}|${last?.cards?.length ?? 0}`
  },
  () => scrollToBottom()
)

onMounted(init)
</script>

<style scoped>
.mp {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  box-shadow: 0 12px 32px rgba(31, 35, 41, 0.14);
  overflow: hidden;
}

/* 头部 */
.mp-head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-bottom: 1px solid var(--lf-border-light);
  flex-shrink: 0;
}

.mp-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
  flex-shrink: 0;
}

.mp-head-main {
  flex: 1;
  min-width: 0;
}

.mp-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.mp-sub {
  font-size: 11px;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.mp-link {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  border: none;
  background: transparent;
  color: var(--lf-primary);
  font-size: 12px;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 6px;
  white-space: nowrap;
  flex-shrink: 0;
  transition: background-color var(--lf-transition);
}

.mp-link:hover {
  background: var(--lf-primary-bg);
}

.mp-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border: none;
  background: transparent;
  color: var(--lf-text-muted);
  border-radius: 6px;
  cursor: pointer;
  flex-shrink: 0;
  transition: color var(--lf-transition), background-color var(--lf-transition);
}

.mp-icon:hover:not(:disabled) {
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
}

.mp-icon:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

/* 消息区 */
.mp-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 14px 14px 8px;
  background: var(--lf-bg);
}

.mp-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.mp-boot {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 30px 10px;
}

.mp-boot-bar {
  width: 68px;
  height: 3px;
  border-radius: 2px;
  background: linear-gradient(90deg, rgba(37, 99, 235, 0.12) 40%, rgba(37, 99, 235, 0.55) 50%, rgba(37, 99, 235, 0.12) 60%);
  background-size: 200% 100%;
  animation: mp-sweep 1.1s ease-out infinite;
}

@keyframes mp-sweep {
  from { background-position: 120% 0; }
  to { background-position: -20% 0; }
}

.mp-boot-text {
  font-size: 12.5px;
}

/* 空态欢迎 */
.mp-welcome {
  padding: 26px 6px 14px;
  text-align: center;
}

.mp-welcome-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--lf-text);
  margin-bottom: 5px;
}

.mp-welcome-desc {
  font-size: 12px;
  line-height: 1.6;
  max-width: 260px;
  margin: 0 auto 14px;
}

.mp-suggests {
  display: flex;
  flex-direction: column;
  gap: 7px;
  max-width: 280px;
  margin: 0 auto;
}

.mp-suggest {
  border: 1px solid var(--lf-border-light);
  background: #fff;
  border-radius: var(--lf-radius);
  padding: 7px 11px;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  text-align: left;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transition: border-color var(--lf-transition), background-color var(--lf-transition);
}

.mp-suggest:hover {
  border-color: rgba(37, 99, 235, 0.3);
  background: var(--lf-bg-soft);
}

/* 输入区 */
.mp-composer {
  flex-shrink: 0;
  padding: 10px 12px 9px;
  border-top: 1px solid var(--lf-border-light);
  background: #fff;
}

.mp-input {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  border: 1px solid var(--lf-border);
  border-radius: var(--lf-radius);
  padding: 7px 7px 7px 11px;
  background: #fff;
  transition: border-color var(--lf-transition);
}

.mp-input.is-focus {
  border-color: rgba(37, 99, 235, 0.55);
}

.mp-textarea {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  resize: none;
  background: transparent;
  font-size: 13.5px;
  line-height: 1.55;
  color: var(--lf-text);
  font-family: inherit;
  max-height: 66px;
}

.mp-textarea::placeholder {
  color: rgba(31, 35, 41, 0.35);
}

.mp-send,
.mp-stop {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 7px;
  cursor: pointer;
  flex-shrink: 0;
}

.mp-send {
  color: #fff;
  background: var(--lf-primary);
  transition: background-color var(--lf-transition), opacity var(--lf-transition);
}

.mp-send:hover:not(:disabled) {
  background: var(--lf-primary-light);
}

.mp-send:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.mp-stop {
  color: var(--lf-text-secondary);
  background: #fff;
  border: 1px solid var(--lf-border);
  transition: border-color var(--lf-transition), color var(--lf-transition);
}

.mp-stop:hover {
  border-color: rgba(37, 99, 235, 0.4);
  color: var(--lf-primary);
}

.mp-note {
  font-size: 11px;
  margin-top: 6px;
  text-align: center;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

@media (max-width: 768px) {
  .mp-body {
    padding: 12px 11px 6px;
  }

  .mp-note {
    display: none;
  }
}
</style>
