import request from './request'

/* AI 智能匹配接口（分析流走 utils/sse.js 的 EventSource，此处仅常规请求） */

// 我的匹配列表（纯读库：按我发布的寻物 / 我发布的招领分组，含四维得分、依据、疑点与推送阈值）
export const getMatchRecordsApi = () => {
  return request({ url: '/match/records', method: 'GET' })
}
