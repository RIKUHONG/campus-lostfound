import request from './request'

/* 门户首页接口（公开，未登录可浏览） */

// 首页聚合：最新拾获/寻物、分类树、高找回率榜、高发地点榜、感谢精选、最新公告一次返回
export const getPortalHomeApi = () => {
  return request({ url: '/portal/home', method: 'GET' })
}
