<template>
  <div class="sd-page">
    <!-- 页头 + 时间范围筛选 -->
    <header class="sd-header">
      <div class="sd-header-main">
        <div class="sd-title-row">
          <el-icon class="sd-title-icon"><Odometer /></el-icon>
          <h1 class="sd-title">招领处看板</h1>
        </div>
        <p class="sd-subtitle text-muted">
          招领处代管实物运行总览：在库规模 · 出入库 · 类别结构 · 逾期预警
          <span class="sd-scope">口径：招领处代管数据</span>
        </p>
      </div>
      <div class="sd-header-actions">
        <div class="sd-range">
          <button
            v-for="item in RANGES"
            :key="item.value"
            type="button"
            class="sd-range-btn"
            :class="{ 'is-active': range === item.value }"
            @click="switchRange(item.value)"
          >
            {{ item.label }}
          </button>
        </div>
        <el-button text :icon="RefreshIcon" :loading="loading" @click="load">刷新</el-button>
      </div>
    </header>

    <!-- 指标行（次级文本呈现） -->
    <DashboardMetrics :metrics="data?.metrics" :range-label="data?.rangeLabel || '本月'" />

    <!-- 图表网格：7+5 与 5+7 交错 -->
    <div class="sd-grid">
      <section class="card sd-panel sd-panel-flow">
        <header class="sd-panel-head">
          <h3 class="sd-panel-title">出入库对比</h3>
          <span class="sd-panel-hint text-muted">
            {{ data?.rangeLabel || '本月' }} · {{ data?.bucketLabel || '按日' }} · {{ windowText }}
          </span>
        </header>
        <div class="sd-panel-body">
          <FlowBarChart :series="data?.flow" :height="chartHeight(268)" :loading="loading" />
        </div>
      </section>

      <section class="card sd-panel sd-panel-category">
        <header class="sd-panel-head">
          <h3 class="sd-panel-title">入库类别分布</h3>
          <span class="sd-panel-hint text-muted">大类归并 · {{ data?.rangeLabel || '本月' }}</span>
        </header>
        <div class="sd-panel-body">
          <CategoryDonut :slices="data?.categories || []" :height="chartHeight(212)" :loading="loading" />
        </div>
      </section>

      <section class="card sd-panel sd-panel-trend">
        <header class="sd-panel-head">
          <h3 class="sd-panel-title">近 6 个月趋势</h3>
          <span class="sd-panel-hint text-muted">入库 / 领出 · 按月</span>
        </header>
        <div class="sd-panel-body">
          <TrendLine :series="data?.trend" :height="chartHeight(228)" :loading="loading" />
        </div>
      </section>

      <section class="card sd-panel sd-panel-warn">
        <header class="sd-panel-head">
          <h3 class="sd-panel-title">
            逾期预警
            <span v-if="warnCount > 0" class="sd-warn-count">{{ warnCount }}</span>
          </h3>
          <a class="sd-panel-link" @click.prevent="goDepotList">
            全部台账<el-icon><TopRight /></el-icon>
          </a>
        </header>
        <div class="sd-panel-body">
          <OverdueWarnTable :rows="data?.overdueWarn || []" :loading="loading" @goto="goWarnRow" />
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Odometer, Refresh as RefreshIcon, TopRight } from '@element-plus/icons-vue'
import { getStaffDashboardApi } from '@/api/stats'
import { useIsMobile } from '@/composables/useResponsive'
import DashboardMetrics from '@/components/staff/dashboard/DashboardMetrics.vue'
import FlowBarChart from '@/components/staff/dashboard/FlowBarChart.vue'
import CategoryDonut from '@/components/staff/dashboard/CategoryDonut.vue'
import TrendLine from '@/components/staff/dashboard/TrendLine.vue'
import OverdueWarnTable from '@/components/staff/dashboard/OverdueWarnTable.vue'

const RANGES = [
  { label: '本月', value: 'month' },
  { label: '近3月', value: 'quarter' },
  { label: '近半年', value: 'half' }
]

const router = useRouter()
const isMobile = useIsMobile()

const range = ref('month')
const data = ref(null)
const loading = ref(false)

