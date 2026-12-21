/**
 * 认领申请状态字典与时间线构建（与后端 common/ClaimStatus 状态值一致）
 * tone 对应淡色描边小胶囊样式类；拒绝分支用 danger（淡红描边，全局 styles 定义）
 */
export const CLAIM_STATUS_META = {
  0: { label: '待验证', tone: 'auditing' },
  1: { label: '验证通过', tone: 'claiming' },
  2: { label: '已拒绝', tone: 'danger' },
  3: { label: '已归还', tone: 'returned' },
  4: { label: '已关闭', tone: 'closed' }
}

export const CLAIM_STATUS_TABS = [
  { value: null, label: '全部' },
  { value: 0, label: '待验证' },
  { value: 1, label: '验证通过' },
  { value: 2, label: '已拒绝' },
  { value: 3, label: '已归还' },
  { value: 4, label: '已关闭' }
]

export const claimStatusMeta = (status) =>
  CLAIM_STATUS_META[status] || { label: String(status), tone: 'closed' }

export const claimStatusCount = (counts, status) => Number(counts?.[status] ?? 0)

/** LocalDateTime 统一展示（ISO 或带 T 均兼容） */
export const formatClaimTime = (value, { full = false } = {}) => {
  if (!value) return ''
  const text = String(value).replace('T', ' ')
  return full ? text.slice(0, 19) : text.slice(5, 16)
}

/**
 * 认领状态时间线步骤（我发起的 / 我收到的两视角共用同一渲染口径）
 * 每步：{ key, label, time, state: done|active|wait, tone }
 * rejected/closed 为终态分支，归还完成仅 verified 之后可达
 */
export const buildClaimTimeline = (claim) => {
  if (!claim) return []
  const status = claim.status
  const submitTime = formatClaimTime(claim.createTime)
  const verifyTime = formatClaimTime(claim.verifyTime)
  const finishTime = formatClaimTime(claim.receiveTime || claim.handoverTime)
  const steps = [
    { key: 'submit', label: '提交申请', time: submitTime, state: 'done', tone: 'done' },
    { key: 'pending', label: '待验证', time: '', state: status === 0 ? 'active' : 'done', tone: 'done' }
  ]

  if (status === 2) {
    steps.push({ key: 'result', label: '已拒绝', time: verifyTime, state: 'active', tone: 'danger' })
    return steps
  }
  if (status === 4) {
    steps.push({ key: 'result', label: '已关闭', time: verifyTime, state: 'active', tone: 'closed' })
    return steps
  }

  steps.push({
    key: 'result',
    label: status === 3 ? '验证通过' : '验证通过',
    time: verifyTime,
    state: status >= 1 ? (status === 3 ? 'done' : 'active') : 'wait',
    tone: 'done'
  })
  steps.push({
    key: 'return',
    label: '已归还',
    time: finishTime,
    state: status === 3 ? 'active' : 'wait',
    tone: 'done'
  })
  return steps
}
