<template>
  <div class="claim-center">
    <!-- 页头 -->
    <header class="cc-header">
      <div class="cc-header-main">
        <div class="cc-title-row">
          <el-icon class="cc-title-icon"><Stamp /></el-icon>
          <h1 class="cc-title">认领中心</h1>
        </div>
        <p class="cc-subtitle text-muted">
          一处查看我发起的认领进度与我收到的审核任务，独有特征核验 + 证件留痕双重防冒领
        </p>
      </div>
      <div class="cc-header-actions">
        <el-button :icon="Search" @click="router.push('/found')">去招领大厅</el-button>
      </div>
    </header>

    <!-- 次级指标行（不占卡片空间） -->
    <div class="cc-metrics">
      <span class="cc-metric">
        待我核验 <b class="is-claiming">{{ pendingOf('received') }}</b> 条
      </span>
      <span class="cc-metric-sep" />
      <span class="cc-metric">
        我发起的 <b>{{ totalOf('mine') }}</b> 条
      </span>
      <span class="cc-metric-sep" />
      <span class="cc-metric">
        已归还 <b class="is-ok">{{ countOf('mine', 3) }}</b> 条
      </span>
      <span class="cc-metric-sep" />
      <span class="cc-metric text-muted">通过验证后需双方确认归还，流程才完整结束</span>
    </div>

    <!-- 视角切换 + 状态筛选 -->
    <div class="cc-toolbar">
      <el-segmented v-model="view" :options="VIEW_OPTIONS" />
      <div class="cc-tabs">
        <button
          v-for="tab in CLAIM_STATUS_TABS"
          :key="String(tab.value)"
          type="button"
          class="cc-tab"
          :class="{ 'is-active': statusOf(view) === tab.value }"
          @click="setStatus(tab.value)"
        >
          {{ tab.label }}<span v-if="tabCount(tab.value)" class="cc-tab-count">{{ tabCount(tab.value) }}</span>
        </button>
      </div>
    </div>

    <!-- 视角一：我发起的（列表 + 说明侧栏） -->
    <div v-if="view === 'mine'" class="cc-grid">
      <main class="cc-list">
        <ListSkeleton v-if="state.mine.loading" variant="row" :count="3" />
        <EmptyState
          v-else-if="!state.mine.rows.length"
          :icon="Stamp"
          title="还没有发起过认领申请"
          description="在招领大厅找到你丢失的物品，提交独有特征描述即可发起认领"
          action-text="去招领大厅"
          :action-icon="Search"
          @action="router.push('/found')"
        />
        <template v-else>
          <ClaimMineCard
            v-for="claim in state.mine.rows"
            :key="claim.id"
            :claim="claim"
            @changed="reload('mine')"
          />
          <div v-if="state.mine.rows.length < totalOf('mine')" class="cc-more">
            <el-button text :loading="state.mine.loading" @click="load('mine', true)">
              加载更多（{{ state.mine.rows.length }}/{{ totalOf('mine') }}）
            </el-button>
          </div>
        </template>
      </main>

      <aside class="cc-aside">
        <section class="cc-aside-section">
          <h3 class="cc-aside-title"><el-icon><Guide /></el-icon>认领流程</h3>
          <ol class="cc-aside-list">
            <li>在物品详情页提交<b>独有特征描述</b>，仅失主知晓的细节才能通过核验</li>
            <li>拾获方三栏对照审核：你的描述 / 物品登记 / AI 识别特征</li>
            <li>证件卡类由失物招领处现场核验，留痕可查</li>
            <li>通过后双方约定归还并<b>双确认</b>，流程结束</li>
          </ol>
        </section>
        <section class="cc-aside-section">
          <h3 class="cc-aside-title"><el-icon><Lock /></el-icon>防冒领三件套</h3>
          <ul class="cc-aside-list">
            <li>独有特征描述必填，泛泛描述难以通过</li>
            <li>AI 比对仅作参考，最终由人工判断</li>
            <li>证件类核验全程留痕，杜绝冒领</li>
          </ul>
        </section>
        <section class="cc-aside-section">
          <h3 class="cc-aside-title"><el-icon><ChatLineSquare /></el-icon>对结果有异议？</h3>
          <p class="cc-aside-text">
            被拒绝的申请可在时间线中<b>发起争议</b>，平台仲裁会调取双方描述、AI 比对与审核记录复核。
          </p>
        </section>
        <section class="cc-aside-section">
          <h3 class="cc-aside-title"><el-icon><Present /></el-icon>归还之后</h3>
          <p class="cc-aside-text">
            双确认完成后别忘了送出感谢评价，双方互评、每单一次，
            真挚的感谢会登上<b>感谢墙</b>被更多人看到。
          </p>
          <el-button text type="primary" size="small" :icon="Present" @click="router.push('/thanks-wall')">
            去感谢墙看看
          </el-button>
        </section>
      </aside>
    </div>

    <!-- 视角二：我收到的（队列 + 三栏对照审核面板） -->
    <div v-else class="cc-review-grid">
      <aside class="cc-queue">
        <div class="cc-queue-head">
          <span class="cc-queue-title">审核队列</span>
          <span class="text-muted">{{ totalOf('received') }} 条申请</span>
        </div>
        <div class="cc-queue-body">
          <ListSkeleton v-if="state.received.loading" variant="row" :count="3" />
          <EmptyState
            v-else-if="!state.received.rows.length"
            :icon="Bell"
            title="还没有收到认领申请"
            description="你发布的招领信息被失主看到后，申请会出现在这里"
          />
          <template v-else>
            <ClaimQueueItem
              v-for="claim in state.received.rows"
              :key="claim.id"
              :claim="claim"
              :active="claim.id === state.received.selectedId"
              @select="selectClaim"
            />
            <div v-if="state.received.rows.length < totalOf('received')" class="cc-more">
              <el-button text size="small" :loading="state.received.loading" @click="load('received', true)">
                加载更多（{{ state.received.rows.length }}/{{ totalOf('received') }}）
              </el-button>
            </div>
          </template>
        </div>
      </aside>

      <section class="cc-panel">
        <div v-if="state.received.reviewLoading" class="cc-panel-skeleton">
          <div class="cc-sk-line is-w40" />
          <div class="cc-sk-grid">
            <div class="cc-sk-col" v-for="n in 3" :key="n">
              <div class="cc-sk-line is-w60" />
              <div class="cc-sk-line" />
              <div class="cc-sk-line is-w80" />
            </div>
          </div>
        </div>
        <EmptyState
          v-else-if="!state.received.review"
          :icon="DocumentChecked"
          title="选择左侧申请开始审核"
          description="三栏对照申请人描述、物品登记信息与 AI 识别特征后再做判断"
        />
        <ClaimReviewPanel
          v-else
          :key="state.received.review.id"
          :claim="state.received.review"
          mode="owner"
          @audited="onAudited"
        />
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Bell, ChatLineSquare, DocumentChecked, Guide, Lock, Present, Search, Stamp
} from '@element-plus/icons-vue'
import ClaimMineCard from '@/components/claim/ClaimMineCard.vue'
import ClaimQueueItem from '@/components/claim/ClaimQueueItem.vue'
import ClaimReviewPanel from '@/components/claim/ClaimReviewPanel.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import { getClaimMineApi, getClaimReceivedApi, getClaimReviewApi } from '@/api/claim'
import { CLAIM_STATUS_TABS } from '@/utils/claimStatus'

