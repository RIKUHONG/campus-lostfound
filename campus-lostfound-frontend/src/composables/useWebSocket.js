import { ref } from 'vue'
import { useUserStore } from '@/stores/user'
import { fetchUnreadCount, fetchLatestNotifications } from '@/api/notification'

/**
 * 站内通知实时通道（模块级单例，三端布局共用）
 * 在线走 WebSocket /ws/notify（token query 鉴权）；
 * 连接失败/断开累计 3 次自动降级为 30s 轮询未读数 + 最近消息，
 * 期间继续低频尝试重连，恢复后停止轮询——任何模式下消息不静默丢失
 */

const HEARTBEAT_MS = 25_000
const POLL_MS = 30_000
const LATEST_SIZE = 20
const DEGRADE_AFTER_FAILS = 3
const RECONNECT_BASE_MS = 2_000
const RECONNECT_MAX_MS = 30_000

const connected = ref(false)
/** idle 未登录 / connecting 连接中 / live 实时推送 / polling 降级轮询 */
const mode = ref('idle')
const unreadTotal = ref(0)
const unreadByType = ref({})
const latest = ref([])

let socket = null
let heartbeatTimer = null
let pollTimer = null
let reconnectTimer = null
let reconnectDelay = RECONNECT_BASE_MS
let failCount = 0
let degraded = false
let pageHidden = false
let routerRef = null
const notifyHandlers = new Set()

const wsUrl = () => {
  const userStore = useUserStore()
  const base = import.meta.env.VITE_API_BASE_URL || '/api'
  const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
  return `${protocol}://${window.location.host}${base}/ws/notify?token=${userStore.token}`
}

// ==================== 数据同步 ====================

const applyUnread = (stats) => {
  if (!stats) return
  unreadTotal.value = Number(stats.total) || 0
  const byType = {}
  Object.entries(stats.byType || {}).forEach(([type, count]) => {
    byType[type] = Number(count) || 0
  })
  unreadByType.value = byType
}

const refresh = async ({ silent = true } = {}) => {
  try {
    const [unreadRes, latestRes] = await Promise.all([
      fetchUnreadCount(),
      fetchLatestNotifications(LATEST_SIZE)
    ])
    if (unreadRes.success) applyUnread(unreadRes.data)
    if (latestRes.success) latest.value = latestRes.data || []
  } catch (e) {
    if (!silent) console.warn('[WS] 消息刷新失败：', e?.message)
  }
}

// ==================== WebSocket 连接 ====================

const clearHeartbeat = () => {
  if (heartbeatTimer) {
    clearInterval(heartbeatTimer)
    heartbeatTimer = null
  }
}

const sendFrame = (payload) => {
  if (!socket || socket.readyState !== WebSocket.OPEN) return false
  try {
    socket.send(JSON.stringify(payload))
    return true
  } catch (e) {
    return false
  }
}

const onIncoming = (payload) => {
  // WS 推送与降级轮询可能先后带回同一条消息，以 id 去重避免重复计数与重复提示
  if (payload.id != null && latest.value.some((item) => item.id === payload.id)) {
    return
  }
  unreadTotal.value += 1
  unreadByType.value = {
    ...unreadByType.value,
    [payload.type]: (unreadByType.value[payload.type] || 0) + 1
  }
  latest.value = [payload, ...latest.value].slice(0, LATEST_SIZE)
  notifyHandlers.forEach((handler) => {
    try {
      handler(payload)
    } catch (e) {
      console.warn('[WS] 通知回调异常：', e)
    }
  })
}

const openSocket = () => {
  const userStore = useUserStore()
  if (!userStore.token || socket) return

  mode.value = degraded ? 'polling' : 'connecting'
  let ws
  try {
    ws = new WebSocket(wsUrl())
  } catch (e) {
    handleDisconnect()
    return
  }
  socket = ws

  ws.onopen = () => {
    connected.value = true
    failCount = 0
    reconnectDelay = RECONNECT_BASE_MS
    degraded = false
    mode.value = 'live'
    stopPolling()
    clearHeartbeat()
    heartbeatTimer = setInterval(() => {
      // 主动心跳：链路静默断开（NAT 超时等）时 send 失败触发 onclose 重连
      if (!sendFrame({ event: 'ping' })) handleDisconnect()
    }, HEARTBEAT_MS)
    refresh()
  }

  ws.onmessage = (event) => {
    let frame = null
    try {
      frame = JSON.parse(event.data)
    } catch (e) {
      return
    }
    if (!frame || !frame.event) return
    if (frame.event === 'notify' && frame.data) {
      onIncoming(frame.data)
    } else if (frame.event === 'ping') {
      sendFrame({ event: 'pong' })
    }
  }

  ws.onclose = () => {
    if (socket === ws) socket = null
    handleDisconnect()
  }

  ws.onerror = () => {
    // 统一交给 onclose 处理重连与降级
  }
}

