import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import router from '@/router'

// 请求超时预设（毫秒）：AI 类接口（视觉识别/匹配分析/帮写描述）真实模型调用
// 耗时 5~30s，调用时传 { timeout: TIMEOUTS.ai } 单独调大，其余接口用默认值
export const TIMEOUTS = {
  default: 30000,
  ai: 90000,        // AI 长耗时接口（视觉识别 ≥60s 要求）
  upload: 120000    // 文件上传
}

// 创建axios实例
const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: TIMEOUTS.default,
  headers: {
    'Content-Type': 'application/json'
  }
})

// 请求拦截器
request.interceptors.request.use(
  (config) => {
    const userStore = useUserStore()
    if (userStore.token) {
      config.headers.Authorization = `Bearer ${userStore.token}`
    }
    return config
  },
  (error) => {
    console.error('请求错误:', error)
    return Promise.reject(error)
  }
)

// 响应拦截器
request.interceptors.response.use(
  (response) => {
    // blob 响应（Excel / 文件下载）：原样返回完整 response，保留二进制数据与响应头
    // （Content-Disposition 中的文件名需要读取 headers，不能进入下方 JSON 归一化分支）
    if (response.config?.responseType === 'blob') {
      return response
    }

    const { data } = response

    // 统一处理响应数据结构 - 后端返回格式：{code, message, data, success}
    // 注意：后端 Result.code 常为字符串 "200"，但前端容易写 res.code === 200
    if (data && typeof data === 'object') {
      const rawCode = data.code
      const codeStr = rawCode === undefined || rawCode === null ? undefined : String(rawCode)
      const codeNum = codeStr && /^\d+$/.test(codeStr) ? Number(codeStr) : undefined

      const success =
        typeof data.success === 'boolean'
          ? data.success
          : codeStr !== undefined
            ? codeStr === '200'
            : true

      return {
        ...data,
        ...(rawCode !== undefined ? { code: codeNum ?? rawCode } : {}),
        success,
        message: data.message || (success ? '操作成功' : '操作失败')
      }
    }

    // 如果不是标准对象响应，默认认为请求成功
    return { success: true, data, message: 'success' }
  },
  (error) => {
    const { response, message } = error
    const userStore = useUserStore()

    // 处理不同的错误状态
    if (response) {
      const { status, data } = response

      switch (status) {
        case 401:
          ElMessage.error('登录已过期，请重新登录')
          userStore.logout()
          if (router.currentRoute.value?.path !== '/login') {
            router.replace('/login')
          }
          break
        case 403:
          ElMessage.error('没有权限访问该资源')
          break
        case 404:
          ElMessage.error('请求的资源不存在')
          break
        case 500:
          ElMessage.error('服务器内部错误')
          break
        default:
          ElMessage.error(data?.message || `请求失败 (${status})`)
      }
    } else if (message.includes('timeout')) {
      ElMessage.error('请求超时，请检查网络连接')
    } else if (message.includes('Network Error')) {
      ElMessage.error('网络连接错误，请检查网络')
    } else {
      ElMessage.error('请求失败，请稍后重试')
    }

    return Promise.reject(error)
  }
)

export default request