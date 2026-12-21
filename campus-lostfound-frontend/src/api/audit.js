import request from './request'

/* 管理端内容审核（审核人由后端从登录态获取） */

// 生命周期分页（type=found/lost；状态/关键词/分类/校区/来源/提交时间组合筛选）
export const getAuditPageApi = (type, params) => {
  return request({ url: '/admin/audit/page', method: 'GET', params: { type, ...params } })
}

// 两类信息各状态计数（状态 tab 角标数据源）
export const getAuditCountsApi = () => {
  return request({ url: '/admin/audit/counts', method: 'GET' })
}

// 审核详情预览（原文/图片组/AI 特征/敏感词命中/审核留痕一次返回）
export const getAuditDetailApi = (type, id) => {
  return request({ url: `/admin/audit/${type}/${id}`, method: 'GET' })
}

// 审核动作（action: pass-通过 / reject-驳回 / takedown-违规下架，后两者理由必填）
export const auditFoundApi = (id, data) => {
  return request({ url: `/admin/audit/found/${id}`, method: 'PUT', data })
}

export const auditLostApi = (id, data) => {
  return request({ url: `/admin/audit/lost/${id}`, method: 'PUT', data })
}
