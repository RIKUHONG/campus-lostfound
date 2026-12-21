<template>
  <div class="ad-page">
    <header class="ad-header">
      <div class="ad-header-main">
        <div class="ad-title-row">
          <el-icon class="ad-title-icon"><DataAnalysis /></el-icon>
          <h1 class="ad-title">全局数据看板</h1>
        </div>
        <p class="ad-subtitle text-muted">
          全平台失物招领运行总览：发布趋势 · 转化漏斗 · 分类结构 · 高发地点 · 找回效率 · AI 调用
          <span class="ad-scope">口径：全平台</span>
        </p>
      </div>
    </header>

    <DashboardFilterBar
      v-model:range="range"
      v-model:category-id="categoryId"
      v-model:location-id="locationId"
      :loading="loading"
      :exporting="exporting"
      @change="load"
      @refresh="load"
      @export="onExport"
    />

    <OverviewStrip
      :overview="data?.overview"
      :range-label="data?.rangeLabel"
      :bucket-label="data?.bucketLabel"
      :window-text="windowText"
    />

    <div class="ad-grid">
      <!-- ① 拾获/寻物发布趋势（双折线） -->
      <section class="card ad-panel ad-trend">
        <header class="ad-panel-head">
          <h3 class="ad-panel-title">拾获 / 寻物发布趋势</h3>
          <span class="ad-panel-hint text-muted">{{ headHint('审核通过口径 · 双序列对比') }}</span>
        </header>
        <div class="ad-panel-body">
          <TrendLineChart
            :labels="data?.publishTrend?.labels || []"
            :series="trendSeries"
            :height="chartHeight(276)"
            :loading="loading"
            area
          />
        </div>
      </section>

      <!-- ② 认领转化漏斗 -->
      <section class="card ad-panel ad-funnel">
        <header class="ad-panel-head">
          <h3 class="ad-panel-title">认领转化漏斗</h3>
          <span class="ad-panel-hint text-muted is-drill" title="发布/匹配层进入信息总览，申请及之后进入认领列表">点击层查看对应记录</span>
        </header>
        <div class="ad-panel-body">
          <FunnelChart
            :stages="data?.funnel || []"
            :height="chartHeight(276)"
            :loading="loading"
            @select="onFunnelDrill"
          />
        </div>
      </section>

      <!-- ③ 物品分类分布（环形） -->
      <section class="card ad-panel ad-category">
        <header class="ad-panel-head">
          <h3 class="ad-panel-title">物品分类分布</h3>
          <span class="ad-panel-hint text-muted is-drill">招领 + 寻物 · 点击扇区下钻</span>
        </header>
        <div class="ad-panel-body ad-body-center">
          <RingChart
            :slices="categorySlices"
            :height="chartHeight(212)"
            :loading="loading"
            center-title="总发布"
            empty-title="当前范围暂无发布"
            empty-description="审核通过的信息将按大类汇入结构分布"
            @select="onCategoryDrill"
          />
        </div>
      </section>

      <!-- ④ 失物高发地点 TOP10 -->
      <section class="card ad-panel ad-location">
        <header class="ad-panel-head">
          <h3 class="ad-panel-title">失物高发地点 TOP10</h3>
          <span class="ad-panel-hint text-muted is-drill">按拾获地点 · 点击柱条进入大厅</span>
        </header>
        <div class="ad-panel-body">
          <RankBarChart
            :bars="locationBars"
            :height="chartHeight(252)"
            :loading="loading"
            unit="件拾获"
            empty-title="当前范围暂无拾获记录"
            empty-description="招领信息审核通过后，拾获地点将汇入排行"
            @select="onLocationDrill"
          />
        </div>
      </section>

      <!-- ⑤ 找回率 + 平均找回时长 -->
      <section class="card ad-panel ad-recovery">
        <header class="ad-panel-head">
          <h3 class="ad-panel-title">找回效率</h3>
          <span class="ad-panel-hint text-muted">{{ data?.rangeLabel || '近30天' }}窗口</span>
        </header>
        <div class="ad-panel-body">
          <RecoveryPanel :recovery="data?.recovery" :is-mobile="isMobile" />
        </div>
      </section>

      <!-- ⑥ 在库实物结构（堆叠） -->
      <section class="card ad-panel ad-depot">
        <header class="ad-panel-head">
          <h3 class="ad-panel-title">
            在库实物结构
            <span v-if="depotWarnCount > 0" class="ad-warn-count" title="剩余保管天数 ≤ 7 天的在库实物">{{ depotWarnCount }}</span>
          </h3>
          <span class="ad-panel-hint text-muted">{{ headHint('按大类 · 在库与逾期上交堆叠') }}</span>
        </header>
        <div class="ad-panel-body">
          <TrendBarChart
            :labels="depotLabels"
            :series="depotSeries"
            :height="chartHeight(186)"
            :loading="loading"
            stack
            empty-title="当前范围暂无入库实物"
            empty-description="招领处入库登记后，保管结构将在此呈现"
          />
        </div>
      </section>

      <!-- ⑦ 感谢墙热度 TOP -->
      <section class="card ad-panel ad-thanks">
        <header class="ad-panel-head">
          <h3 class="ad-panel-title">感谢墙热度 TOP</h3>
          <span class="ad-panel-hint text-muted">被感谢次数 · 悬停看评分</span>
        </header>
        <div class="ad-panel-body">
          <RankBarChart
            :bars="thanksBars"
            :height="chartHeight(186)"
            :loading="loading"
            unit="次感谢"
            empty-title="当前范围暂无感谢评价"
            empty-description="归还完成后的双向感谢将汇入热度排行"
          />
        </div>
      </section>

      <!-- ⑧ AI 识别调用统计 -->
      <section class="card ad-panel ad-ai">
        <header class="ad-panel-head">
          <h3 class="ad-panel-title">AI 识别调用</h3>
          <span class="ad-panel-hint text-muted">{{ headHint('调用 / 成功双柱') }}</span>
        </header>
        <div class="ad-panel-body">
          <AiStatsPanel :ai="data?.ai" :loading="loading" :is-mobile="isMobile" />
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { DataAnalysis } from '@element-plus/icons-vue'
import { exportMonthlyReportApi, getAdminDashboardApi } from '@/api/stats'
import { useIsMobile } from '@/composables/useResponsive'
import DashboardFilterBar from '@/components/admin/dashboard/DashboardFilterBar.vue'
import OverviewStrip from '@/components/admin/dashboard/OverviewStrip.vue'
import RecoveryPanel from '@/components/admin/dashboard/RecoveryPanel.vue'
import AiStatsPanel from '@/components/admin/dashboard/AiStatsPanel.vue'
import TrendLineChart from '@/components/charts/TrendLineChart.vue'
import TrendBarChart from '@/components/charts/TrendBarChart.vue'
import FunnelChart from '@/components/charts/FunnelChart.vue'
import RingChart from '@/components/charts/RingChart.vue'
import RankBarChart from '@/components/charts/RankBarChart.vue'
import { LINE_PRIMARY, LINE_SECONDARY, OVERDUE_COLOR, STOCK_COLOR } from '@/components/charts/chartTheme'