const warnCount = computed(() => Number(data.value?.metrics?.warnCount || 0))

const shortDate = (value) => (value ? String(value).slice(5, 10) : '')

const windowText = computed(() => {
  if (!data.value?.beginDate) return ''
  return `${shortDate(data.value.beginDate)} ~ ${shortDate(data.value.endDate)}`
})

const chartHeight = (desktop) => (isMobile.value ? Math.round(desktop * 0.78) : desktop)

const load = async () => {
  loading.value = true
  try {
    const res = await getStaffDashboardApi(range.value)
    if (res.success) {
      data.value = res.data
    } else {
      ElMessage.error(res.message || '看板数据加载失败')
    }
  } catch {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}

const switchRange = (value) => {
  if (range.value === value) return
  range.value = value
  load()
}

// 预警行点击 → 台账页在库 tab，按台账编号过滤并高亮定位该行
const goWarnRow = (row) => {
  router.push({ path: '/staff/depot', query: { status: 0, keyword: row.depotNo, highlight: row.id } })
}

const goDepotList = () => {
  router.push({ path: '/staff/depot', query: { status: 0 } })
}

onMounted(load)
</script>

<style scoped>
.sd-page {
  display: flex;
  flex-direction: column;
}

/* ---------- 页头 ---------- */

.sd-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.sd-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.sd-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
}

.sd-title {
  font-size: 21px;
  font-weight: 600;
}

.sd-subtitle {
  font-size: 13px;
  margin-top: 5px;
}

.sd-scope {
  margin-left: 10px;
  padding: 1px 9px;
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  font-size: 11.5px;
  white-space: nowrap;
}

.sd-header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.sd-range {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 3px;
  border: 1px solid var(--lf-border);
  border-radius: 999px;
}

.sd-range-btn {
  border: none;
  background: transparent;
  border-radius: 999px;
  padding: 3px 13px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.sd-range-btn:hover {
  color: var(--lf-primary);
}

.sd-range-btn.is-active {
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
}

/* ---------- 图表网格（交错双栏） ---------- */

.sd-grid {
  display: grid;
  grid-template-columns: repeat(12, 1fr);
  gap: 14px;
  margin-top: 14px;
}

.sd-panel {
  display: flex;
  flex-direction: column;
}

.sd-panel-flow,
.sd-panel-warn {
  grid-column: span 7;
}

.sd-panel-category,
.sd-panel-trend {
  grid-column: span 5;
}

.sd-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-bottom: 12px;
}

.sd-panel-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 14px;
  font-weight: 600;
}

.sd-warn-count {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  border: 1px solid rgba(180, 83, 9, 0.3);
  color: #b45309;
  font-size: 11.5px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-variant-numeric: tabular-nums;
}

.sd-panel-hint {
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sd-panel-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  color: var(--lf-primary);
  cursor: pointer;
  white-space: nowrap;
}

.sd-panel-link:hover {
  text-decoration: underline;
}

.sd-panel-link .el-icon {
  font-size: 11px;
}

.sd-panel-body {
  flex: 1;
  min-width: 0;
}

/* 环形/趋势面板固定高度，较矮时在行内垂直居中，与相邻面板底边对齐 */
.sd-panel-category .sd-panel-body,
.sd-panel-trend .sd-panel-body {
  display: flex;
  align-items: center;
}

/* 预警表格稍高，与趋势图底边对齐错落 */
.sd-panel-warn .sd-panel-body {
  display: flex;
  flex-direction: column;
}

/* ---------- 响应式 ---------- */

@media (max-width: 1100px) {
  .sd-panel-flow,
  .sd-panel-category,
  .sd-panel-trend,
  .sd-panel-warn {
    grid-column: span 6;
  }
}

@media (max-width: 768px) {
  .sd-header {
    flex-direction: column;
    align-items: stretch;
  }

  .sd-header-actions {
    justify-content: space-between;
  }

  .sd-range {
    flex: 1;
    justify-content: space-between;
  }

  .sd-panel-flow,
  .sd-panel-category,
  .sd-panel-trend,
  .sd-panel-warn {
    grid-column: span 12;
  }

  .sd-grid {
    gap: 10px;
  }
}
</style>
