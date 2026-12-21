/**
 * URL处理工具
 * 用于统一处理图片资源路径
 */

/**
 * 获取静态资源基础URL
 * 关键：必须保持 /api 前缀，因为uploads也需要通过/api代理访问
 */
export const getStaticBaseUrl = () => {
    return import.meta.env.VITE_API_BASE_URL || '/api'
}

/**
 * 格式化图片URL
 * 支持两种格式：
 * 1. 相对路径：/uploads/2026/01/01/xxx.jpg（本地上传）
 * 2. 完整URL：https://example.com/xxx.png（网络链接）
 * 
 * @param {string} url - 原始URL
 * @returns {string} - 格式化后的URL
 */
export const formatImageUrl = (url) => {
    if (!url) return ''

    // 如果是完整URL（http或https开头），直接使用
    if (url.startsWith('http://') || url.startsWith('https://')) {
        return url
    }

    // 如果是相对路径，拼接基础URL
    // 相对路径格式：/uploads/2026/01/01/xxx.jpg
    // 拼接后格式：http://localhost:8080/api/uploads/2026/01/01/xxx.jpg
    const baseUrl = getStaticBaseUrl()
    return `${baseUrl}${url}`
}

/**
 * 格式化头像URL（formatImageUrl的别名，语义更明确）
 */
export const formatAvatarUrl = formatImageUrl

