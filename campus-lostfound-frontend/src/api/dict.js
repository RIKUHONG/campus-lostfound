import request from './request'

/* ---------- 公开字典（前台发布表单级联 / 大厅筛选共用） ---------- */

// 启用的分类树（两级）
export const getCategoryTreeApi = () => {
  return request({ url: '/category/tree', method: 'GET' })
}

// 启用的地点树（校区 → 建筑/区域）
export const getLocationTreeApi = () => {
  return request({ url: '/location/tree', method: 'GET' })
}

/* ---------- 分类管理（admin） ---------- */

// 全量分类树（含停用，带引用统计）
export const getAdminCategoryTreeApi = () => {
  return request({ url: '/admin/category/tree', method: 'GET' })
}

export const createCategoryApi = (data) => {
  return request({ url: '/admin/category', method: 'POST', data })
}

export const updateCategoryApi = (id, data) => {
  return request({ url: `/admin/category/${id}`, method: 'PUT', data })
}

export const deleteCategoryApi = (id) => {
  return request({ url: `/admin/category/${id}`, method: 'DELETE' })
}

// 批量调整排序 [{id, sortOrder}]
export const updateCategorySortApi = (orders) => {
  return request({ url: '/admin/category/sort', method: 'PUT', data: orders })
}

/* ---------- 地点管理（admin） ---------- */

export const getAdminLocationTreeApi = () => {
  return request({ url: '/admin/location/tree', method: 'GET' })
}

export const createLocationApi = (data) => {
  return request({ url: '/admin/location', method: 'POST', data })
}

export const updateLocationApi = (id, data) => {
  return request({ url: `/admin/location/${id}`, method: 'PUT', data })
}

export const deleteLocationApi = (id) => {
  return request({ url: `/admin/location/${id}`, method: 'DELETE' })
}

export const updateLocationSortApi = (orders) => {
  return request({ url: '/admin/location/sort', method: 'PUT', data: orders })
}

/* ---------- 平台参数（admin） ---------- */

export const getConfigListApi = () => {
  return request({ url: '/admin/config/list', method: 'GET' })
}

// 修改参数值，保存后即时生效
export const updateConfigApi = (key, configValue) => {
  return request({ url: `/admin/config/${key}`, method: 'PUT', data: { configValue } })
}

export const createConfigApi = (data) => {
  return request({ url: '/admin/config', method: 'POST', data })
}

export const deleteConfigApi = (key) => {
  return request({ url: `/admin/config/${key}`, method: 'DELETE' })
}
