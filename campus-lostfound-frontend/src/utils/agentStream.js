/** Incremental SSE decoder: packet boundaries never define message boundaries. */
export const createSseDecoder = (onEvent) => {
  let buffer = ''
  const dispatch = (frame) => {
    let event = 'message'
    const lines = []
    for (const line of frame.split(/\r?\n/)) {
      if (line.startsWith('event:')) event = line.slice(6).trim()
      if (line.startsWith('data:')) lines.push(line.slice(5).replace(/^ /, ''))
    }
    if (!lines.length) return
    const raw = lines.join('\n')
    let data = raw
    try { data = JSON.parse(raw) } catch { /* protocol completion may be [DONE] */ }
    onEvent(event, data)
  }
  return {
    push(chunk) {
      buffer += chunk
      let match
      while ((match = /\r?\n\r?\n/.exec(buffer))) {
        dispatch(buffer.slice(0, match.index))
        buffer = buffer.slice(match.index + match[0].length)
      }
    },
    finish() { if (buffer.trim()) dispatch(buffer); buffer = '' }
  }
}

export const normalizeAgentMessage = (message) => {
  const trace = message.trace || {}
  const legacySources = (message.cards || []).filter(card => card.item?.id).map(card => ({
    ...card.item, id:`${card.type}:${card.item.id}`, type:card.type,
    url:card.type === 'guide' ? `/guide?focus=${card.item.id}` : `/${card.type}/${card.item.id}`
  }))
  return { reasoning:'',plan:[],tools:[],sources:[],images:[],followups:[],cards:[],metrics:null,
    streaming:false,stopped:false,error:null,...message,...trace,
    sources:trace.sources || message.sources || legacySources,
    content:message.content || '',stopped:trace.status === 'stopped' || !!message.stopped }
}
const upsert = (list, item) => {
  const index = list.findIndex((entry) => entry.id === item.id)
  if (index < 0) list.push(item)
  else list[index] = { ...list[index], ...item }
}
export const applyAgentEvent = (reply, event, data) => {
  if (event === 'meta') { Object.assign(reply,data); reply.streaming = true }
  else if (event === 'reasoning') reply.reasoning += typeof data === 'string' ? data : data.text || ''
  else if (event === 'plan') reply.plan = Array.isArray(data) ? data : data.steps || []
  else if (event === 'step') upsert(reply.plan,data)
  else if (event === 'tool') upsert(reply.tools,data)
  else if (event === 'sources') for (const item of data || []) upsert(reply.sources,item)
  else if (event === 'content') { reply.phase = 'writing'; reply.content += typeof data === 'string' ? data : data.text || '' }
  else if (event === 'action') reply.action = data
  else if (event === 'followup') reply.followups = data
  else if (event === 'metrics') reply.metrics = data
  else if (event === 'error') { reply.error = data.message || '任务执行失败'; reply.streaming = false }
  else if (event === 'done') {
    reply.streaming = false
    reply.status = data?.status || 'completed'
    reply.stopped = reply.status === 'stopped'
  }
}