/**
 * 认领中心：我发起的（状态时间线 + 拒绝理由/争议）与我收到的
 * （待验证队列 + 三栏对照审核 + AI 建议）双向队列；两个视角布局差异化
 */
const route = useRoute()
const router = useRouter()

const PAGE_SIZE = 8
const VIEW_OPTIONS = [
  { label: '我发起的', value: 'mine' },
  { label: '我收到的', value: 'received' }
]

// 个人中心"查看认领"等入口携带 ?view=received 直达收到的审核队列
const view = ref(route.query.view === 'received' ? 'received' : 'mine')

const state = reactive({
  mine: { rows: [], counts: {}, total: 0, pageNum: 1, loading: false, status: null },
  received: {
    rows: [], counts: {}, total: 0, pageNum: 1, loading: false, status: null,
    selectedId: null, review: null, reviewLoading: false
  }
})

const statusOf = (viewKey) => state[viewKey].status
const totalOf = (viewKey) => Number(state[viewKey].total || 0)
const pendingOf = (viewKey) => Number(state[viewKey].counts?.[0] || 0)
const countOf = (viewKey, status) => Number(state[viewKey].counts?.[status] || 0)

const tabCount = (status) => {
  if (status === null) return totalOf(view.value)
  return countOf(view.value, status)
}

