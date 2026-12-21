<template>
  <div class="my-match">
    <!-- 页头 -->
    <header class="mm-header">
      <div class="mm-header-main">
        <div class="mm-title-row">
          <el-icon class="mm-title-icon"><Aim /></el-icon>
          <h1 class="mm-title">我的匹配</h1>
        </div>
        <p class="mm-subtitle text-muted">
          AI 对我发布的信息与对方发布的物品逐维比对，命中阈值后双方都会收到提醒
        </p>
      </div>
      <div class="mm-header-actions">
        <el-button :icon="Search" @click="goHall">去大厅看看</el-button>
        <el-button type="primary" :icon="EditPen" @click="goPublish">发布寻物</el-button>
      </div>
    </header>

    <!-- 概览指标：次级文本行，不占卡片空间 -->
    <div class="mm-metrics">
      <span class="mm-metric">
        <b class="mm-metric-num">{{ totalRecords }}</b>份匹配报告
      </span>
      <span class="mm-metric-sep" />
      <span class="mm-metric">
        <b class="mm-metric-num is-hit">{{ hitRecords }}</b>条命中阈值
      </span>
      <span class="mm-metric-sep" />
      <span class="mm-metric">
        最高匹配分 <b class="mm-metric-num">{{ topScoreOverall ?? '—' }}</b>
      </span>
      <span class="mm-metric-sep" />
      <span class="mm-metric text-muted">
        推送阈值 {{ data?.pushThreshold ?? 75 }} 分 · 达到后站内信提醒双方
      </span>
    </div>

    <div class="mm-grid">
      <!-- 主栏：tab + 分组列表 -->
      <main class="mm-main">
        <div class="mm-toolbar">
          <el-segmented v-model="tab" :options="TAB_OPTIONS" />
          <span class="mm-count text-muted">{{ groups.length }} 条信息有匹配记录</span>
        </div>

        <ListSkeleton v-if="loading" variant="row" :count="3" />

        <EmptyState
          v-else-if="!groups.length"
          :icon="Aim"
          title="还没有匹配记录"
          :description="tab === 'lost'
            ? '发布寻物启事并审核通过后，AI 会自动与在架招领逐对比对，结果将出现在这里'
            : '发布拾获招领并审核通过后，AI 会自动与寻找中的寻物启事逐对比对，结果将出现在这里'"
          action-text="去发布"
          :action-icon="EditPen"
          @action="goPublish"
        />

        <template v-else>
          <section v-for="group in groups" :key="groupKey(group.anchor)" class="mm-group">
            <!-- 锚点行（可折叠） -->
            <button type="button" class="mm-anchor" @click="toggleGroup(group.anchor.id)">
              <el-image
                :src="anchorCover(group.anchor)"
                fit="cover"
                class="mm-anchor-cover"
              >
                <template #error>
                  <div class="mm-anchor-cover mm-anchor-fallback"><el-icon><Picture /></el-icon></div>
                </template>
              </el-image>

              <div class="mm-anchor-main">
                <div class="mm-anchor-title-line">
                  <span class="mm-anchor-title">{{ group.anchor.title }}</span>
                  <span class="lf-status" :class="'tone-' + anchorStatusMeta(group.anchor).tone">
                    <span class="dot" />{{ group.anchor.statusLabel }}
                  </span>
                </div>
                <div class="mm-anchor-meta text-muted">
                  <span class="chip mm-chip">{{ group.anchor.categoryName || '未分类' }}</span>
                  <span class="mm-anchor-fact">
                    <el-icon><Clock /></el-icon>{{ group.anchor.timeLabel }} {{ shortTime(group.anchor.itemTime) }}
                  </span>
                  <span class="mm-anchor-fact is-ellipsis">
                    <el-icon><Location /></el-icon>{{ group.anchor.locationName || '地点未填写' }}
                  </span>
                </div>
              </div>

              <div class="mm-anchor-side">
                <template v-if="group.topScore != null">
                  <span class="mm-anchor-score" :class="{ 'is-hit': group.topScore >= threshold }">
                    {{ group.topScore }}
                  </span>
                  <span class="mm-anchor-score-label">最高匹配分</span>
                </template>
                <span v-else class="mm-anchor-score-label">待重新分析</span>
                <span class="mm-anchor-count text-muted">
                  {{ group.recordCount }} 份报告
                  <el-icon class="mm-fold" :class="{ 'is-open': collapsed[group.anchor.id] }">
                    <ArrowDown />
                  </el-icon>
                </span>
              </div>
            </button>

            <!-- 该锚点下的匹配结果卡 -->
            <div v-show="!collapsed[collapseKey(group.anchor)]" class="mm-records">
              <MatchResultCard
                v-for="record in group.records"
                :key="record.id"
                :record="record"
                :anchor-type="tab"
                :threshold="threshold"
              />
            </div>
          </section>
        </template>
      </main>

      <!-- 侧栏：匹配机制说明（反卡片，留白 + 分隔线） -->
      <aside class="mm-aside">
        <section class="mm-aside-section">
          <h3 class="mm-aside-title">
            <el-icon><Operation /></el-icon>匹配如何生成
          </h3>
          <ol class="mm-aside-list">
            <li>信息审核通过后，AI 自动与对方在架信息逐对比对，无需手动刷新</li>
            <li>初筛锁定同分类、时间窗口吻合、同校区范围的候选，并排除本人发布</li>
            <li>进入 AI 比对后按类别、时间、地点、特征四个维度打分并给出依据与疑点</li>
          </ol>
        </section>

        <section class="mm-aside-section">
          <h3 class="mm-aside-title">
            <el-icon><Bell /></el-icon>推送阈值
          </h3>
          <p class="mm-aside-text">
            总分达到 <b>{{ threshold }}</b> 分视为高可能命中，平台会同时向失主与拾获方发送站内信提醒；
            分数与依据均可在各条报告中回看。
          </p>
        </section>

        <section class="mm-aside-section">
          <h3 class="mm-aside-title">
            <el-icon><TrendCharts /></el-icon>提高命中率
          </h3>
          <ul class="mm-aside-list">
            <li>上传清晰的物品照片，AI 识别的颜色、品牌与特征将参与比对</li>
            <li>描述中写明独有辨识特征，如挂饰、磨损位置、贴纸等</li>
            <li>时间与地点尽量准确，两维得分与窗口判定直接相关</li>
          </ul>
          <p class="mm-aside-tip text-muted">信息有更新时可编辑后重新提交，审核通过会再次自动匹配</p>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Aim, ArrowDown, Bell, Clock, EditPen, Location, Operation, Picture, Search, TrendCharts
} from '@element-plus/icons-vue'
import MatchResultCard from '@/components/match/MatchResultCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import { getMatchRecordsApi } from '@/api/match'
import { formatImageUrl } from '@/utils/url'
import { getCategoryFallbackImage } from '@/utils/categoryImages'
import { foundStatusMeta, lostStatusMeta } from '@/utils/itemStatus'

