<template>
  <div class="depot-page">
    <!-- 页头 -->
    <header class="dp-header">
      <div class="dp-header-main">
        <div class="dp-title-row">
          <el-icon class="dp-title-icon"><Collection /></el-icon>
          <h1 class="dp-title">物品台账</h1>
        </div>
        <p class="dp-subtitle text-muted">
          招领处代管实物台账：在库 · 已领出 · 逾期上交三态流转，保管期满未领出将自动转逾期
        </p>
      </div>
      <div class="dp-header-actions">
        <el-button :icon="Stamp" @click="exportClaims">导出认领记录</el-button>
        <el-button type="primary" :icon="Download" :loading="exporting" @click="exportLedger">导出台账</el-button>
      </div>
    </header>

    <!-- 指标行（次级文本，不占卡片空间） -->
    <div class="dp-metrics">
      <span class="dp-metric">在库 <b>{{ countOf(0) }}</b> 件</span>
      <span class="dp-metric-sep" />
      <span class="dp-metric">已领出 <b>{{ countOf(1) }}</b> 件</span>
      <span class="dp-metric-sep" />
      <span class="dp-metric">逾期上交 <b class="is-bad">{{ countOf(2) }}</b> 件</span>
      <span class="dp-metric-sep" />
      <span class="dp-metric" :class="{ 'is-warn': warnCount > 0 }">预警 <b>{{ warnCount }}</b> 件</span>
      <span class="dp-metric-sep" />
      <span class="dp-metric text-muted">保管期 {{ overdueDays }} 天 · 预警线剩余 ≤ {{ warnDays }} 天</span>
    </div>

    <!-- 逾期预警横幅 -->
    <div v-if="warnCount > 0" class="dp-banner">
      <el-icon class="dp-banner-icon"><WarningFilled /></el-icon>
      <span class="dp-banner-text">
        逾期预警：<b>{{ warnCount }}</b> 件在库物品剩余保管天数不足，到期后将转逾期上交并下架关联招领
      </span>
      <el-button size="small" :loading="scanning" class="dp-banner-action" @click="runOverdueScan">
        执行逾期扫描
      </el-button>
    </div>

    <!-- 工具行：三态 tab + 筛选 -->
    <div class="dp-toolbar">
      <div class="dp-tabs">
        <button
          v-for="tab in TABS"
          :key="tab.value"
          type="button"
          class="dp-tab"
          :class="{ 'is-active': status === tab.value }"
          @click="switchTab(tab.value)"
        >
          {{ tab.label }}
          <span class="dp-tab-count">{{ countOf(tab.value) }}</span>
        </button>
      </div>

      <div class="dp-filters">
        <el-cascader
          v-model="filterCategoryId"
          :options="categoryOptions"
          :props="categoryProps"
          placeholder="全部分类"
          clearable
          filterable
          class="dp-filter-category"
          @change="reload"
        />
        <el-date-picker
          v-model="filterRange"
          type="daterange"
          range-separator="至"
          start-placeholder="入库开始"
          end-placeholder="入库结束"
          value-format="YYYY-MM-DD"
          :clearable="true"
          class="dp-filter-range"
          @change="reload"
        />
        <el-input
          v-model="filterKeyword"
          placeholder="台账编号 / 物品 / 保管位置"
          clearable
          class="dp-filter-keyword"
          @keyup.enter="reload"
          @clear="reload"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button text :icon="Refresh" :loading="loading" @click="reload">刷新</el-button>
      </div>
    </div>

    <!-- 台账表格 -->
    <div class="dp-table">
      <el-table
        v-loading="loading"
        :data="rows"
        :key="'depot-' + status"
        :row-class-name="rowClassName"
      >
        <el-table-column label="台账编号" min-width="168">
          <template #default="{ row }">
            <div class="dp-no-cell">
              <span class="dp-no">{{ row.depotNo }}</span>
              <span class="dp-no-sub text-muted">{{ shortDate(row.inboundTime) }} 入库</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="物品" min-width="200">
          <template #default="{ row }">
            <div class="dp-item-cell">
              <el-image
                :src="formatImageUrl(row.coverImage)"
                fit="cover"
                class="dp-thumb"
                :preview-src-list="row.coverImage ? [formatImageUrl(row.coverImage)] : []"
                hide-on-click-modal
                preview-teleported
              >
                <template #error>
                  <div class="dp-thumb dp-thumb-fallback"><el-icon><Picture /></el-icon></div>
                </template>
              </el-image>
              <div class="dp-item-info">
                <span class="dp-item-name">{{ row.itemName }}</span>
                <span class="dp-item-sub text-muted">
                  {{ row.categoryName || '未分类' }}
                  <template v-if="row.imageCount"> · {{ row.imageCount }} 张</template>
                </span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="保管位置" min-width="120">
          <template #default="{ row }">
            <div class="dp-loc-cell">
              <span class="dp-loc">{{ row.storageLocation }}</span>
              <span v-if="row.remark" class="dp-loc-remark text-muted" :title="row.remark">{{ row.remark }}</span>
            </div>
          </template>
        </el-table-column>

        <!-- 第四列随 tab 语义切换：在库=保管进度 / 已领出=领出信息 / 逾期=超期情况 -->
        <el-table-column :label="progressLabel" min-width="168">
          <template #default="{ row }">
            <!-- 在库：剩余天数 + 进度 -->
            <template v-if="status === 0">
              <div class="dp-countdown" :class="countdownTone(row)">
                <div class="dp-countdown-head">
                  <span class="dp-countdown-days">{{ countdownText(row) }}</span>
                  <span v-if="row.overdueDeadline" class="dp-countdown-deadline text-muted">
                    保管至 {{ shortDate(row.overdueDeadline) }}
                  </span>
                </div>
                <div class="dp-progress-track">
                  <div class="dp-progress-bar" :class="countdownTone(row)" :style="{ width: progressPercent(row) + '%' }" />
                </div>
              </div>
            </template>
            <!-- 已领出：领出时间 + 认领单号 -->
            <template v-else-if="status === 1">
              <div class="dp-plain-cell">
                <span>{{ fullTime(row.outboundTime) || '—' }}</span>
                <span v-if="row.claimNo" class="dp-plain-sub text-muted">凭 {{ row.claimNo }} 领出</span>
              </div>
            </template>
            <!-- 逾期：超期天数 -->
            <template v-else>
              <div class="dp-plain-cell">
                <span class="dp-overdue-text">已超期 {{ row.overdueDays ?? '—' }} 天</span>
                <span class="dp-plain-sub text-muted">实物转线下处理</span>
              </div>
            </template>
          </template>
        </el-table-column>

        <el-table-column label="认领情况" min-width="150">
          <template #default="{ row }">
            <template v-if="status === 0">
              <div v-if="row.outboundable" class="dp-plain-cell">
                <span class="chip chip-primary">验证通过 · 可领出</span>
                <span v-if="row.claimNo" class="dp-plain-sub text-muted">
                  {{ row.claimNo }}{{ row.claimantName ? ' · ' + row.claimantName : '' }}
                </span>
              </div>
              <span v-else class="text-muted">暂无通过的认领</span>
            </template>
            <template v-else>
              <div class="dp-plain-cell">
                <span>{{ row.claimNo || '—' }}</span>
                <span v-if="row.claimantName" class="dp-plain-sub text-muted">申请人 {{ row.claimantName }}</span>
              </div>
            </template>
          </template>
        </el-table-column>

        <el-table-column label="关联招领" min-width="120">
          <template #default="{ row }">
            <div class="dp-plain-cell">
              <span class="lf-status" :class="foundTone(row)">{{ row.foundStatusLabel || '未关联' }}</span>
              <a
                v-if="row.foundItemId"
                class="dp-found-link"
                :href="`/found/${row.foundItemId}`"
                target="_blank"
              >
                查看<el-icon><TopRight /></el-icon>
              </a>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="104" fixed="right">
          <template #default="{ row }">
            <el-tooltip
              v-if="status === 0"
              :content="row.outboundable ? '登记实物已领出' : '暂无验证通过的认领申请，不可领出'"
              placement="top"
            >
              <span class="dp-action-wrap">
                <el-button
                  size="small"
                  type="primary"
                  text
                  :icon="Position"
                  :disabled="!row.outboundable"
                  @click="openOutbound(row)"
                >
                  领出登记
                </el-button>
              </span>
            </el-tooltip>
            <el-button v-else size="small" text :icon="View" @click="viewFound(row)">查看</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <EmptyState
            :icon="Collection"
            :title="emptyTitle"
            :description="status === 0 ? '在入库页登记拾获实物后，台账会出现在这里' : '当前状态下暂无台账记录'"
          />
        </template>
      </el-table>
    </div>

    <div v-if="total > pageSize" class="dp-pagination">
      <el-pagination
        v-model:current-page="pageNum"
        :page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next"
        background
        @current-change="load"
      />
    </div>

    <!-- 领出登记对话框 -->
    <el-dialog v-model="outboundVisible" title="领出登记" width="440px" append-to-body>
      <template v-if="outboundTarget">
        <div class="dp-outbound-summary">
          <el-image
            :src="formatImageUrl(outboundTarget.coverImage)"
            fit="cover"
            class="dp-outbound-thumb"
          >
            <template #error>
              <div class="dp-outbound-thumb dp-thumb-fallback"><el-icon><Picture /></el-icon></div>
            </template>
          </el-image>
          <div class="dp-outbound-main">
            <div class="dp-outbound-name">{{ outboundTarget.itemName }}</div>
            <div class="dp-outbound-no text-muted">{{ outboundTarget.depotNo }} · {{ outboundTarget.storageLocation }}</div>
          </div>
        </div>

        <dl class="dp-outbound-list">
          <div class="dp-outbound-row">
            <dt>验证通过的认领</dt>
            <dd>{{ outboundTarget.claimNo || '—' }}</dd>
          </div>
          <div class="dp-outbound-row">
            <dt>认领申请人</dt>
            <dd>{{ outboundTarget.claimantName || '—' }}</dd>
          </div>
          <div class="dp-outbound-row">
            <dt>入库时间</dt>
            <dd>{{ fullTime(outboundTarget.inboundTime) || '—' }}</dd>
          </div>
        </dl>

        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="请当场核验领用人身份与认领信息一致，完成实物交接后再确认登记"
        />
      </template>
      <template #footer>
        <el-button @click="outboundVisible = false">取消</el-button>
        <el-button type="primary" :loading="outbounding" @click="submitOutbound">
          确认领出并记录时间
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { nextTick, ref, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Collection, Download, Stamp, Refresh, Search, Picture, View, Position, WarningFilled, TopRight
} from '@element-plus/icons-vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { getCategoryTreeApi } from '@/api/dict'
import {
  getDepotPageApi,
  depotOutboundApi,
  depotOverdueScanApi,
  exportDepotLedgerApi,
  exportDepotClaimsApi
} from '@/api/depot'
import { formatImageUrl } from '@/utils/url'
import { FOUND_STATUS_META } from '@/utils/itemStatus'

