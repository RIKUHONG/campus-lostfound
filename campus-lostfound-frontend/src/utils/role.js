/**
 * 三角色元数据（全项目唯一事实源：user / staff / admin）
 * 标签色约定：admin 品牌蓝 / staff 柔和青 / user 中性灰
 */
const ROLE_META = {
  admin: { code: 'admin', label: '平台管理员', color: '#2563EB', bg: 'rgba(37, 99, 235, 0.07)', border: 'rgba(37, 99, 235, 0.32)' },
  staff: { code: 'staff', label: '失物招领处', color: '#0E9488', bg: 'rgba(14, 148, 136, 0.07)', border: 'rgba(14, 148, 136, 0.32)' },
  user: { code: 'user', label: '师生用户', color: '#6B7280', bg: 'rgba(107, 114, 128, 0.08)', border: 'rgba(107, 114, 128, 0.32)' }
}

const ROLE_ALIAS = { student: 'user', teacher: 'user' }

export const normalizeRole = (rawRole) => {
  const r = String(rawRole || '').trim().toLowerCase()
  return ROLE_ALIAS[r] || (ROLE_META[r] ? r : 'user')
}

export const roleMeta = (rawRole) => ROLE_META[normalizeRole(rawRole)]

export const ROLE_OPTIONS = [
  { value: 'user', label: '师生用户' },
  { value: 'staff', label: '失物招领处' },
  { value: 'admin', label: '平台管理员' }
]