/**
 * 我的匹配页：纯读库（/match/records），不触发任何 analyze 请求；
 * 分数、依据与详情页分析结果共用同一 MatchResultCard 渲染口径
 */
const TAB_OPTIONS = [
  { label: '我发布的寻物', value: 'lost' },
  { label: '我发布的招领', value: 'found' }
]

const router = useRouter()

const tab = ref('lost')
const loading = ref(false)
const data = ref(null)
const collapsed = ref({})

const threshold = computed(() => Number(data.value?.pushThreshold) || 75)

// 命中组（有达到阈值的记录）优先展示，其余按锚点发布顺序
const groups = computed(() => {
  const list = tab.value === 'lost' ? data.value?.lostGroups : data.value?.foundGroups
  return [...(list || [])].sort((a, b) => (b.topScore ?? -1) - (a.topScore ?? -1))
})

const allRecords = computed(() => [
  ...(data.value?.lostGroups || []),
  ...(data.value?.foundGroups || [])
].flatMap((group) => group.records || []))

const totalRecords = computed(() => allRecords.value.length)
const hitRecords = computed(() =>
  allRecords.value.filter((r) => r.totalScore != null && r.totalScore >= threshold.value).length
)
const topScoreOverall = computed(() => {
  const scores = allRecords.value.map((r) => r.totalScore).filter((v) => v != null)
  return scores.length ? Math.max(...scores) : null
})

const anchorStatusMeta = (anchor) =>
  anchor.itemType === 'found' ? foundStatusMeta(anchor.status) : lostStatusMeta(anchor.status)

const anchorCover = (anchor) =>
  anchor.coverImage ? formatImageUrl(anchor.coverImage) : getCategoryFallbackImage(anchor.categoryName)

const shortTime = (value) => (value ? String(value).slice(5, 16) : '—')

// 折叠键带 tab 前缀，避免寻物/招领同 id 时折叠状态串扰
const collapseKey = (anchor) => `${tab.value}-${anchor.id}`
const groupKey = (anchor) => collapseKey(anchor)

const toggleGroup = (id) => {
  const key = `${tab.value}-${id}`
  collapsed.value[key] = !collapsed.value[key]
}

const goHall = () => router.push(tab.value === 'lost' ? '/found' : '/lost')
const goPublish = () => router.push(tab.value === 'lost' ? '/publish/lost' : '/publish/found')

