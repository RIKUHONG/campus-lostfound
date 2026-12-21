<template>
  <div v-show="visible" ref="rootRef" class="fa-root">
    <!-- 迷你对话面板：淡卡片浮层，展开动画 ≤200ms ease-out -->
    <Transition name="fa-panel">
      <MiniChatPanel v-if="panelOpen" class="fa-panel" :style="panelStyle" @close="closePanel" />
    </Transition>

    <!-- 悬浮球：全局品牌标识，可拖动、松手左右吸边 -->
    <button
      type="button"
      class="fa-ball"
      :class="[`is-${side}`, { 'is-open': panelOpen, 'is-dragging': dragging }]"
      :style="ballStyle"
      :title="panelOpen ? '收起寻物智能体' : '寻物智能体'"
      aria-label="寻物智能体"
      @click="onBallClick"
      @pointerdown="onPointerDown"
      @pointermove="onPointerMove"
      @pointerup="onPointerUp"
      @pointercancel="onPointerUp"
    >
      <AssistantLogo :size="23" />
      <span class="fa-label">寻物智能体</span>
    </button>
  </div>
</template>

<script setup>
/**
 * 全局悬浮小助手：三端布局常驻右下角（/assistant 主对话页隐藏）
 * 点击展开迷你面板（与主对话页共用会话与 SSE 能力）；悬浮球支持
 * 拖动 + 左右吸边，位置与面板开关状态在浏览器会话内记忆
 */
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useWindowSize } from '@vueuse/core'
import AssistantLogo from '@/components/chat/AssistantLogo.vue'
import MiniChatPanel from './MiniChatPanel.vue'
import { useUserStore } from '@/stores/user'

const BALL = 46
const EDGE = 18
const STORE_KEY = 'lf-float-assistant'
const DRAG_THRESHOLD = 5

const route = useRoute()
const userStore = useUserStore()
const { width: vw, height: vh } = useWindowSize()

const visible = computed(() => userStore.isLoggedIn && !route.meta.hideAssistant)

/* ---------- 位置与吸边 ---------- */

const pos = reactive({ x: 0, y: 0 })
const dragging = ref(false)
const panelOpen = ref(false)
const rootRef = ref(null)

const clampY = (value) => Math.min(Math.max(value, 76), Math.max(76, vh.value - BALL - 20))
const side = computed(() => (pos.x + BALL / 2 < vw.value / 2 ? 'left' : 'right'))

const persist = () => {
  try {
    sessionStorage.setItem(
      STORE_KEY,
      JSON.stringify({ side: side.value, yr: pos.y / vh.value, open: panelOpen.value })
    )
  } catch (e) {
    // 隐私模式等存储不可用时静默降级（仅本次记忆丢失）
  }
}

const restore = () => {
  let saved = null
  try {
    saved = JSON.parse(sessionStorage.getItem(STORE_KEY) || 'null')
  } catch (e) {
    saved = null
  }
  pos.y = clampY(
    Number.isFinite(saved?.yr) && saved.yr > 0.1 && saved.yr < 1 ? saved.yr * vh.value : vh.value * 0.62
  )
  pos.x = saved?.side === 'left' ? EDGE : Math.max(EDGE, vw.value - BALL - EDGE)
  panelOpen.value = !!saved?.open && visible.value
}

const ballStyle = computed(() => ({
  transform: `translate(${Math.round(pos.x)}px, ${Math.round(pos.y)}px)`
}))

/* 面板锚定：跟随悬浮球所在左右侧，底边悬于球上方，超高时贴底收起 */
const panelStyle = computed(() => {
  const width = Math.min(380, vw.value - 24)
  const height = Math.min(Math.round(vh.value * 0.6), 520)
  const left =
    side.value === 'left'
      ? Math.min(EDGE, (vw.value - width) / 2)
      : Math.max(vw.value - width - EDGE, (vw.value - width) / 2)
  const maxBottom = Math.max(vh.value - height - 10, 12)
  const bottom = Math.min(vh.value - pos.y + 12, maxBottom)
  return {
    left: `${Math.round(left)}px`,
    bottom: `${Math.round(bottom)}px`,
    width: `${Math.round(width)}px`,
    height: `${Math.round(height)}px`
  }
})

/* ---------- 拖动 / 点击 ---------- */

let dragState = null
let clickSuppressed = false

const onPointerDown = (event) => {
  if (event.pointerType === 'mouse' && event.button !== 0) return
  dragState = { startX: event.clientX, startY: event.clientY, origX: pos.x, origY: pos.y, moved: false }
  dragging.value = true
  event.currentTarget.setPointerCapture?.(event.pointerId)
}

