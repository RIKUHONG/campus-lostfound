import request from './request'

/* 办事指南接口（前台公开浏览 + 管理端维护） */

// 上线指南列表（category 可选过滤，不传返回全部分类）
export const getGuideListApi = (params) => {
  return request({ url: '/guide/list', method: 'GET', params })
}

// 管理端维护列表（含下线条目；分类/关键词/状态组合筛选）
export const getAdminGuideListApi = (params) => {
  return request({ url: '/admin/guide/list', method: 'GET', params })
}

// 新增指南
export const createGuideApi = (data) => {
  return request({ url: '/admin/guide', method: 'POST', data })
}

// 编辑指南
export const updateGuideApi = (id, data) => {
  return request({ url: `/admin/guide/${id}`, method: 'PUT', data })
}

// 删除指南
export const deleteGuideApi = (id) => {
  return request({ url: `/admin/guide/${id}`, method: 'DELETE' })
}

// 上线/下线
export const setGuideStatusApi = (id, status) => {
  return request({ url: `/admin/guide/${id}/status`, method: 'PUT', params: { status } })
}

// 分类内上移/下移（direction=up/down）
export const moveGuideApi = (id, direction) => {
  return request({ url: `/admin/guide/${id}/move`, method: 'PUT', params: { direction } })
}