const TABS = [
  { label: '在库', value: 0 },
  { label: '已领出', value: 1 },
  { label: '逾期上交', value: 2 }
]

const pageSize = 10

const status = ref(0)
const pageNum = ref(1)
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const statusCounts = ref({})
const warnCount = ref(0)
const warnDays = ref(7)
const overdueDays = ref(90)

const filterCategoryId = ref(null)
const filterRange = ref(null)
const filterKeyword = ref('')

const categoryOptions = ref([])
const categoryProps = { value: 'id', label: 'name', children: 'children', emitPath: false, checkStrictly: true }

const exporting = ref(false)
const scanning = ref(false)

const outboundVisible = ref(false)
const outboundTarget = ref(null)
const outbounding = ref(false)

/* ---------- 看板跳转定位：?status=&keyword=&highlight= ---------- */

const route = useRoute()
const highlightId = ref(null)

const applyRouteQuery = () => {
  const nextStatus = Number(route.query.status)
  if ([0, 1, 2].includes(nextStatus)) status.value = nextStatus
  if (route.query.keyword) filterKeyword.value = String(route.query.keyword)
  const nextHighlight = Number(route.query.highlight)
  highlightId.value = Number.isFinite(nextHighlight) && nextHighlight > 0 ? nextHighlight : null
}

