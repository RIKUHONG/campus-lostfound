<template>
  <div class="rec-page">
    <header class="page-head">
      <div>
        <h2 class="page-head__title">AI 识别统计</h2>
        <p class="page-head__sub">
          视觉识别服务的真实调用账目：统计口径恒为 ai_recognition 全量记录，
          支持按状态、业务类型与模型筛选明细，点任意记录查看原图与结构化识别结果
        </p>
      </div>
      <el-button :icon="RefreshIcon" @click="reload">刷新</el-button>
    </header>

    <!-- 顶部：近 7 日趋势 + 全量指标（文本行，非色块卡片） -->
    <div class="card rec-overview">
      <div class="rec-trend">
        <div class="rec-trend__head">
          <h4 class="rec-overview__title">近 7 日调用趋势</h4>
          <span class="text-muted">日均 {{ trendAvg }} 次 · 合计 {{ trendTotal }} 次</span>
        </div>
        <MiniLineChart
          :labels="trendLabels"
          :values="trendValues"
          :height="72"
          unit=" 次"
          :loading="loading"
        />
      </div>
      <div class="rec-metrics">
        <div class="rec-metric">
          <span class="text-muted">总调用</span>
          <em>{{ stats.totalCount ?? '—' }}</em>
        </div>
        <div class="rec-metric">
          <span class="text-muted">成功率</span>
          <em>{{ stats.successRate != null ? stats.successRate + '%' : '—' }}</em>
        </div>
        <div class="rec-metric">
          <span class="text-muted">平均耗时</span>
          <em>{{ stats.avgDurationMs != null ? stats.avgDurationMs + ' ms' : '—' }}</em>
        </div>
        <div class="rec-metric">
          <span class="text-muted">今日调用</span>
          <em>{{ stats.todayCount ?? '—' }}</em>
        </div>
        <div class="rec-metric">
          <span class="text-muted">成功 / 失败</span>
          <em>{{ stats.successCount ?? 0 }} / {{ stats.failedCount ?? 0 }}</em>
        </div>
      </div>
    </div>

    <!-- 筛选行 -->
    <div class="card rec-filters">
      <div class="rec-seg">
        <button
          v-for="option in STATUS_OPTIONS"
          :key="String(option.value)"
          type="button"
          class="rec-seg__btn"
          :class="{ 'is-active': status === option.value }"
          @click="switchFilter('status', option.value)"
        >
          {{ option.label }}
        </button>
      </div>
      <div class="rec-seg">
        <button
          v-for="option in BIZ_OPTIONS"
          :key="String(option.value)"
          type="button"
          class="rec-seg__btn"
          :class="{ 'is-active': bizType === option.value }"
          @click="switchFilter('bizType', option.value)"
        >
          {{ option.label }}
        </button>
      </div>
      <el-input
        v-model="model"
        placeholder="模型名关键词"
        :prefix-icon="SearchIcon"
        clearable
        class="rec-filters__model"
        @input="debouncedReload"
      />
    </div>

    <div class="card rec-table-card">
      <el-table
        v-loading="loading"
        :data="rows"
        class="rec-table"
        @row-click="openDetail"
      >
        <el-table-column label="原图" width="76">
          <template #default="{ row }">
            <el-image
              :src="formatImageUrl(row.imageUrl)"
              fit="cover"
              class="rec-shot"
              :preview-src-list="[formatImageUrl(row.imageUrl)]"
              preview-teleported
              @click.stop
            >
              <template #error>
                <div class="rec-shot rec-shot--fallback"><el-icon><Picture /></el-icon></div>
              </template>
            </el-image>
          </template>
        </el-table-column>

        <el-table-column label="发起人" width="140">
          <template #default="{ row }">
            <span class="rec-user">{{ row.nickname || '未知用户' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="业务类型" width="110">
          <template #default="{ row }">
            <span class="chip">{{ row.bizTypeLabel || row.bizType || '—' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="识别模型" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="rec-model">{{ row.model || '—' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="耗时" width="96" align="right">
          <template #default="{ row }">
            <span class="rec-duration">{{ row.durationMs != null ? row.durationMs + ' ms' : '—' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="88">
          <template #default="{ row }">
            <span class="lf-status" :class="row.status === 'success' ? 'tone-open' : 'tone-danger'">
              {{ row.status === 'success' ? '成功' : '失败' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="失败原因" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.errorMsg" class="rec-error">{{ row.errorMsg }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>

        <el-table-column label="时间" width="140">
          <template #default="{ row }">
            <span class="text-muted rec-time">{{ timeText(row.createTime) }}</span>
          </template>
        </el-table-column>

        <template #empty>
          <EmptyState
            icon="DataAnalysis"
            title="暂无识别记录"
            description="用户发布拾获/寻物或台账入库时触发视觉识别，记录将实时进入此处"
          />
        </template>
      </el-table>

      <div v-if="total > pageSize" class="rec-pagination">
        <el-pagination
          v-model:current-page="pageNum"
          :page-size="pageSize"
          :total="total"
          layout="prev, pager, next"
          background
          @current-change="load"
        />
      </div>
    </div>

    <!-- 识别详情抽屉：原图大图 + 结构化结果 chips 化 -->
    <el-drawer v-model="drawerVisible" size="440px" class="rec-drawer" :with-header="false" append-to-body>
      <div v-if="activeRow" class="rec-detail">
        <el-image
          :src="formatImageUrl(activeRow.imageUrl)"
          fit="cover"
          class="rec-detail__image"
          :preview-src-list="[formatImageUrl(activeRow.imageUrl)]"
          preview-teleported
        >
          <template #error>
            <div class="rec-detail__image rec-detail__image--fallback text-muted">原图加载失败</div>
          </template>
        </el-image>

        <div class="rec-detail__badges">
          <span class="lf-status" :class="activeRow.status === 'success' ? 'tone-open' : 'tone-danger'">
            {{ activeRow.status === 'success' ? '识别成功' : '识别失败' }}
          </span>
          <span class="chip">{{ activeRow.bizTypeLabel || activeRow.bizType }}</span>
          <span v-if="activeRow.durationMs != null" class="text-muted">{{ activeRow.durationMs }} ms</span>
        </div>

        <template v-if="activeRow.parsed">
          <h4 class="rec-detail__title">结构化识别结果</h4>
          <div class="rec-detail__chips">
            <span v-if="activeRow.parsed.categoryName" class="chip">{{ activeRow.parsed.categoryName }}</span>
            <span v-if="activeRow.parsed.color" class="chip">{{ activeRow.parsed.color }}</span>
            <span v-if="activeRow.parsed.brand" class="chip">{{ activeRow.parsed.brand }}</span>
            <span v-if="activeRow.parsed.model" class="chip">{{ activeRow.parsed.model }}</span>
            <span v-if="activeRow.parsed.valueRange" class="chip">{{ activeRow.parsed.valueRange }}</span>
            <span
              v-for="chip in detailFeatureChips"
              :key="chip"
              class="chip"
            >{{ chip }}</span>
          </div>
          <p v-if="activeRow.parsed.summary" class="rec-detail__summary">
            {{ activeRow.parsed.summary }}
          </p>
        </template>
        <p v-else-if="activeRow.errorMsg" class="rec-detail__failed">
          识别失败：{{ activeRow.errorMsg }}
        </p>

        <dl class="rec-detail__meta">
          <div class="rec-detail__row">
            <dt>发起人</dt>
            <dd>{{ activeRow.nickname || '未知用户' }}</dd>
          </div>
          <div class="rec-detail__row">
            <dt>识别模型</dt>
            <dd class="rec-model">{{ activeRow.model || '—' }}</dd>
          </div>
          <div class="rec-detail__row">
            <dt>调用时间</dt>
            <dd>{{ timeText(activeRow.createTime, true) }}</dd>
          </div>
        </dl>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { Picture, Refresh as RefreshIcon, Search as SearchIcon } from '@element-plus/icons-vue'
import { getAdminRecognitionApi } from '@/api/recognition'
import { formatImageUrl } from '@/utils/url'
import EmptyState from '@/components/common/EmptyState.vue'
import MiniLineChart from '@/components/charts/MiniLineChart.vue'

const STATUS_OPTIONS = [
  { value: null, label: '全部状态' },
  { value: 'success', label: '成功' },
  { value: 'failed', label: '失败' }
]

const BIZ_OPTIONS = [
  { value: null, label: '全部业务' },
  { value: 'found', label: '拾获招领' },
  { value: 'lost', label: '寻物启事' },
  { value: 'depot', label: '台账入库' }
]

const status = ref(null)
const bizType = ref(null)
const model = ref('')

const rows = ref([])
const stats = ref({})
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const loading = ref(false)

const drawerVisible = ref(false)
const activeRow = ref(null)

const trendLabels = computed(() => (stats.value.trend || []).map((point) => point.date))
const trendValues = computed(() => (stats.value.trend || []).map((point) => Number(point.total || 0)))
const trendTotal = computed(() => trendValues.value.reduce((sum, value) => sum + value, 0))
const trendAvg = computed(() =>
  trendValues.value.length ? Math.round(trendTotal.value / trendValues.value.length) : 0)

const detailFeatureChips = computed(() => {
  const parsed = activeRow.value?.parsed || {}
  return [...(parsed.styleFeatures || []), ...(parsed.distinctFeatures || [])].slice(0, 12)
})

const timeText = (value, full = false) => {
  if (!value) return '—'
  const text = String(value).replace('T', ' ')
  return full ? text.slice(0, 19) : text.slice(5, 16)
}

const load = async () => {
  loading.value = true
  try {
    const res = await getAdminRecognitionApi({
      pageNum: pageNum.value,
      pageSize,
      status: status.value || undefined,
      bizType: bizType.value || undefined,
      model: model.value.trim() || undefined
    })
    if (res.success) {
      rows.value = res.data?.page?.records || []
      total.value = Number(res.data?.page?.total || 0)
      stats.value = res.data?.stats || {}
    }
  } finally {
    loading.value = false
  }
}

const reload = () => {
  pageNum.value = 1
  load()
}

let debounceTimer = null
const debouncedReload = () => {
  clearTimeout(debounceTimer)
  debounceTimer = setTimeout(reload, 300)
}

const switchFilter = (key, value) => {
  if (key === 'status' && status.value !== value) {
    status.value = value
    reload()
  } else if (key === 'bizType' && bizType.value !== value) {
    bizType.value = value
    reload()
  }
}

const openDetail = (row) => {
  if (!row?.id) return
  activeRow.value = row
  drawerVisible.value = true
}

onMounted(load)
</script>

<style scoped>
.rec-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-head__title {
  font-size: 20px;
  font-weight: 600;
  color: var(--lf-text);
}

.page-head__sub {
  margin-top: 4px;
  font-size: 13px;
  color: var(--lf-text-muted);
  max-width: 640px;
  line-height: 1.7;
}

/* 趋势 + 指标横向带（左右错落，非等距指标卡） */
.rec-overview {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr);
  gap: 24px;
  padding: 14px 18px;
}

.rec-overview__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.rec-trend {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.rec-trend__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}

.rec-trend__head span {
  font-size: 12px;
}

.rec-metrics {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 2px;
  border-left: 1px solid var(--lf-border-light);
  padding-left: 24px;
}

.rec-metric {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 6px 0;
  font-size: 12.5px;
}

.rec-metric em {
  font-style: normal;
  font-size: 16px;
  font-weight: 600;
  color: var(--lf-text-secondary);
  font-variant-numeric: tabular-nums;
}

.rec-filters {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 14px;
}

.rec-seg {
  display: inline-flex;
  gap: 3px;
  padding: 3px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: var(--lf-bg-soft);
}

.rec-seg__btn {
  padding: 5px 12px;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  white-space: nowrap;
  transition: background-color var(--lf-transition), color var(--lf-transition);
}

.rec-seg__btn:hover {
  color: var(--lf-primary);
}

.rec-seg__btn.is-active {
  background: #fff;
  color: var(--lf-primary);
  font-weight: 500;
  box-shadow: 0 1px 2px rgba(31, 35, 41, 0.06);
}

.rec-filters__model {
  width: 190px;
}

.rec-table-card {
  padding: 6px 14px 14px;
}

.rec-table :deep(.el-table__row) {
  cursor: pointer;
}

.rec-shot {
  width: 42px;
  height: 42px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
  background: var(--lf-bg-soft);
}

.rec-shot--fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
}

.rec-user {
  font-size: 13px;
  color: var(--lf-text);
}

.rec-model {
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, monospace;
}

.rec-duration {
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  font-variant-numeric: tabular-nums;
}

.rec-error {
  font-size: 12.5px;
  color: var(--lf-text-muted);
}

.rec-time {
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.rec-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 12px;
}

/* 详情抽屉 */
.rec-detail {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 4px 2px;
}

.rec-detail__image {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--lf-radius-lg);
  border: 1px solid var(--lf-border-light);
  background: var(--lf-bg-soft);
}

.rec-detail__image--fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12.5px;
}

.rec-detail__badges {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.rec-detail__badges .text-muted {
  font-size: 12px;
}

.rec-detail__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.rec-detail__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.rec-detail__summary {
  font-size: 13px;
  line-height: 1.8;
  color: var(--lf-text-secondary);
  margin: 0;
}

.rec-detail__failed {
  font-size: 13px;
  line-height: 1.8;
  color: var(--lf-text-muted);
  margin: 0;
  padding: 10px 12px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  background: var(--lf-bg-soft);
}

.rec-detail__meta {
  margin: 0;
  border-top: 1px solid var(--lf-border-light);
  padding-top: 6px;
}

.rec-detail__row {
  display: flex;
  gap: 14px;
  padding: 8px 0;
  font-size: 12.5px;
}

.rec-detail__row dt {
  flex: 0 0 68px;
  color: var(--lf-text-muted);
}

.rec-detail__row dd {
  margin: 0;
  color: var(--lf-text-secondary);
  min-width: 0;
  word-break: break-all;
}

@media (max-width: 768px) {
  .page-head {
    flex-direction: column;
    align-items: stretch;
  }

  .rec-overview {
    grid-template-columns: 1fr;
    gap: 14px;
  }

  .rec-metrics {
    border-left: none;
    padding-left: 0;
    border-top: 1px solid var(--lf-border-light);
    padding-top: 8px;
  }

  .rec-filters__model {
    width: 100%;
  }

  .rec-table-card {
    padding: 0 4px 10px;
  }
}
</style>

<style>
.rec-drawer .el-drawer__body {
  padding: 20px 22px;
  overflow-y: auto;
}
</style>
