import request from './request'

/**
 * 公告通知 API：前台公开接口 + 管理端 /staff 端工作台接口；
 * scope 决定 NoticeEditDialog 与列表页走哪一组接口（后端 @RequireRole 校验权限）
 */

// ==================== 前台（公开） ====================

export const fetchPublicNoticePage = (params) =>
  request.get('/notice/public/page', { params })

export const fetchPublicNoticeDetail = (id) =>
  request.get(`/notice/public/${id}`)

// ==================== 管理端 / 招领处工作台共用 ====================

const endpoints = (base) => ({
  page: (params) => request.get(`${base}/page`, { params }),
  stats: () => request.get(`${base}/stats`),
  detail: (id) => request.get(`${base}/${id}`),
  create: (data) => request.post(base, data),
  update: (id, data) => request.put(`${base}/${id}`, data),
  setTop: (id, isTop) => request.put(`${base}/${id}/top`, null, { params: { isTop } }),
  online: (id) => request.put(`${base}/${id}/online`),
  offline: (id) => request.put(`${base}/${id}/offline`),
  remove: (id) => request.delete(`${base}/${id}`)
})

export const adminNoticeApi = endpoints('/admin/notice')
export const staffNoticeApi = endpoints('/staff/notice')
