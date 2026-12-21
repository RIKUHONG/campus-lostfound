<template>
  <div class="claim-audit">
    <!-- 页头 -->
    <header class="ca-header">
      <div class="ca-header-main">
        <div class="ca-title-row">
          <el-icon class="ca-title-icon"><Stamp /></el-icon>
          <h1 class="ca-title">认领审核</h1>
        </div>
        <p class="ca-subtitle text-muted">
          招领处代管物品与证件卡类认领的核验工作台：三栏对照 + AI 建议 + 证件核验留痕
        </p>
      </div>
      <div class="ca-header-actions">
        <el-button :icon="Postcard" @click="router.push('/staff/credential')">核验留痕记录</el-button>
        <el-button :icon="Refresh" :loading="loading" @click="reload">刷新</el-button>
      </div>
    </header>

    <!-- 指标行 -->
    <div class="ca-metrics">
      <span class="ca-metric">
        待核验 <b class="is-claiming">{{ countOf(0) }}</b> 条
      </span>
      <span class="ca-metric-sep" />
      <span class="ca-metric">
        证件卡类 <b>{{ sensitivePending }}</b> 条待核验
      </span>
      <span class="ca-metric-sep" />
      <span class="ca-metric">
        已出结论 <b class="is-ok">{{ concluded }}</b> 条
      </span>
      <span class="ca-metric-sep" />
      <span class="ca-metric text-muted">
        证件类通过必须留痕：学号/工号 + 姓名 + 卡面一致性
      </span>
    </div>

    <!-- 工具行：状态筛选 + 仅证件类 -->
    <div class="ca-toolbar">
      <div class="ca-tabs">
        <button
          v-for="tab in CLAIM_STATUS_TABS"
          :key="String(tab.value)"
          type="button"
          class="ca-tab"
          :class="{ 'is-active': status === tab.value }"
          @click="switchStatus(tab.value)"
        >
          {{ tab.label }}<span v-if="tabCount(tab.value)" class="ca-tab-count">{{ tabCount(tab.value) }}</span>
        </button>
      </div>
      <el-checkbox v-model="sensitiveOnly" size="small" @change="reload">
        仅看证件卡类
      </el-checkbox>
    </div>

    <!-- 三段式：队列 + 审核面板 -->
    <div class="ca-grid">
      <aside class="ca-queue">
        <div class="ca-queue-head">
          <span class="ca-queue-title">核验队列</span>
          <span class="text-muted">先进先审 · {{ total }} 条</span>
        </div>
        <div class="ca-queue-body">
          <ListSkeleton v-if="loading" variant="row" :count="3" />
          <EmptyState
            v-else-if="!rows.length"
            :icon="Stamp"
            title="队列为空"
            :description="sensitiveOnly
              ? '当前筛选下没有证件卡类认领申请'
              : '暂无认领申请，失主提交申请后会出现在这里'"
          />
          <template v-else>
            <ClaimQueueItem
              v-for="claim in rows"
              :key="claim.id"
              :claim="claim"
              :active="claim.id === selectedId"
              @select="selectClaim"
            />
            <div v-if="rows.length < total" class="ca-more">
              <el-button text size="small" :loading="loading" @click="load(true)">
                加载更多（{{ rows.length }}/{{ total }}）
              </el-button>
            </div>
          </template>
        </div>
      </aside>

      <section class="ca-panel">
        <div v-if="reviewLoading" class="ca-panel-skeleton">
          <div class="ca-sk-line is-w40" />
          <div class="ca-sk-grid">
            <div v-for="n in 3" :key="n" class="ca-sk-col">
              <div class="ca-sk-line is-w60" />
              <div class="ca-sk-line" />
              <div class="ca-sk-line is-w80" />
            </div>
          </div>
        </div>
        <EmptyState
          v-else-if="!review"
          :icon="DocumentChecked"
          title="选择左侧申请开始核验"
          description="对照申请人描述、物品登记与 AI 识别特征；证件卡类需现场核验并留痕"
        />
        <ClaimReviewPanel
          v-else
          :key="review.id"
          :claim="review"
          mode="staff"
          @audited="onAudited"
        />
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { DocumentChecked, Postcard, Refresh, Stamp } from '@element-plus/icons-vue'
import ClaimQueueItem from '@/components/claim/ClaimQueueItem.vue'
import ClaimReviewPanel from '@/components/claim/ClaimReviewPanel.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import { getClaimStaffQueueApi, getClaimReviewApi } from '@/api/claim'
import { CLAIM_STATUS_TABS } from '@/utils/claimStatus'

/**
 * staff 认领审核工作台：招领处代管 + 证件卡类全部认领的队列与三栏对照审核；
 * 证件卡类通过必须填写核验留痕（CredentialMarkDialog），留痕可在 /staff/credential 查询
 */
const router = useRouter()

const PAGE_SIZE = 8

const status = ref(null)
const sensitiveOnly = ref(false)
const rows = ref([])
const counts = ref({})
const total = ref(0)
const pageNum = ref(1)
const loading = ref(false)
const selectedId = ref(null)
const review = ref(null)
const reviewLoading = ref(false)

const countOf = (value) => Number(counts.value?.[value] || 0)
const totalAll = computed(() => Object.values(counts.value || {}).reduce((sum, n) => sum + Number(n || 0), 0))
const sensitivePending = ref(0)
const concluded = computed(() => totalAll.value - countOf(0))
const tabCount = (value) => (value === null ? totalAll.value : countOf(value))

