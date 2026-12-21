import request from './request'

/* 拾获招领接口（user_id 由后端从登录态获取；大厅分页为公开接口） */

// 招领大厅分页（仅招领中/待认领；分类/地点/时间段/关键词/排序五维筛选）
export const getFoundHallApi = (params) => {
  return request({ url: '/found/page', method: 'GET', params })
}

// 发布拾获招领（提交后状态=0 待审核；证件卡类返回 sensitiveTip）
export const createFoundApi = (data) => {
  return request({ url: '/found', method: 'POST', data })
}

// 编辑并重新提交审核（状态回待审核）
export const updateFoundApi = (id, data) => {
  return request({ url: `/found/${id}`, method: 'PUT', data })
}

// 我的招领发布列表（分页 + 状态筛选）
export const getFoundMineApi = (params) => {
  return request({ url: '/found/mine', method: 'GET', params })
}

// 招领详情（含相似推荐与代管台账信息；track=false 时浏览量不计数，编辑回填用）
export const getFoundDetailApi = (id, { track = true } = {}) => {
  return request({ url: `/found/${id}`, method: 'GET', params: { track } })
}

// 主动关闭（必填原因 2-200 字）
export const closeFoundApi = (id, reason) => {
  return request({ url: `/found/${id}/close`, method: 'PUT', data: { reason } })
}
