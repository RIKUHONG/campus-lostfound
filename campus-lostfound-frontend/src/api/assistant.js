import request from './request'

/** 会话列表（当前用户，按最近活跃倒序） */
export const getChatSessionsApi = () => request({ url: '/ai-chat/sessions' })

/** 新建会话（sessionId 由前端生成，标题默认"新对话"，首轮对话后自动改名） */
export const createChatSessionApi = (sessionId) =>
  request({ url: '/ai-chat/session', method: 'POST', data: { sessionId, model: 'deepseek' } })

/** 会话改名 */
export const renameChatSessionApi = (sessionId, title) =>
  request({ url: '/ai-chat/session/title', method: 'PUT', data: { sessionId, title } })

/** 删除会话（连同消息） */
export const deleteChatSessionApi = (sessionId) =>
  request({ url: `/ai-chat/session/${sessionId}`, method: 'DELETE' })

/** 助手历史消息：assistant 消息含 cards（LF_CARDS 已由后端剥离解析） */
export const getAssistantMessagesApi = (sessionId) =>
  request({ url: '/assistant/messages', params: { sessionId } })
