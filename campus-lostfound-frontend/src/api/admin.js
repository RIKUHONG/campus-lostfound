import request from './request'

// 获取管理员仪表盘数据
export const getDashboardApi = () => {
  return request({
    url: '/admin/dashboard',
    method: 'GET'
  })
}

// 用户分页列表（支持 keyword/role/status 筛选，携带师生身份档案）
export const getUserListApi = (params) => {
  return request({
    url: '/admin/users',
    method: 'GET',
    params
  })
}

// 创建用户（可指定三角色）
export const createUserApi = (data) => {
  return request({
    url: '/admin/users',
    method: 'POST',
    data
  })
}

// 更新用户（白名单字段，含学号/院系档案）
export const updateUserApi = (userId, data) => {
  return request({
    url: `/admin/users/${userId}`,
    method: 'PUT',
    data
  })
}

// 切换用户角色（user/staff/admin，切换后重新登录进入对应端）
export const updateUserRoleApi = (userId, role) => {
  return request({
    url: `/admin/users/${userId}/role`,
    method: 'PUT',
    params: { role }
  })
}

// 更新用户状态（启用/禁用）
export const updateUserStatusApi = (userId, status) => {
  return request({
    url: `/admin/users/${userId}/status`,
    method: 'PUT',
    params: { status }
  })
}

// 重置用户密码
export const resetUserPasswordApi = (userId, newPassword) => {
  return request({
    url: `/admin/users/${userId}/reset-password`,
    method: 'PUT',
    params: { newPassword }
  })
}

// 删除用户
export const deleteUserApi = (userId) => {
  return request({
    url: `/admin/users/${userId}`,
    method: 'DELETE'
  })
}

// 三角色定义与真实用户数统计
export const getRoleStatsApi = () => {
  return request({
    url: '/admin/roles',
    method: 'GET'
  })
}
