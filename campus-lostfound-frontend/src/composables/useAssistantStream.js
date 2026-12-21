import { nextTick, onUnmounted, reactive, ref } from 'vue'
import { useUserStore } from '@/stores/user'
import { createSseDecoder, applyAgentEvent, normalizeAgentMessage } from '@/utils/agentStream'

export const createAssistantReply = () => reactive(normalizeAgentMessage({role:'assistant',content:'',streaming:true}))

export const useAssistantStream = () => {
  const streaming = ref(false)
  let active = null
  const base = import.meta.env.VITE_API_BASE_URL || '/api'
  const headers = () => ({'Content-Type':'application/json', Authorization:`Bearer ${useUserStore().token}`})

  const start = (sessionId, message, options = {}) => {
    const reply = createAssistantReply()
    reply.startedAt = Date.now()
    const controller = new AbortController()
    const state = { reply, controller, settled:false }
    active = state
    streaming.value = true
    const settle = () => {
      if (state.settled) return
      state.settled = true
      reply.streaming = false
      if (active === state) { active = null; streaming.value = false }
      options.onSettled?.(reply)
    }
    const execute = async () => {
      try {
        const response = await fetch(`${base}/assistant/run`, {
          method:'POST', headers:headers(), signal:controller.signal,
          body:JSON.stringify({sessionId,message, images:options.images || [],regenerate:!!options.regenerate,
            retryMessageId:options.retryMessageId,retryToolId:options.retryToolId})
        })
        if (!response.ok || !response.headers.get('content-type')?.includes('text/event-stream')) {
          const body = await response.json().catch(() => ({}))
          throw new Error(body.message || `助手连接失败，服务器返回 HTTP ${response.status}`)
        }
        const reader = response.body.getReader()
        const utf8 = new TextDecoder()
        let terminal = false
        const decoder = createSseDecoder((event,data) => {
          if (state.settled) return
          applyAgentEvent(reply,event,data)
          if (event === 'done') terminal = true
        })
        while (!state.settled) {
          const {value,done} = await reader.read()
          if (done) break
          decoder.push(utf8.decode(value,{stream:true}))
          // Render arrived provider deltas at the browser's natural frame boundary.
          await nextTick()
          if (document.visibilityState === 'visible') await new Promise(requestAnimationFrame)
          if (terminal) break
        }
        decoder.push(utf8.decode())
        decoder.finish()
        if (!terminal && !reply.stopped) throw new Error('连接提前中断，已收到的结果已保留，请重试以继续任务')
      } catch (e) {
        if (e.name !== 'AbortError' && !reply.stopped) reply.error = e.message || '任务执行失败，请稍后重试'
      } finally { settle() }
    }
    execute()
    return reply
  }
  const stop = () => {
    const state = active
    if (!state || state.settled) return
    const reply = state.reply
    reply.stopped = true
    reply.status = 'stopped'
    reply.streaming = false
    reply.metrics = { ...reply.metrics, durationMs: Math.max(0, Date.now() - reply.startedAt), steps:reply.plan.length, toolCalls:reply.tools.length }
    for (const step of reply.plan) if (step.status === 'running' || step.status === 'pending') step.status = 'stopped'
    for (const tool of reply.tools) if (tool.status === 'running') tool.status = 'stopped'
    const stopServer = reply.runId
      ? fetch(`${base}/assistant/runs/${reply.runId}/stop`,{method:'POST',headers:headers(),keepalive:true})
      : Promise.resolve()
    stopServer.catch(() => { reply.error = '本地已停止接收，服务端停止请求未成功，请稍后查看执行记录' })
      .finally(() => state.controller.abort())
    state.settled = true
    if (active === state) { active = null; streaming.value = false }
    // Closing the response also triggers server-side cancellation if meta has not arrived.
    if (!reply.runId) state.controller.abort()
  }
  onUnmounted(stop)
  return {streaming,start,stop}
}
