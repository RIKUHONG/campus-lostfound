import request, { TIMEOUTS } from './request'

/**
 * 多模态视觉识别（链路 A）
 * 真实模型调用耗时 5~20s，超时单独设 90s（≥60s 要求），不走默认超时
 * @param {object} data - { fileUrl: 图片地址（/uploads 本地路径或公网直链）, bizType: found/lost/depot }
 * @returns {Promise<{ categoryId, durationMs, result }>}
 */
export const recognizeImageApi = (data) => {
  return request({
    url: '/ai/vision/recognize',
    method: 'POST',
    data,
    timeout: TIMEOUTS.ai
  })
}