const scrollToHighlight = async () => {
  if (!highlightId.value) return
  await nextTick()
  document
    .querySelector('.dp-row-highlight')
    ?.scrollIntoView({ block: 'center', behavior: 'smooth' })
}

const rowClassName = ({ row }) => (row.id === highlightId.value ? 'dp-row-highlight' : '')

watch(
  () => route.query,
  () => {
    if (route.path !== '/staff/depot') return
    applyRouteQuery()
    reload().then(scrollToHighlight)
  }
)

const countOf = (value) => Number(statusCounts.value?.[String(value)] || 0)

const progressLabel = computed(() => (status.value === 0 ? '保管进度' : status.value === 1 ? '领出信息' : '超期情况'))
const emptyTitle = computed(() => `暂无${TABS.find((tab) => tab.value === status.value)?.label || ''}台账`)

/* ---------- 时间展示 ---------- */

const fullTime = (value) => (value ? String(value).replace('T', ' ').slice(0, 19) : '')
const shortDate = (value) => (value ? String(value).replace('T', ' ').slice(5, 16) : '')

/* ---------- 保管进度（在库） ---------- */

const countdownTone = (row) => {
  if (status.value !== 0) return ''
  const days = Number(row.overdueDays ?? 0)
  if (days <= 0) return 'is-due'
  if (days <= warnDays.value) return 'is-warn'
  return ''
}

