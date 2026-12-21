import request from './request'

/* 管理端 AI 识别统计（数字与 ai_recognition 表真实数据一致） */

// 识别记录分页 + 全量统计（总次数/成功率/平均耗时/今日调用/近7日趋势）
export const getAdminRecognitionApi = (params) => {
  return request({ url: '/admin/recognition/page', method: 'GET', params })
}