// 证件卡类待核验总数独立统计（轻量分页仅取 total，保证指标行口径准确）
const loadSensitivePending = async () => {
  try {
    const res = await getClaimStaffQueueApi({ pageNum: 1, pageSize: 1, status: 0, sensitiveOnly: true })
    if (res.success) {
      sensitivePending.value = Number(res.data?.page?.total || 0)
    }
  } catch (e) {
    // 指标降级为 0，不阻塞主队列
  }
}

const load = async (append = false) => {
  loading.value = true
  if (!append) pageNum.value = 1
  try {
    const res = await getClaimStaffQueueApi({
      pageNum: pageNum.value,
      pageSize: PAGE_SIZE,
      status: status.value,
      sensitiveOnly: sensitiveOnly.value || undefined
    })
    if (res.success && res.data?.page) {
      counts.value = res.data.statusCounts || {}
      total.value = Number(res.data.page.total || 0)
      const records = res.data.page.records || []
      rows.value = append ? rows.value.concat(records) : records
      const stillThere = rows.value.some((row) => row.id === selectedId.value)
      if (!stillThere) {
        selectedId.value = rows.value.length ? rows.value[0].id : null
        review.value = null
      }
      if (selectedId.value) loadReview()
    }
  } finally {
    loading.value = false
  }
}

const reload = () => {
  load(false)
  loadSensitivePending()
}

const switchStatus = (value) => {
  if (status.value === value) return
  status.value = value
  load(false)
}

const selectClaim = (claim) => {
  selectedId.value = claim.id
  loadReview()
}

const loadReview = async () => {
  if (!selectedId.value) return
  reviewLoading.value = true
  try {
    const res = await getClaimReviewApi(selectedId.value)
    if (res.success) {
      review.value = res.data
    }
  } finally {
    reviewLoading.value = false
  }
}

const onAudited = async () => {
  await load(false)
  await loadReview()
}

onMounted(() => {
  load(false)
  loadSensitivePending()
})
</script>

<style scoped>
.claim-audit {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

/* ---------- 页头 ---------- */

.ca-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.ca-title-row {
  display: flex;
  align-items: center;
  gap: 9px;
}

.ca-title-icon {
  font-size: 24px;
  color: var(--lf-primary);
}

.ca-title {
  font-size: 22px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0;
}

.ca-subtitle {
  font-size: 13px;
  margin: 6px 0 0;
}

/* ---------- 指标行 ---------- */

.ca-metrics {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
}

.ca-metric b {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 2px;
}

.ca-metric b.is-claiming {
  color: #0e7490;
}

.ca-metric b.is-ok {
  color: #2f7d51;
}

.ca-metric-sep {
  width: 1px;
  height: 12px;
  background: var(--lf-border);
}

/* ---------- 工具行 ---------- */

.ca-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.ca-tabs {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.ca-tab {
  border: 1px solid transparent;
  background: transparent;
  border-radius: 999px;
  padding: 3px 13px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.ca-tab:hover {
  color: var(--lf-primary);
}

.ca-tab.is-active {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
}

.ca-tab-count {
  margin-left: 4px;
  font-size: 11.5px;
  opacity: 0.8;
}

/* ---------- 队列 + 面板 ---------- */

.ca-grid {
  display: grid;
  grid-template-columns: 340px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.ca-queue {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  overflow: hidden;
  position: sticky;
  top: 12px;
}

.ca-queue-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px 10px;
  border-bottom: 1px solid var(--lf-border-light);
}

.ca-queue-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.ca-queue :deep(.empty-state-lf) {
  padding: 36px 16px;
}

.ca-queue :deep(.es-title) {
  font-size: 13px;
}

.ca-queue :deep(.es-desc) {
  font-size: 12px;
}

.ca-queue :deep(.es-icon) {
  font-size: 32px;
}

.ca-more {
  display: flex;
  justify-content: center;
  padding: 8px 0;
}

.ca-panel {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 18px 20px;
  min-height: 420px;
}

.ca-panel :deep(.empty-state-lf) {
  padding: 90px 20px;
}

.ca-panel-skeleton {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.ca-sk-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 18px;
}

.ca-sk-col {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.ca-sk-line {
  height: 13px;
  border-radius: 6px;
  background: rgba(31, 35, 41, 0.06);
  animation: ca-pulse 1.4s ease-in-out infinite;
}

.ca-sk-line.is-w40 { width: 40%; }
.ca-sk-line.is-w60 { width: 60%; }
.ca-sk-line.is-w80 { width: 80%; }

@keyframes ca-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.55; }
}

/* ---------- 响应式 ---------- */

@media (max-width: 992px) {
  .ca-grid {
    grid-template-columns: 1fr;
  }

  .ca-queue {
    position: static;
  }

  .ca-queue-body {
    max-height: 300px;
    overflow-y: auto;
  }
}

@media (max-width: 768px) {
  .ca-toolbar {
    align-items: stretch;
    flex-direction: column;
    gap: 10px;
  }

  .ca-tabs {
    overflow-x: auto;
    flex-wrap: nowrap;
    padding-bottom: 2px;
  }

  .ca-tab {
    white-space: nowrap;
    flex-shrink: 0;
  }

  .ca-panel {
    padding: 14px;
    min-height: 320px;
  }
}
</style>
