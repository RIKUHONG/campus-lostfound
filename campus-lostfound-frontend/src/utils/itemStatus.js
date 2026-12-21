/**
 * 物品信息状态字典（前端展示口径，与后端 common/ItemStatus 状态值一致）
 * tone 对应淡色描边小胶囊样式类（styles 内定义），状态色仅用于角标弱化呈现
 */
export const FOUND_STATUS_META = {
  0: { label: '待审核', tone: 'auditing' },
  1: { label: '招领中', tone: 'open' },
  2: { label: '待认领', tone: 'claiming' },
  3: { label: '已归还', tone: 'returned' },
  4: { label: '已关闭', tone: 'closed' }
}

export const LOST_STATUS_META = {
  0: { label: '待审核', tone: 'auditing' },
  1: { label: '寻找中', tone: 'open' },
  2: { label: '已找到', tone: 'returned' },
  3: { label: '已关闭', tone: 'closed' }
}

export const foundStatusMeta = (status) =>
  FOUND_STATUS_META[status] || { label: String(status), tone: 'closed' }

export const lostStatusMeta = (status) =>
  LOST_STATUS_META[status] || { label: String(status), tone: 'closed' }

/**
 * 是否可编辑：招领 待认领/已归还 不可编辑；寻物 已找到 不可编辑
 * 已关闭可编辑（重新提交后状态回待审核，即"重新上架"）
 */
export const isFoundEditable = (status) => status !== 2 && status !== 3
export const isLostEditable = (status) => status !== 2

/**
 * 是否可主动关闭：已归还/已找到/已关闭无需再关
 */
export const isFoundClosable = (status) => status !== 3 && status !== 4
export const isLostClosable = (status) => status !== 2 && status !== 3
