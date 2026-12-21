import request from './request'

/**
 * 站内消息中心 API：铃铛下拉与消息中心页共用；
 * 实时性由 useWebSocket 负责（在线 WS 推送、离线降级轮询本组接口）
 */

export const fetchNotificationPage = (params) =>
  request.get('/notification/page', { params })

export const fetchUnreadCount = () => request.get('/notification/unread-count')

export const fetchLatestNotifications = (limit = 5) =>
  request.get('/notification/latest', { params: { limit } })

export const markNotificationRead = (id) => request.put(`/notification/${id}/read`)

export const markAllNotificationsRead = () => request.put('/notification/read-all')
