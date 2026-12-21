import request, { TIMEOUTS } from './request'

/**
 * AI 帮写（发布描述扩写）：一句话要点 -> 规范描述
 * 真实调用对话模型（计入 chat 限流），单次 3~10s，超时单独放大
 * @param {object} data - { type: found/lost, brief: 一句话要点 }
 * @returns {Promise<{ description: string }>}
 */
export const aiDescribeApi = (data) => {
  return request({
    url: '/ai/writing/describe',
    method: 'POST',
    data,
    timeout: TIMEOUTS.ai
  })
}
