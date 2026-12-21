import request from '@/api/request'

const XLSX_MIME = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'

/**
 * Excel 导出通用下载：axios blob + 原生 a 标签触发浏览器真实下载
 * 文件名优先取 Content-Disposition，兜底用调用方默认名
 */
export const downloadExcel = async (config, fallbackName) => {
  const response = await request({
    ...config,
    responseType: 'blob',
    timeout: 120000
  })
  // 服务端异常时会以 JSON 返回业务错误（HTTP 200），按 MIME 嗅探并透出可读信息
  if (response.data?.type === 'application/json') {
    const text = await response.data.text()
    let message = '导出失败，请稍后重试'
    try {
      message = JSON.parse(text)?.message || message
    } catch {
      /* 响应体非 JSON 文本时使用默认提示 */
    }
    throw new Error(message)
  }
  const blob = new Blob([response.data], { type: XLSX_MIME })
  const disposition = response.headers?.['content-disposition'] || ''
  const starMatch = disposition.match(/filename\*=UTF-8''([^;]+)/i)
  const plainMatch = disposition.match(/filename="?([^";]+)"?/i)
  let fileName = fallbackName
  if (starMatch?.[1]) {
    fileName = decodeURIComponent(starMatch[1])
  } else if (plainMatch?.[1]) {
    fileName = decodeURIComponent(plainMatch[1])
  }
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = fileName
  document.body.appendChild(anchor)
  anchor.click()
  document.body.removeChild(anchor)
  URL.revokeObjectURL(url)
  return fileName
}