const handleDisconnect = () => {
  connected.value = false
  clearHeartbeat()
  if (!useUserStore().token) {
    mode.value = 'idle'
    return
  }
  failCount += 1
  degraded = failCount >= DEGRADE_AFTER_FAILS
  mode.value = degraded ? 'polling' : 'connecting'
  if (degraded) {
    startPolling()
    refresh()
  }
  scheduleReconnect()
}

const scheduleReconnect = () => {
  if (reconnectTimer || !useUserStore().token) return
  // 降级后退化为固定低频探测，避免不可达时高频空转
  const delay = degraded ? RECONNECT_MAX_MS : reconnectDelay
  reconnectDelay = Math.min(reconnectDelay * 2, RECONNECT_MAX_MS)
  reconnectTimer = setTimeout(() => {
    reconnectTimer = null
    if (!useUserStore().token) return
    openSocket()
  }, delay)
}

// ==================== 轮询降级 ====================

const startPolling = () => {
  if (pollTimer || pageHidden) return
  pollTimer = setInterval(() => {
    if (pageHidden) return
    refresh()
  }, POLL_MS)
}

const stopPolling = () => {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

// ==================== 生命周期与可见性 ====================

const teardown = () => {
  clearHeartbeat()
  stopPolling()
  if (reconnectTimer) {
    clearTimeout(reconnectTimer)
    reconnectTimer = null
  }
  if (socket) {
    const ws = socket
    socket = null
    ws.onclose = null
    try {
      ws.close()
    } catch (e) {
      // 已断开的连接关闭报错可忽略
    }
  }
  connected.value = false
  degraded = false
  failCount = 0
  reconnectDelay = RECONNECT_BASE_MS
  mode.value = 'idle'
}

const ensureStarted = () => {
  const userStore = useUserStore()
  if (!userStore.token) {
    teardown()
    unreadTotal.value = 0
    unreadByType.value = {}
    latest.value = []
    mode.value = 'idle'
    return
  }
  refresh()
  openSocket()
}

if (typeof window !== 'undefined') {
  document.addEventListener('visibilitychange', () => {
    pageHidden = document.hidden
    if (pageHidden) {
      // 页面隐藏暂停轮询；WS 由服务端心跳与断线重连维护
      stopPolling()
    } else {
      refresh()
      if (degraded && !connected.value) startPolling()
    }
  })

  window.addEventListener('online', () => {
    if (!connected.value && useUserStore().token) {
      if (reconnectTimer) {
        clearTimeout(reconnectTimer)
        reconnectTimer = null
      }
      openSocket()
    }
  })
}

// ==================== 本地已读状态维护 ====================

const applyRead = (id) => {
  const target = latest.value.find((item) => item.id === id)
  if (target && !target.isRead) {
    target.isRead = 1
    unreadTotal.value = Math.max(0, unreadTotal.value - 1)
    unreadByType.value = {
      ...unreadByType.value,
      [target.type]: Math.max(0, (unreadByType.value[target.type] || 0) - 1)
    }
  }
}

const applyAllRead = () => {
  latest.value.forEach((item) => {
    item.isRead = 1
  })
  unreadTotal.value = 0
  unreadByType.value = {}
}

// ==================== 业务跳转映射 ====================

/** bizType → 详情路由；对应页面尚未上线的类型返回 null（仅标记已读不跳转） */
const BIZ_ROUTES = {
  found: (bizId) => `/found/${bizId}`,
  lost: (bizId) => `/lost/${bizId}`,
  match: () => '/match',
  claim: () => '/claim',
  notice: (bizId) => `/notice/${bizId}`
}

const resolveNotifyRoute = (notification) => {
  if (!notification?.bizType) return null
  const builder = BIZ_ROUTES[notification.bizType]
  if (!builder) return null
  const path = builder(notification.bizId)
  const resolved = routerRef?.resolve(path)
  // 目标路由未注册（如对应 TASK 尚未上线）时不跳转，避免落进 404
  if (resolved && resolved.matched.length && resolved.name === 'NotFound') return null
  return path
}

const onNotify = (handler) => {
  notifyHandlers.add(handler)
  return () => notifyHandlers.delete(handler)
}

export const useWebSocket = () => ({
  // 状态
  connected,
  mode,
  unreadTotal,
  unreadByType,
  latest,
  // 生命周期（App.vue 登录态变化时调用）
  ensureStarted,
  teardown,
  // 数据操作
  refresh,
  applyRead,
  applyAllRead,
  onNotify,
  resolveNotifyRoute
})

/** 注册全局路由引用，供 resolveNotifyRoute 判断目标页面是否已上线 */
export const registerNotifyRouter = (router) => {
  routerRef = router
}
