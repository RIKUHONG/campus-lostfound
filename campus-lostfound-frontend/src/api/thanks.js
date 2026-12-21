import request from './request'

/* 感谢互评接口（归还完成后双方向各一次；感谢墙公开浏览） */

// 发表感谢评价（claimId + content 2-500 字 + rating 1-5；方向由后端按身份推导）
export const createThanksApi = (data) => {
  return request({ url: '/thanks', method: 'POST', data })
}

// 我的感谢（direction=sent 我发出的 / received 我收到的）
export const getThanksMineApi = (params) => {
  return request({ url: '/thanks/mine', method: 'GET', params })
}

// 感谢墙时间流（含累计条数/平均星级/精选数次级统计）
export const getThanksWallApi = (params) => {
  return request({ url: '/thanks/wall', method: 'GET', params })
}

/* 管理端感谢墙运营 */

// 运营列表（关键词/方向/精选/隐藏筛选，返回全量次级统计）
export const getAdminThanksApi = (params) => {
  return request({ url: '/admin/thanks/list', method: 'GET', params })
}

// 精选/取消精选（featured 布尔；精选联动首页与感谢墙精选区）
export const setThanksFeaturedApi = (id, featured) => {
  return request({ url: `/admin/thanks/${id}/featured`, method: 'PUT', params: { featured } })
}

// 隐藏/恢复（hidden 布尔；隐藏后前台不可见并连带取消精选）
export const setThanksHiddenApi = (id, hidden) => {
  return request({ url: `/admin/thanks/${id}/hidden`, method: 'PUT', params: { hidden } })
}
