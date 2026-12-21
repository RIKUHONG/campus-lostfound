import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { auditFoundApi, auditLostApi } from '@/api/audit'

/**
 * 审核动作执行（工作台与生命周期抽屉共用）
 * pass 直接执行；reject / takedown 由调用方先收集理由再传入
 */
export const useAuditAction = () => {
  const busy = ref(false)

  const runAudit = async (item, action, reason) => {
    if (!item) return false
    busy.value = true
    try {
      const api = item.type === 'found' ? auditFoundApi : auditLostApi
      const res = await api(item.id, reason ? { action, reason } : { action })
      if (res.success) {
        ElMessage.success(res.message || '操作成功')
        return true
      }
      ElMessage.error(res.message || '操作失败，请稍后重试')
      return false
    } finally {
      busy.value = false
    }
  }

  return { busy, runAudit }
}
