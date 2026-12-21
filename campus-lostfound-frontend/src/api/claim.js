import request, { TIMEOUTS } from './request'

/* 认领申请与审核接口（防冒领核心；申请人/审核人一律由后端从登录态获取） */

// 提交认领申请（独有特征描述 10-500 字必填；返回 claimNo 与证件类提示 sensitiveTip）
export const createClaimApi = (data) => {
  return request({ url: '/claim', method: 'POST', data })
}

// 我发起的认领申请（认领中心"我发起的"时间线数据源）
export const getClaimMineApi = (params) => {
  return request({ url: '/claim/mine', method: 'GET', params })
}

// 我收到的认领审核队列（我发布的招领收到的申请；证件卡类仅可查看）
export const getClaimReceivedApi = (params) => {
  return request({ url: '/claim/received', method: 'GET', params })
}

// staff 认领审核队列（招领处代管 + 证件卡类全部；sensitiveOnly=true 仅看证件类）
export const getClaimStaffQueueApi = (params) => {
  return request({ url: '/claim/staff/queue', method: 'GET', params })
}

// 证件核验留痕记录（credential_check 非空的认领）
export const getClaimCredentialRecordsApi = (params) => {
  return request({ url: '/claim/credential/records', method: 'GET', params })
}

// 认领审核详情（三栏对照：申请人描述 / 物品登记 / AI 识别特征 + 审核上下文）
export const getClaimReviewApi = (id) => {
  return request({ url: `/claim/${id}`, method: 'GET' })
}

// 审核认领申请（action=pass/reject，理由必填；证件类须携带 credential 核验留痕）
export const auditClaimApi = (id, data) => {
  return request({ url: `/claim/${id}/audit`, method: 'PUT', data })
}

// 生成/复用 AI 辅助比对建议（真实模型调用，耗时 5~30s，单独调大超时）
export const requestClaimAiAdviceApi = (id) => {
  return request({ url: `/claim/${id}/ai-advice`, method: 'POST', timeout: TIMEOUTS.ai })
}

// 发起争议（被拒绝申请人将 dispute 置 1，管理端仲裁列表消费）
export const disputeClaimApi = (id) => {
  return request({ url: `/claim/${id}/dispute`, method: 'PUT' })
}

// 管理端仲裁列表（全平台认领，status/disputeOnly 筛选，返回分页 + statusCounts + disputeCounts）
export const getArbitrationClaimsApi = (params) => {
  return request({ url: '/admin/arbitration/claims', method: 'GET', params })
}

// 仲裁证据链详情（双方描述/物品登记/AI 建议/审核与核验留痕/仲裁留痕/同物品申请人）
export const getArbitrationDetailApi = (id) => {
  return request({ url: `/admin/arbitration/claims/${id}`, method: 'GET' })
}

// 执行仲裁动作（action=award 判定归属需 targetClaimId / close 关闭双方；说明必填）
export const arbitrationActionApi = (id, data) => {
  return request({ url: `/admin/arbitration/claims/${id}/action`, method: 'PUT', data })
}

// 双确认一：拾获方/staff 确认交还（记 handover_time；认领方调用返回 403 语义提示）
export const handoverClaimApi = (id) => {
  return request({ url: `/claim/${id}/handover`, method: 'PUT' })
}

// 双确认二：认领方确认收到（记 receive_time；两时间均非空后端触发归还联动）
export const receiveClaimApi = (id) => {
  return request({ url: `/claim/${id}/receive`, method: 'PUT' })
}
