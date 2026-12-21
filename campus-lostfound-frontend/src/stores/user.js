import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { loginApi, registerApi, getUserInfoApi } from '@/api/user'
import { normalizeRole } from '@/utils/role'

export const useUserStore = defineStore('user', () => {
  // 状态
  const user = ref(JSON.parse(localStorage.getItem('user') || 'null'))
  const token = ref(localStorage.getItem('token') || '')

  // 计算属性
  const isLoggedIn = computed(() => !!token.value && !!user.value)
  // 角色归一化：user-师生用户 / staff-失物招领处工作人员 / admin-管理员
  const role = computed(() => normalizeRole(user.value?.role))
  const isAdmin = computed(() => role.value === 'admin')
  const isStaff = computed(() => role.value === 'staff')
  const isUser = computed(() => role.value === 'user')

  // 动作
  const setToken = (newToken) => {
    token.value = newToken
    if (newToken) {
      localStorage.setItem('token', newToken)
    } else {
      localStorage.removeItem('token')
    }
  }

  const setUser = (userData) => {
    if (!userData) {
      user.value = null
      localStorage.removeItem('user')
      return
    }
    const nextUser = { ...(user.value || {}), ...userData }
    if (nextUser.role) nextUser.role = normalizeRole(nextUser.role)
    user.value = nextUser
    localStorage.setItem('user', JSON.stringify(user.value))
  }

  const login = async (credentials) => {
    try {
      const response = await loginApi(credentials)
      if (response.success) {
        setToken(response.data.token)
        setUser(response.data.user)
        ElMessage.success('登录成功')
        return { success: true }
      } else {
        ElMessage.error(response.message || '登录失败')
        return { success: false, message: response.message }
      }
    } catch (error) {
      console.error('登录错误:', error)
      ElMessage.error('登录过程中发生错误')
      return { success: false, message: '登录过程中发生错误' }
    }
  }

  const register = async (userData) => {
    try {
      const response = await registerApi(userData)
      if (response.success) {
        ElMessage.success('注册成功，请登录')
        return { success: true }
      } else {
        ElMessage.error(response.message || '注册失败')
        return { success: false, message: response.message }
      }
    } catch (error) {
      console.error('注册错误:', error)
      ElMessage.error('注册过程中发生错误')
      return { success: false, message: '注册过程中发生错误' }
    }
  }

  const logout = () => {
    setToken('')
    setUser(null)
    ElMessage.success('已退出登录')
  }

  const getUserInfo = async () => {
    try {
      const response = await getUserInfoApi()
      if (response.success) {
        setUser(response.data)
        return { success: true }
      } else {
        logout()
        return { success: false }
      }
    } catch (error) {
      console.error('获取用户信息错误:', error)
      logout()
      return { success: false }
    }
  }

  // 初始化时获取用户信息
  if (token.value) {
    getUserInfo()
  }

  return {
    // 状态
    user,
    token,
    // 计算属性
    isLoggedIn,
    isAdmin,
    isStaff,
    isUser,
    role,
    // 动作
    login,
    register,
    logout,
    getUserInfo,
    setUser,
    setToken
  }
})