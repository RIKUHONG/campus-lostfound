import { useUserStore } from '@/stores/user'

/**
 * SSE 客户端封装（原生 EventSource，GET 请求）
 * 匹配分析与 寻物智能体两处复用：支持命名事件分发、[DONE] 结束标记识别、
 * 连接异常回调与手动关闭；EventSource 无法携带 Authorization 头，
 * 登录态以 token query 参数传递（后端 JwtAuthenticationFilter 已兼容）
 *
 * 用法：
 *   const stream = createEventStream({
 *     url: '/match/analyze-stream',
 *     params: { foundItemId: 12 },
 *     handlers: { phase: (data) => {}, result: (data) => {} },
 *     onDone: () => {},
 *     onError: (message) => {}
 *   })
 *   stream.close()
 */
export const createEventStream = ({ url, params = {}, handlers = {}, onDone, onError }) => {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      query.append(key, String(value))
    }
  })
  const userStore = useUserStore()
  if (userStore.token) {
    query.append('token', userStore.token)
  }

  const fullUrl = `${import.meta.env.VITE_API_BASE_URL || '/api'}${url}?${query.toString()}`
  const source = new EventSource(fullUrl)
  let done = false

  const safeJson = (raw) => {
    if (typeof raw !== 'string') return raw
    try {
      return JSON.parse(raw)
    } catch (e) {
      return raw
    }
  }

  const fail = (message) => {
    if (done) return
    done = true
    close()
    onError?.(message || '连接已中断，请重试')
  }

  const close = () => {
    source.close()
  }

  // 后端未指定事件名的数据（如 [DONE] 结束标记）走默认 message 事件
  source.addEventListener('message', (event) => {
    if (done) return
    const data = event.data?.trim()
    if (data === '[DONE]') {
      done = true
      close()
      onDone?.()
    }
  })

  Object.keys(handlers).forEach((name) => {
    source.addEventListener(name, (event) => {
      if (done) return
      handlers[name](safeJson(event.data))
    })
  })

  source.onerror = () => {
    // readyState CLOSED：服务端已结束或连接失败；CONNECTING：自动重连中，等待超时由调用方兜底
    if (source.readyState === EventSource.CLOSED) {
      fail('连接已断开')
    }
  }

  return { close }
}