const setStatus = (status) => {
  const bucket = state[view.value]
  if (bucket.status === status) return
  bucket.status = status
  load(view.value)
}

const fetchPage = async (viewKey, pageNum) => {
  const bucket = state[viewKey]
  const api = viewKey === 'mine' ? getClaimMineApi : getClaimReceivedApi
  const res = await api({
    pageNum,
    pageSize: PAGE_SIZE,
    status: bucket.status
  })
  if (res.success && res.data?.page) {
    bucket.counts = res.data.statusCounts || {}
    bucket.total = Number(res.data.page.total || 0)
    return res.data.page.records || []
  }
  return []
}

const load = async (viewKey, append = false) => {
  const bucket = state[viewKey]
  if (append && bucket.loading) return
  const pageNum = append ? bucket.pageNum + 1 : 1
  bucket.loading = true
  try {
    const rows = await fetchPage(viewKey, pageNum)
    bucket.pageNum = pageNum
    bucket.rows = append ? bucket.rows.concat(rows) : rows
    if (viewKey === 'received') {
      // 队列重置后保持选中：原选中项仍在列表则复用，否则选第一条
      const stillThere = bucket.rows.some((row) => row.id === bucket.selectedId)
      if (!stillThere) {
        bucket.selectedId = bucket.rows.length ? bucket.rows[0].id : null
        bucket.review = null
      }
      if (bucket.selectedId) loadReview()
    }
  } finally {
    bucket.loading = false
  }
}

const reload = (viewKey) => {
  const bucket = state[viewKey]
  bucket.pageNum = 1
  // 争议标记等操作只影响行内字段，保留当前页刷新即可
  load(viewKey)
}

const selectClaim = (claim) => {
  state.received.selectedId = claim.id
  loadReview()
}

const loadReview = async () => {
  const bucket = state.received
  if (!bucket.selectedId) return
  bucket.reviewLoading = true
  try {
    const res = await getClaimReviewApi(bucket.selectedId)
    if (res.success) {
      bucket.review = res.data
    }
  } finally {
    bucket.reviewLoading = false
  }
}

// 审核完成：刷新队列计数与当前详情（面板会切换为已审记录态）
const onAudited = async () => {
  await load('received')
  await loadReview()
}

watch(view, () => {
  const bucket = state[view.value]
  if (!bucket.rows.length && !bucket.loading) load(view.value)
})

onMounted(() => {
  load('mine')
  load('received')
})
</script>