const countdownText = (row) => {
  const days = Number(row.overdueDays ?? 0)
  if (days <= 0) return '已到期，待扫描转逾期'
  return `剩余 ${days} 天`
}

const progressPercent = (row) => {
  const days = Number(row.overdueDays ?? 0)
  const total2 = Math.max(overdueDays.value, 1)
  return Math.max(0, Math.min(100, Math.round((days / total2) * 100)))
}

const foundTone = (row) => 'tone-' + (FOUND_STATUS_META[row.foundStatus]?.tone || 'closed')

/* ---------- 列表加载 ---------- */

const buildParams = () => ({
  pageNum: pageNum.value,
  pageSize,
  status: status.value,
  categoryId: filterCategoryId.value || undefined,
  keyword: filterKeyword.value.trim() || undefined,
  beginDate: filterRange.value?.[0] || undefined,
  endDate: filterRange.value?.[1] || undefined
})

const load = async () => {
  loading.value = true
  try {
    const res = await getDepotPageApi(buildParams())
    if (res.success && res.data) {
      rows.value = res.data.page?.records || []
      total.value = Number(res.data.page?.total || 0)
      statusCounts.value = res.data.statusCounts || {}
      warnCount.value = Number(res.data.warnCount || 0)
      warnDays.value = Number(res.data.warnDays || 7)
      overdueDays.value = Number(res.data.overdueDays || 90)
    }
  } finally {
    loading.value = false
  }
}

const reload = () => {
  pageNum.value = 1
  return load()
}

const switchTab = (value) => {
  if (status.value === value) return
  status.value = value
  reload()
}

/* ---------- 领出登记 ---------- */

const openOutbound = (row) => {
  if (!row.outboundable) {
    ElMessage.warning('该台账暂无验证通过的认领申请，不可办理领出')
    return
  }
  outboundTarget.value = row
  outboundVisible.value = true
}

const submitOutbound = async () => {
  if (!outboundTarget.value) return
  outbounding.value = true
  try {
    const res = await depotOutboundApi(outboundTarget.value.id)
    if (!res.success) {
      ElMessage.error(res.message || '领出登记失败，请稍后重试')
      return
    }
    outboundVisible.value = false
    ElMessage.success(`已登记领出（${fullTime(res.data?.outboundTime) || '刚刚'}），台账转为已领出`)
    load()
  } catch {
    /* 拦截器已提示 */
  } finally {
    outbounding.value = false
  }
}

const viewFound = (row) => {
  if (row.foundItemId) window.open(`/found/${row.foundItemId}`, '_blank')
}

/* ---------- 逾期扫描 / 导出 ---------- */

