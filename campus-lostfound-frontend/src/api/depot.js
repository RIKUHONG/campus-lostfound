import request from './request'
import { downloadExcel } from '@/utils/download'

/**
 * 实物台账（staff 专用）：入库登记 / 三态台账 / 领出登记 / 逾期扫描 / Excel 导出
 * 后端 DepotQuery：{ pageNum, pageSize, status, categoryId, keyword, beginDate, endDate }
 */

// 实物入库：台账与关联招领信息同事务生成（source=staff，招领进入待审核）
export const inboundDepotApi = (data) => {
  return request({ url: '/depot/inbound', method: 'POST', data })
}

// 台账分页（返回 page + statusCounts 三态计数 + warnCount 逾期预警数 + overdueDays 保管天数）
export const getDepotPageApi = (params) => {
  return request({ url: '/depot/page', method: 'GET', params })
}

// 领出登记（仅在库且存在验证通过的认领时可办理）
export const depotOutboundApi = (id, data = {}) => {
  return request({ url: `/depot/${id}/outbound`, method: 'POST', data })
}

// 逾期扫描（手动触发，与每日定时任务同逻辑）
export const depotOverdueScanApi = () => {
  return request({ url: '/depot/overdue-scan', method: 'POST' })
}

// 台账导出（跟随当前筛选条件，SXSSF 流式 xlsx）
export const exportDepotLedgerApi = (params, fallbackName) => {
  return downloadExcel(
    { url: '/depot/export', method: 'GET', params },
    fallbackName || `实物台账_${new Date().toISOString().slice(0, 10)}.xlsx`
  )
}

// 认领记录导出（staff 数据范围：招领处代管 + 证件卡类）
export const exportDepotClaimsApi = (params, fallbackName) => {
  return downloadExcel(
    { url: '/depot/export/claims', method: 'GET', params },
    fallbackName || `认领记录_${new Date().toISOString().slice(0, 10)}.xlsx`
  )
}