<style scoped>
.claim-center {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

/* ---------- 页头 ---------- */

.cc-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.cc-title-row {
  display: flex;
  align-items: center;
  gap: 9px;
}

.cc-title-icon {
  font-size: 24px;
  color: var(--lf-primary);
}

.cc-title {
  font-size: 22px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0;
}

.cc-subtitle {
  font-size: 13px;
  margin: 6px 0 0;
}

/* ---------- 指标行 ---------- */

.cc-metrics {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
}

.cc-metric b {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 2px;
}

.cc-metric b.is-claiming {
  color: #0e7490;
}

.cc-metric b.is-ok {
  color: #2f7d51;
}

.cc-metric-sep {
  width: 1px;
  height: 12px;
  background: var(--lf-border);
}

/* ---------- 工具行 ---------- */

.cc-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.cc-tabs {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.cc-tab {
  border: 1px solid transparent;
  background: transparent;
  border-radius: 999px;
  padding: 3px 13px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.cc-tab:hover {
  color: var(--lf-primary);
}

.cc-tab.is-active {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
}

.cc-tab-count {
  margin-left: 4px;
  font-size: 11.5px;
  opacity: 0.8;
}

/* ---------- 我发起的：列表 + 侧栏 ---------- */

.cc-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 280px;
  gap: 20px;
  align-items: start;
}

.cc-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.cc-more {
  display: flex;
  justify-content: center;
  padding: 4px 0;
}

.cc-aside {
  position: sticky;
  top: 12px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.cc-aside-section {
  padding: 12px 0;
  border-bottom: 1px solid var(--lf-border-light);
}

.cc-aside-section:last-child {
  border-bottom: none;
}

.cc-aside-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 0 8px;
}

.cc-aside-title .el-icon {
  font-size: 14px;
  color: var(--lf-primary);
  opacity: 0.85;
}

.cc-aside-list {
  margin: 0;
  padding-left: 17px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.cc-aside-list li {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
}

.cc-aside-list b {
  color: var(--lf-text);
  font-weight: 600;
}

.cc-aside-text {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
  margin: 0;
}

/* ---------- 我收到的：队列 + 审核面板 ---------- */

.cc-review-grid {
  display: grid;
  grid-template-columns: 330px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.cc-queue {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  overflow: hidden;
  position: sticky;
  top: 12px;
}

.cc-queue-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px 10px;
  border-bottom: 1px solid var(--lf-border-light);
}

.cc-queue-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.cc-queue-body .cc-more {
  padding: 8px 0;
}

.cc-queue :deep(.empty-state-lf) {
  padding: 36px 16px;
}

.cc-queue :deep(.es-title) {
  font-size: 13px;
}

.cc-queue :deep(.es-desc) {
  font-size: 12px;
}

.cc-queue :deep(.es-icon) {
  font-size: 32px;
}

.cc-panel {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 18px 20px;
  min-height: 420px;
}

.cc-panel :deep(.empty-state-lf) {
  padding: 90px 20px;
}

.cc-panel-skeleton {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.cc-sk-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 18px;
}

.cc-sk-col {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.cc-sk-line {
  height: 13px;
  border-radius: 6px;
  background: rgba(31, 35, 41, 0.06);
  animation: cc-pulse 1.4s ease-in-out infinite;
}

.cc-sk-line.is-w40 { width: 40%; }
.cc-sk-line.is-w60 { width: 60%; }
.cc-sk-line.is-w80 { width: 80%; }

@keyframes cc-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.55; }
}

/* ---------- 响应式 ---------- */

@media (max-width: 1100px) {
  .cc-grid {
    grid-template-columns: 1fr;
  }

  .cc-aside {
    position: static;
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 0 20px;
  }

  .cc-aside-section {
    border-bottom: none;
  }
}

@media (max-width: 992px) {
  .cc-review-grid {
    grid-template-columns: 1fr;
  }

  .cc-queue {
    position: static;
  }

  .cc-queue-body {
    max-height: 300px;
    overflow-y: auto;
  }
}

@media (max-width: 768px) {
  .cc-aside {
    grid-template-columns: 1fr;
  }

  .cc-aside-section {
    border-bottom: 1px solid var(--lf-border-light);
    padding: 10px 0;
  }

  .cc-toolbar {
    align-items: stretch;
    flex-direction: column;
    gap: 10px;
  }

  .cc-tabs {
    overflow-x: auto;
    flex-wrap: nowrap;
    padding-bottom: 2px;
  }

  .cc-tab {
    white-space: nowrap;
    flex-shrink: 0;
  }

  .cc-panel {
    padding: 14px;
    min-height: 320px;
  }

  .cc-metrics {
    gap: 8px;
  }
}
</style>