const onPointerMove = (event) => {
  if (!dragState) return
  const dx = event.clientX - dragState.startX
  const dy = event.clientY - dragState.startY
  if (!dragState.moved && (Math.abs(dx) > DRAG_THRESHOLD || Math.abs(dy) > DRAG_THRESHOLD)) {
    dragState.moved = true
  }
  pos.x = Math.min(Math.max(dragState.origX + dx, 8), Math.max(8, vw.value - BALL - 8))
  pos.y = clampY(dragState.origY + dy)
}

const onPointerUp = () => {
  if (!dragState) return
  const moved = dragState.moved
  dragState = null
  dragging.value = false
  clickSuppressed = moved
  if (moved) snapToEdge()
}

const snapToEdge = () => {
  pos.x = side.value === 'left' ? EDGE : Math.max(EDGE, vw.value - BALL - EDGE)
  pos.y = clampY(pos.y)
  persist()
}

const onBallClick = () => {
  if (clickSuppressed) {
    clickSuppressed = false
    return
  }
  togglePanel()
}

const togglePanel = () => {
  panelOpen.value = !panelOpen.value
  persist()
}

const closePanel = () => {
  if (!panelOpen.value) return
  panelOpen.value = false
  persist()
}

/* ---------- 外部交互关闭 ---------- */

const onDocPointerDown = (event) => {
  if (!panelOpen.value) return
  if (rootRef.value?.contains(event.target)) return
  closePanel()
}

const onKeydown = (event) => {
  if (event.key === 'Escape') closePanel()
}

watch(panelOpen, (open) => {
  if (open) {
    document.addEventListener('pointerdown', onDocPointerDown, true)
    document.addEventListener('keydown', onKeydown)
  } else {
    document.removeEventListener('pointerdown', onDocPointerDown, true)
    document.removeEventListener('keydown', onKeydown)
  }
})

watch(visible, (show) => {
  // 进入 /assistant 等隐藏页：收起面板并断开 SSE 流
  if (!show) closePanel()
})

// 视口变化：夹回边界并按记忆的侧向重新吸附，移动端不溢出屏幕
watch([vw, vh], () => {
  pos.x = side.value === 'left' ? EDGE : Math.max(EDGE, vw.value - BALL - EDGE)
  pos.y = clampY(pos.y)
})

onMounted(() => {
  restore()
  if (panelOpen.value) {
    document.addEventListener('pointerdown', onDocPointerDown, true)
    document.addEventListener('keydown', onKeydown)
  }
})

onUnmounted(() => {
  document.removeEventListener('pointerdown', onDocPointerDown, true)
  document.removeEventListener('keydown', onKeydown)
})
</script>

<style scoped>
.fa-root {
  position: fixed;
  inset: 0;
  pointer-events: none;
  z-index: 2000;
}

/* 悬浮球 */
.fa-ball {
  position: fixed;
  top: 0;
  left: 0;
  width: 46px;
  height: 46px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  pointer-events: auto;
  cursor: pointer;
  color: var(--lf-primary);
  background: #fff;
  border: 1px solid rgba(37, 99, 235, 0.3);
  box-shadow: 0 6px 18px rgba(31, 35, 41, 0.12);
  touch-action: none;
  user-select: none;
  animation: fa-in 180ms ease-out;
  transition: transform 200ms ease-out, background-color 180ms ease-out,
    border-color 180ms ease-out, box-shadow 180ms ease-out;
}

@keyframes fa-in {
  from { opacity: 0; }
}

.fa-ball.is-dragging {
  transition: none;
  cursor: grabbing;
}

.fa-ball:hover {
  border-color: rgba(37, 99, 235, 0.55);
  box-shadow: 0 8px 22px rgba(31, 35, 41, 0.16);
}

.fa-ball.is-open {
  background: var(--lf-primary);
  border-color: var(--lf-primary);
  color: #fff;
}

/* 悬停文字标签：跟随吸附侧展示在球的另一侧 */
.fa-label {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  white-space: nowrap;
  font-size: 12px;
  line-height: 1;
  padding: 6px 11px;
  border-radius: 999px;
  color: var(--lf-text-secondary);
  background: #fff;
  border: 1px solid var(--lf-border-light);
  box-shadow: 0 2px 8px rgba(31, 35, 41, 0.08);
  opacity: 0;
  pointer-events: none;
  transition: opacity 180ms ease-out;
}

.fa-ball.is-right .fa-label {
  right: calc(100% + 10px);
}

.fa-ball.is-left .fa-label {
  left: calc(100% + 10px);
}

.fa-ball:hover:not(.is-dragging) .fa-label,
.fa-ball:focus-visible .fa-label {
  opacity: 1;
}

/* 迷你面板 */
.fa-panel {
  position: fixed;
  pointer-events: auto;
}

.fa-panel-enter-active {
  transition: opacity 190ms ease-out, transform 190ms ease-out;
}

.fa-panel-leave-active {
  transition: opacity 150ms ease-out, transform 150ms ease-out;
}

.fa-panel-enter-from,
.fa-panel-leave-to {
  opacity: 0;
  transform: translateY(10px);
}
</style>
