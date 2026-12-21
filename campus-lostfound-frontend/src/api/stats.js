import request from './request'
import { downloadExcel } from '@/utils/download'

/**
 * 数据看板接口（后端 StatsService 统一口径：staff / admin / portal 三视角共用）
 */

// 招领处看板聚合：range = month 本月 / quarter 近3月 / half 近半年，返回指标+四区块数据
export const getStaffDashboardApi = (range = 'month') => {
  return request({ url: '/staff/stats/dashboard', method: 'GET', params: { range } })
}

// 管理端全局看板聚合：range = 30d 近30天 / quarter 近3月 / half 近半年；
// categoryId / locationId 可组合（选大类/校区自动归并子级），联动全部 8 类图表
export const getAdminDashboardApi = (params = {}) => {
  return request({ url: '/admin/stats/dashboard', method: 'GET', params })
}

// 月度报表导出（近 N 月逐月发布/认领/归还/找回率汇总，真实下载 xlsx）
export const exportMonthlyReportApi = (months = 6) => {
  return downloadExcel(
    { url: '/admin/stats/report/export', method: 'GET', params: { months } },
    `平台月度报表_${new Date().toISOString().slice(0, 10)}.xlsx`
  )
}
