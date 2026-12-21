import {
  Aim,
  DocumentChecked,
  Stamp,
  Box,
  Notification,
  InfoFilled,
  Bell
} from '@element-plus/icons-vue'

/**
 * 站内消息类型元数据：铃铛下拉与消息中心共用；
 * icon 为统一风格线性图标（禁 emoji），label 与后端 NotifyType 常量对齐
 */
export const NOTIFY_TYPES = [
  { value: 'MATCH', label: '匹配命中', icon: Aim, desc: 'AI 比对达到阈值时双方收到的提醒' },
  { value: 'AUDIT', label: '审核结果', icon: DocumentChecked, desc: '发布信息的通过与驳回通知' },
  { value: 'CLAIM', label: '认领动态', icon: Stamp, desc: '认领申请与审核的每步进展' },
  { value: 'RETURN', label: '归还提醒', icon: Box, desc: '双确认交还与收到的确认通知' },
  { value: 'NOTICE', label: '公告', icon: Notification, desc: '平台公告与招领处通知' },
  { value: 'SYSTEM', label: '系统通知', icon: InfoFilled, desc: '账号与平台运行相关通知' }
]

const META_MAP = Object.fromEntries(NOTIFY_TYPES.map((meta) => [meta.value, meta]))

export const notifyMeta = (type) =>
  META_MAP[type] || { value: type, label: type, icon: Bell, desc: '' }

/** 相对时间展示：刚刚 / N 分钟前 / N 小时前 / 昨天 / MM-DD / YYYY-MM-DD */
export const relativeTime = (time) => {
  if (!time) return ''
  const date = new Date(String(time).replace('T', ' '))
  if (Number.isNaN(date.getTime())) return time
  const diff = Date.now() - date.getTime()
  const minutes = Math.floor(diff / 60000)
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  if (days === 1) return '昨天'
  const sameYear = date.getFullYear() === new Date().getFullYear()
  const pad = (n) => String(n).padStart(2, '0')
  return sameYear
    ? `${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
    : `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}
