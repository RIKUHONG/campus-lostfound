import request from './request'

/* 寻物启事接口（与拾获招领同构，仅时间字段为丢失时间；大厅分页为公开接口） */

// 寻物大厅分页（仅寻找中；分类/地点/时间段/关键词/排序五维筛选）
export const getLostHallApi = (params) => {
  return request({ url: '/lost/page', method: 'GET', params })
}

// 发布寻物启事（提交后状态=0 待审核；证件卡类返回 sensitiveTip）
export const createLostApi = (data) => {
  return request({ url: '/lost', method: 'POST', data })
}

// 编辑并重新提交审核（状态回待审核）
export const updateLostApi = (id, data) => {
  return request({ url: `/lost/${id}`, method: 'PUT', data })
}

// 我的寻物发布列表（分页 + 状态筛选）
export const getLostMineApi = (params) => {
  return request({ url: '/lost/mine', method: 'GET', params })
}

// 寻物详情（含相似推荐；track=false 时浏览量不计数，编辑回填用）
export const getLostDetailApi = (id, { track = true } = {}) => {
  return request({ url: `/lost/${id}`, method: 'GET', params: { track } })
}

// 主动关闭（必填原因 2-200 字）
export const closeLostApi = (id, reason) => {
  return request({ url: `/lost/${id}/close`, method: 'PUT', data: { reason } })
}