const load = async () => {
  loading.value = true
  try {
    const res = await getMatchRecordsApi()
    if (res.success) {
      data.value = res.data || {}
      collapsed.value = {}
    }
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.my-match {
  max-width: 1160px;
  margin: 0 auto;
  padding: 6px 2px 34px;
}

/* ---------- 页头 ---------- */

.mm-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.mm-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.mm-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
}

.mm-title {
  font-size: 21px;
  font-weight: 600;
}

.mm-subtitle {
  font-size: 13px;
  margin-top: 5px;
}

.mm-header-actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

/* ---------- 概览指标行（次级文本呈现） ---------- */

.mm-metrics {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  padding: 12px 2px;
  border-bottom: 1px solid var(--lf-border-light);
  font-size: 12.5px;
  color: var(--lf-text-secondary);
}

.mm-metric {
  display: inline-flex;
  align-items: baseline;
  gap: 5px;
  white-space: nowrap;
}

.mm-metric-num {
  font-size: 17px;
  font-weight: 700;
  color: var(--lf-text);
  font-variant-numeric: tabular-nums;
}

.mm-metric-num.is-hit {
  color: var(--lf-primary);
}

.mm-metric-sep {
  width: 1px;
  height: 12px;
  background: var(--lf-border-light);
}

/* ---------- 主体双栏 ---------- */

.mm-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 280px;
  gap: 26px;
  align-items: start;
  padding-top: 16px;
}

.mm-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.mm-count {
  font-size: 12.5px;
}

/* ---------- 分组 ---------- */

.mm-group {
  margin-bottom: 18px;
}

.mm-anchor {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  text-align: left;
  border: none;
  border-bottom: 1px solid var(--lf-border-light);
  background: transparent;
  padding: 12px 2px;
  cursor: pointer;
  transition: background-color var(--lf-transition);
}

.mm-anchor:hover {
  background: var(--lf-bg-soft);
}

.mm-anchor-cover {
  width: 52px;
  height: 52px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
  background: var(--lf-bg-soft);
}

.mm-anchor-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: rgba(31, 35, 41, 0.28);
  font-size: 18px;
}

.mm-anchor-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.mm-anchor-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.mm-anchor-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mm-anchor .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.85;
}

.mm-anchor-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12px;
}

.mm-chip {
  font-size: 11.5px;
  padding: 1px 8px;
}

.mm-anchor-fact {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.mm-anchor-fact.is-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mm-anchor-fact .el-icon {
  font-size: 12.5px;
  opacity: 0.65;
  flex-shrink: 0;
}

.mm-anchor-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
  flex-shrink: 0;
}

.mm-anchor-score {
  font-size: 20px;
  font-weight: 700;
  line-height: 1.1;
  color: var(--lf-text-secondary);
  font-variant-numeric: tabular-nums;
}

.mm-anchor-score.is-hit {
  color: var(--lf-primary);
}

.mm-anchor-score-label {
  font-size: 11px;
  color: var(--lf-text-muted);
}

.mm-anchor-count {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
}

.mm-fold {
  font-size: 12px;
  transition: transform var(--lf-transition);
}

.mm-fold.is-open {
  transform: rotate(180deg);
}

.mm-records {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 12px 0 4px;
}

/* ---------- 侧栏 ---------- */

.mm-aside {
  position: sticky;
  top: 12px;
  display: flex;
  flex-direction: column;
}

.mm-aside-section {
  padding: 2px 2px 16px;
}

.mm-aside-section + .mm-aside-section {
  border-top: 1px solid var(--lf-border-light);
  padding-top: 16px;
}

.mm-aside-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  font-weight: 600;
  margin: 0 0 10px;
}

.mm-aside-title .el-icon {
  font-size: 15px;
  color: var(--lf-primary);
  opacity: 0.85;
}

.mm-aside-list {
  margin: 0;
  padding-left: 17px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.mm-aside-list li {
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--lf-text-muted);
}

.mm-aside-text {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-muted);
  margin: 0;
}

.mm-aside-text b {
  color: var(--lf-primary);
  font-size: 13.5px;
}

.mm-aside-tip {
  font-size: 11.5px;
  margin: 10px 0 0;
  line-height: 1.6;
}

/* ---------- 响应式 ---------- */

@media (max-width: 1024px) {
  .mm-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .mm-aside {
    position: static;
  }
}

@media (max-width: 768px) {
  .mm-header {
    flex-direction: column;
    align-items: stretch;
  }

  .mm-header-actions {
    justify-content: flex-end;
  }

  .mm-metrics {
    gap: 10px;
  }

  .mm-anchor-side {
    align-items: flex-end;
  }
}
</style>
