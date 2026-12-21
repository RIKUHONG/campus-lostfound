/** 剪贴板复制（clipboard API 优先，http 环境 / 旧浏览器降级 execCommand） */
export const copyText = async (text) => {
  const value = text ?? ''
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(value)
      return true
    }
  } catch (e) {
    // 非安全上下文等场景走降级方案
  }
  try {
    const holder = document.createElement('textarea')
    holder.value = value
    holder.setAttribute('readonly', '')
    holder.style.position = 'fixed'
    holder.style.opacity = '0'
    document.body.appendChild(holder)
    holder.select()
    const copied = document.execCommand('copy')
    document.body.removeChild(holder)
    return copied
  } catch (e) {
    return false
  }
}