const runOverdueScan = async () => {
  try {
    await ElMessageBox.confirm(
      '将按平台保管天数配置扫描全部在库台账，超期记录会转逾期上交并关闭关联招领，是否执行？',
      '执行逾期扫描',
      { type: 'warning', confirmButtonText: '执行扫描', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  scanning.value = true
  try {
    const res = await depotOverdueScanApi()
    if (res.success) {
      ElMessage.success(res.message || '扫描完成')
      load()
    } else {
      ElMessage.error(res.message || '扫描失败')
    }
  } catch {
    /* 拦截器已提示 */
  } finally {
    scanning.value = false
  }
}

// HTTP 层错误已由拦截器统一提示，这里只透出业务 JSON 错误（非 axiosError）
const exportErrorMessage = (error, fallback) =>
  error?.isAxiosError ? null : error?.message || fallback

const exportLedger = async () => {
  exporting.value = true
  try {
    const name = await exportDepotLedgerApi(
      { ...buildParams(), pageNum: undefined, pageSize: undefined },
      `实物台账_${new Date().toISOString().slice(0, 10)}.xlsx`
    )
    ElMessage.success(`已导出：${name}`)
  } catch (error) {
    const message = exportErrorMessage(error, '台账导出失败，请稍后重试')
    if (message) ElMessage.error(message)
  } finally {
    exporting.value = false
  }
}

const exportClaims = async () => {
  try {
    const name = await exportDepotClaimsApi(null, `认领记录_${new Date().toISOString().slice(0, 10)}.xlsx`)
    ElMessage.success(`已导出：${name}`)
  } catch (error) {
    const message = exportErrorMessage(error, '认领记录导出失败，请稍后重试')
    if (message) ElMessage.error(message)
  }
}

/* ---------- 字典 ---------- */

const normalizeTree = (nodes) =>
  (nodes || []).map((node) => ({
    ...node,
    children: node.children?.length ? normalizeTree(node.children) : undefined
  }))

const loadCategories = async () => {
  const res = await getCategoryTreeApi()
  if (res.success) categoryOptions.value = normalizeTree(res.data || [])
}

onMounted(() => {
  applyRouteQuery()
  loadCategories()
  load().then(scrollToHighlight)
})
</script>

<style scoped>
.depot-page {
  display: flex;
  flex-direction: column;
}

/* ---------- 页头 ---------- */

.dp-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.dp-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.dp-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
}

.dp-title {
  font-size: 21px;
  font-weight: 600;
}

.dp-subtitle {
  font-size: 13px;
  margin-top: 5px;
}

.dp-header-actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

/* ---------- 指标行 ---------- */

.dp-metrics {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-top: 16px;
}

.dp-metric b {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 2px;
}

.dp-metric.is-warn b {
  color: #b45309;
}

.dp-metric b.is-bad {
  color: #c0402f;
}

.dp-metric-sep {
  width: 1px;
  height: 12px;
  background: var(--lf-border);
}

/* ---------- 预警横幅 ---------- */

.dp-banner {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 12.5px;
  color: #b45309;
  background: rgba(180, 83, 9, 0.05);
  border: 1px solid rgba(180, 83, 9, 0.18);
  border-radius: var(--lf-radius);
  padding: 8px 13px;
  margin-top: 12px;
}

.dp-banner-icon {
  font-size: 15px;
  flex-shrink: 0;
}

.dp-banner-text {
  flex: 1;
  min-width: 0;
}

.dp-banner-text b {
  margin: 0 2px;
}

.dp-banner-action {
  flex-shrink: 0;
}

/* ---------- 工具行 ---------- */

.dp-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  margin: 14px 0;
}

.dp-tabs {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.dp-tab {
  border: 1px solid transparent;
  background: transparent;
  border-radius: 999px;
  padding: 3px 13px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.dp-tab:hover {
  color: var(--lf-primary);
}

.dp-tab.is-active {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
}

.dp-tab-count {
  margin-left: 3px;
  font-size: 11.5px;
  opacity: 0.8;
}

.dp-filters {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.dp-filter-category {
  width: 168px;
}

.dp-filter-range {
  width: 248px;
}

.dp-filter-keyword {
  width: 218px;
}

/* ---------- 表格 ---------- */

.dp-table {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  overflow: hidden;
}

.dp-table :deep(.el-table) {
  --el-table-border-color: var(--lf-border-light);
  --el-table-header-bg-color: var(--lf-bg-soft);
}

.dp-table :deep(.el-table th.el-table__cell) {
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  font-weight: 600;
}

.dp-table :deep(.el-table .el-table__cell) {
  padding: 10px 0;
}

/* 看板跳转定位的行高亮：进入时闪现品牌蓝，随后保持极弱底色 */
.dp-table :deep(.el-table .dp-row-highlight .el-table__cell) {
  background: rgba(37, 99, 235, 0.05);
  animation: dp-row-flash 1.8s ease-out;
}

@keyframes dp-row-flash {
  from {
    background: rgba(37, 99, 235, 0.16);
  }
  to {
    background: rgba(37, 99, 235, 0.05);
  }
}

.dp-no-cell {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.dp-no {
  font-family: 'SF Mono', Consolas, monospace;
  font-size: 12px;
  letter-spacing: 0.3px;
}

.dp-no-sub {
  font-size: 11.5px;
}

.dp-item-cell {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.dp-thumb {
  width: 42px;
  height: 42px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
}

.dp-thumb-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
  font-size: 15px;
  background: var(--lf-bg-soft);
}

.dp-item-info {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.dp-item-name {
  font-size: 13px;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dp-item-sub {
  font-size: 11.5px;
}

.dp-loc-cell {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.dp-loc {
  font-family: 'SF Mono', Consolas, monospace;
  font-size: 12.5px;
}

.dp-loc-remark {
  font-size: 11.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 160px;
}

/* 保管进度 */
.dp-countdown {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 130px;
}

.dp-countdown-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.dp-countdown-days {
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  font-variant-numeric: tabular-nums;
}

.dp-countdown.is-warn .dp-countdown-days {
  color: #b45309;
}

.dp-countdown.is-due .dp-countdown-days {
  color: #c0402f;
}

.dp-countdown-deadline {
  font-size: 11.5px;
  white-space: nowrap;
}

.dp-progress-track {
  height: 4px;
  border-radius: 2px;
  background: var(--lf-border-light);
  overflow: hidden;
}

.dp-progress-bar {
  height: 100%;
  border-radius: 2px;
  background: rgba(37, 99, 235, 0.45);
  transition: width 200ms ease-out;
}

.dp-progress-bar.is-warn {
  background: rgba(180, 83, 9, 0.5);
}

.dp-progress-bar.is-due {
  background: rgba(192, 64, 47, 0.5);
}

.dp-plain-cell {
  display: flex;
  flex-direction: column;
  gap: 1px;
  font-size: 12.5px;
}

.dp-plain-sub {
  font-size: 11.5px;
}

.dp-overdue-text {
  color: #c0402f;
}

.dp-found-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 11.5px;
  color: var(--lf-primary);
  text-decoration: none;
  width: fit-content;
}

.dp-found-link:hover {
  text-decoration: underline;
}

.dp-found-link .el-icon {
  font-size: 11px;
}

.dp-action-wrap {
  display: inline-flex;
}

.dp-pagination {
  display: flex;
  justify-content: center;
  padding-top: 16px;
}

/* ---------- 领出对话框 ---------- */

.dp-outbound-summary {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.dp-outbound-thumb {
  width: 52px;
  height: 52px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
}

.dp-outbound-main {
  min-width: 0;
}

.dp-outbound-name {
  font-size: 14.5px;
  font-weight: 600;
}

.dp-outbound-no {
  font-size: 12px;
  margin-top: 3px;
}

.dp-outbound-list {
  margin: 0 0 14px;
}

.dp-outbound-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 0;
  border-bottom: 1px solid var(--lf-border-light);
  font-size: 13px;
}

.dp-outbound-row dt {
  color: var(--lf-text-muted);
}

.dp-outbound-row dd {
  margin: 0;
}

/* ---------- 响应式 ---------- */

@media (max-width: 768px) {
  .dp-header {
    flex-direction: column;
    align-items: stretch;
  }

  .dp-header-actions {
    justify-content: flex-end;
  }

  .dp-toolbar {
    align-items: stretch;
    flex-direction: column;
    gap: 10px;
  }

  .dp-tabs {
    overflow-x: auto;
    flex-wrap: nowrap;
    padding-bottom: 2px;
  }

  .dp-tab {
    white-space: nowrap;
    flex-shrink: 0;
  }

  .dp-filters {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }

  .dp-filter-category,
  .dp-filter-range,
  .dp-filter-keyword {
    width: 100%;
  }

  .dp-filter-range {
    grid-column: 1 / -1;
  }

  .dp-table {
    overflow-x: auto;
  }
}
</style>
