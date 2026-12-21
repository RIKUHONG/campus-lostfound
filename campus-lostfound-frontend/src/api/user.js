import request from './request'

// 用户登录
export const loginApi = (data) => {
  return request({
    url: '/auth/login',
    method: 'POST',
    data
  })
}

// 用户注册
export const registerApi = (data) => {
  return request({
    url: '/auth/register',
    method: 'POST',
    data
  })
}

// 获取用户信息
export const getUserInfoApi = () => {
  return request({
    url: '/user/info',
    method: 'GET'
  })
}

// 更新用户信息
export const updateUserInfoApi = (data) => {
  return request({
    url: '/user/profile',
    method: 'PUT',
    data
  })
}

// 获取当前用户基本信息与师生身份档案（合并视图）
export const getProfileDetailApi = () => {
  return request({
    url: '/user/profile/detail',
    method: 'GET'
  })
}

// 保存基本信息与师生身份档案（学号/院系/联系电话/领取地址）
export const updateProfileDetailApi = (data) => {
  return request({
    url: '/user/profile/detail',
    method: 'PUT',
    data
  })
}

// 更新用户头像
export const updateAvatarApi = (avatarUrl) => {
  return request({
    url: '/user/avatar',
    method: 'PUT',
    data: { avatarUrl }
  })
}

// 修改密码
export const changePasswordApi = (oldPassword, newPassword) => {
  return request({
    url: '/user/password',
    method: 'PUT',
    params: { oldPassword, newPassword }
  })
}