const router = useRouter()
const isMobile = useIsMobile()

const range = ref('30d')
const categoryId = ref(null)
const locationId = ref(null)
const data = ref(null)
const loading = ref(false)
const exporting = ref(false)

const shortDate = (value) => (value ? String(value).slice(5, 10) : '')

const windowText = computed(() => {
  if (!data.value?.beginDate) return ''
  return `${shortDate(data.value.beginDate)} ~ ${shortDate(data.value.endDate)}`
})

const headHint = (extra) => {
  const parts = []
  if (data.value?.rangeLabel) parts.push(data.value.rangeLabel)
  if (windowText.value) parts.push(windowText.value)
  if (extra) parts.push(extra)
  return parts.join(' · ')
}

const chartHeight = (desktop) => (isMobile.value ? Math.round(desktop * 0.8) : desktop)

/* ---------- 图表数据组装 ---------- */

const trendSeries = computed(() => [
  { name: '拾获招领', data: data.value?.publishTrend?.found || [], color: LINE_PRIMARY },
  { name: '寻物启事', data: data.value?.publishTrend?.lost || [], color: LINE_SECONDARY }
])

const categorySlices = computed(() =>
  (data.value?.categories || []).map((slice) => ({
    id: slice.categoryId ?? undefined,
    name: slice.name,
    value: slice.value
  }))
)

const locationBars = computed(() =>
  (data.value?.topLocations || []).map((bar) => ({
    id: bar.locationId,
    name: bar.name,
    value: bar.value
  }))
)

const depotWarnCount = computed(() => Number(data.value?.depot?.warnCount || 0))

const depotLabels = computed(() => (data.value?.depot?.byCategory || []).map((stack) => stack.name))

const depotSeries = computed(() => [
  { name: '在库', data: (data.value?.depot?.byCategory || []).map((stack) => stack.inStock), color: STOCK_COLOR },
  {
    name: '逾期上交',
    data: (data.value?.depot?.byCategory || []).map((stack) => stack.overdue),
    color: OVERDUE_COLOR
  }
])

