import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminNoticeApi, staffNoticeApi } from '@/api/notice'

/**
 * 公告/招领处通知管理列表共用逻辑（admin / staff 两端工作台复用）：
 * 分页与筛选加载、置顶、上下线（上线前确认全站推送）、删除
 */
export function useNoticeManage(scope = 'admin') {
  const api = scope === 'staff' ? staffNoticeApi : adminNoticeApi
  const noun = scope === 'staff' ? '通知' : '公告'

  const records = ref([])
  const loading = ref(false)
  const total = ref(0)
  const filters = reactive({ keyword: '', type: '', status: null })
  const pagination = reactive({ page: 1, size: 10 })
  const stats = ref({ total: 0, online: 0, offline: 0, top: 0, platform: 0, staff: 0 })

  const load = async () => {
    loading.value = true
    try {
      const res = await api.page({
        pageNum: pagination.page,
        pageSize: pagination.size,
        keyword: filters.keyword || undefined,
        type: scope === 'admin' ? filters.type || undefined : undefined,
        status: filters.status ?? undefined
      })
      if (res.success) {
        records.value = res.data?.records || []
        total.value = Number(res.data?.total || 0)
      } else {
        ElMessage.error(res.message || `${noun}列表加载失败`)
      }
    } catch {
      // 网络异常已由拦截器统一提示，列表保持空态即可
    } finally {
      loading.value = false
    }
  }

  const loadStats = async () => {
    try {
      const res = await api.stats()
      if (res.success && res.data) stats.value = res.data
    } catch {
      // 统计失败不影响列表展示
    }
  }

  const reload = () => {
    load()
    loadStats()
  }

  const search = () => {
    pagination.page = 1
    load()
  }

  const resetFilters = () => {
    filters.keyword = ''
    filters.type = ''
    filters.status = null
    pagination.page = 1
    load()
  }

  const toggleTop = async (row) => {
    const next = row.top ? 0 : 1
    const res = await api.setTop(row.id, next)
    if (res.success) {
      ElMessage.success(next === 1 ? '已置顶' : '已取消置顶')
      load()
      loadStats()
    } else {
      ElMessage.error(res.message || '操作失败')
    }
  }

  const toggleOnline = async (row) => {
    const goingOnline = row.status !== 1
    const tip = goingOnline
      ? `上线后将向全体启用账号推送${noun}站内信，在线用户实时收到，确定上线「${row.title}」吗？`
      : `下线后前台公告条、列表与详情页即刻不可见（已推送的站内信不撤回），确定下线「${row.title}」吗？`
    try {
      await ElMessageBox.confirm(tip, goingOnline ? `${noun}上线` : `${noun}下线`, {
        confirmButtonText: goingOnline ? '确认上线' : '确认下线',
        cancelButtonText: '取消',
        type: goingOnline ? 'warning' : 'info'
      })
    } catch {
      return
    }
    const res = goingOnline ? await api.online(row.id) : await api.offline(row.id)
    if (res.success) {
      ElMessage.success(res.message || (goingOnline ? '已上线' : '已下线'))
      load()
      loadStats()
    } else {
      ElMessage.error(res.message || '操作失败')
    }
  }

  const remove = async (row) => {
    try {
      await ElMessageBox.confirm(
        `删除后${noun}将从前台与工作台同时移除，此操作不可恢复，确定删除「${row.title}」吗？`,
        `删除${noun}`,
        { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' }
      )
    } catch {
      return
    }
    const res = await api.remove(row.id)
    if (res.success) {
      ElMessage.success('已删除')
      reload()
    } else {
      ElMessage.error(res.message || '删除失败')
    }
  }

  return {
    records,
    loading,
    total,
    filters,
    pagination,
    stats,
    load,
    loadStats,
    reload,
    search,
    resetFilters,
    toggleTop,
    toggleOnline,
    remove
  }
}