const thanksBars = computed(() =>
  (data.value?.thanksRank || []).map((bar) => ({
    name: bar.name,
    value: bar.value,
    tips: [{ label: '平均评分', text: bar.rating != null ? `${bar.rating} 分` : '—' }]
  }))
)

/* ---------- 加载 ---------- */

const load = async () => {
  loading.value = true
  try {
    const res = await getAdminDashboardApi({
      range: range.value,
      categoryId: categoryId.value || undefined,
      locationId: locationId.value || undefined
    })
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

/* ---------- 月度报表导出（真实下载 xlsx） ---------- */

const onExport = async (months) => {
  exporting.value = true
  try {
    const fileName = await exportMonthlyReportApi(months)
    ElMessage.success(`月度报表已导出：${fileName}`)
  } catch (error) {
    ElMessage.error(error.message || '报表导出失败，请稍后重试')
  } finally {
    exporting.value = false
  }
}

/* ---------- 三处下钻 ---------- */

// 分类扇区 → 内容审核（全生命周期）带该分类筛选
const onCategoryDrill = (slice) => {
  router.push({ path: '/admin/audit', query: { tab: 'lifecycle', categoryId: String(slice.id) } })
}

// 地点柱条 → 招领大厅该地点在架列表
const onLocationDrill = (bar) => {
  router.push({ path: '/found', query: { locationId: String(bar.id) } })
}

// 漏斗层：信息层（发布/匹配）→ 审核总览；认领层（申请/验证/归还）→ 认领仲裁对应状态
const FUNNEL_DRILLS = {
  publish: () => router.push({ path: '/admin/audit', query: { tab: 'lifecycle', type: 'found' } }),
  match: () => router.push({ path: '/admin/audit', query: { tab: 'lifecycle', type: 'found' } }),
  apply: () => router.push({ path: '/admin/arbitration' }),
  verify: () => router.push({ path: '/admin/arbitration', query: { status: '1' } }),
  return: () => router.push({ path: '/admin/arbitration', query: { status: '3' } })
}

const onFunnelDrill = (stage) => FUNNEL_DRILLS[stage.key]?.()

onMounted(load)
</script>

<style scoped>
.ad-page {
  display: flex;
  flex-direction: column;
}

/* ---------- 页头 ---------- */

.ad-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.ad-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ad-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
}

.ad-title {
  font-size: 21px;
  font-weight: 600;
}

.ad-subtitle {
  font-size: 13px;
  margin-top: 5px;
}

.ad-scope {
  margin-left: 10px;
  padding: 1px 9px;
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  font-size: 11.5px;
  white-space: nowrap;
}

/* ---------- 图表网格：8-4 / 4-5-3 / 5-3-4 大小图错落 ---------- */

.ad-grid {
  display: grid;
  grid-template-columns: repeat(12, 1fr);
  gap: 14px;
  margin-top: 14px;
}

.ad-panel {
  display: flex;
  flex-direction: column;
}

.ad-trend {
  grid-column: span 8;
}

.ad-funnel {
  grid-column: span 4;
}

.ad-category {
  grid-column: span 4;
}

.ad-location {
  grid-column: span 5;
}

.ad-recovery {
  grid-column: span 3;
}

.ad-depot {
  grid-column: span 5;
}

.ad-thanks {
  grid-column: span 3;
}

.ad-ai {
  grid-column: span 4;
}

.ad-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-bottom: 12px;
}

.ad-panel-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 14px;
  font-weight: 600;
}

.ad-warn-count {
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

.ad-panel-hint {
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ad-panel-hint.is-drill {
  color: rgba(37, 99, 235, 0.66);
}

.ad-panel-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.ad-body-center > * {
  margin: auto 0;
}

/* ---------- 响应式 ---------- */

@media (max-width: 1200px) {
  .ad-trend,
  .ad-location,
  .ad-ai {
    grid-column: span 12;
  }

  .ad-funnel,
  .ad-category,
  .ad-recovery,
  .ad-depot,
  .ad-thanks {
    grid-column: span 6;
  }
}

@media (max-width: 768px) {
  .ad-header {
    flex-direction: column;
    align-items: stretch;
  }

  .ad-trend,
  .ad-funnel,
  .ad-category,
  .ad-location,
  .ad-recovery,
  .ad-depot,
  .ad-thanks,
  .ad-ai {
    grid-column: span 12;
  }

  .ad-grid {
    gap: 10px;
  }
}
</style>
