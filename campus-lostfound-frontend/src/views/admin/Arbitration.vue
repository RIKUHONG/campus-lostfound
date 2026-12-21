<template>
  <div class="arb-page">
    <header class="page-head">
      <div>
        <h2 class="page-head__title">认领仲裁</h2>
        <p class="page-head__sub">
          争议单证据链核查与强制判定：三栏对照申请人描述、物品登记与 AI 识别特征，
          可指定申请人判定归属或关闭双方，全部动作留痕并站内信通知
        </p>
      </div>
      <div class="page-head__side">
        <div class="head-stats">
          <span class="head-stat"><em :class="{ 'is-hot': openCount > 0 }">{{ openCount }}</em>争议中</span>
          <span class="head-divider"></span>
          <span class="head-stat"><em>{{ resolvedCount }}</em>已仲裁</span>
        </div>
        <el-button :icon="RefreshIcon" @click="reload">刷新</el-button>
      </div>
    </header>

    <nav class="arb-views">
      <button
        v-for="view in VIEWS"
        :key="view.key"
        type="button"
        class="arb-view"
        :class="{ 'is-active': activeView === view.key }"
        @click="switchView(view.key)"
      >
        {{ view.label }}
        <em v-if="view.key === 'open'">{{ openCount }}</em>
        <em v-else-if="view.key === 'resolved'">{{ resolvedCount }}</em>
      </button>
    </nav>

    <div class="arb-toolbar">
      <nav class="arb-chips">
        <button
          v-for="tab in CLAIM_STATUS_TABS"
          :key="String(tab.value)"
          type="button"
          class="arb-chip"
          :class="{ 'is-active': status === tab.value }"
          @click="switchStatus(tab.value)"
        >
          {{ tab.label }}
          <em v-if="tab.value !== null">{{ statusCount(tab.value) }}</em>
        </button>
      </nav>
      <span class="text-muted arb-toolbar__hint">{{ activeViewMeta.hint }}</span>
    </div>

    <div class="card arb-table-card">
      <el-table
        v-loading="loading"
        :data="rows"
        class="arb-table"
        :row-class-name="rowClass"
        @row-click="openDetail"
      >
        <el-table-column label="认领单" width="130">
          <template #default="{ row }">
            <span class="arb-no">{{ row.claimNo || '—' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="物品" min-width="220">
          <template #default="{ row }">
            <div class="arb-item">
              <el-image
                :src="formatImageUrl(row.foundItem?.coverImage)"
                fit="cover"
                class="arb-item__cover"
                :preview-src-list="row.foundItem?.coverImage ? [formatImageUrl(row.foundItem.coverImage)] : []"
                preview-teleported
                @click.stop
              >
                <template #error>
                  <div class="arb-item__cover arb-item__cover--fallback"><el-icon><Picture /></el-icon></div>
                </template>
              </el-image>
              <div class="arb-item__main">
                <span class="arb-item__title" @click.stop="openFound(row.foundItem?.id)">
                  {{ row.foundItem?.title || '物品已删除' }}
                </span>
                <span class="text-muted">
                  {{ row.foundItem?.categoryName || '未分类' }}
                  <template v-if="row.foundItem?.sensitive"> · 证件卡类</template>
                  <template v-if="row.foundItem?.source === 'staff'"> · 招领处代管</template>
                </span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="申请人" width="150">
          <template #default="{ row }">
            <div class="arb-user">
              <el-avatar :size="24" :src="formatAvatarUrl(row.applicant?.avatar)">
                <el-icon :size="12"><User /></el-icon>
              </el-avatar>
              <span>{{ row.applicant?.nickname || '未知用户' }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="96">
          <template #default="{ row }">
            <span class="lf-status" :class="'tone-' + claimStatusMeta(row.status).tone">
              {{ row.statusLabel }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="争议" width="120">
          <template #default="{ row }">
            <span v-if="row.dispute === 1" class="lf-status tone-auditing">争议中</span>
            <span v-else-if="row.dispute === 2" class="lf-status tone-closed">已仲裁</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>

        <el-table-column label="时间线" width="176">
          <template #default="{ row }">
            <div class="arb-times text-muted">
              <span>提交 {{ shortTime(row.createTime) }}</span>
              <span v-if="row.verifyTime">审核 {{ shortTime(row.verifyTime) }}</span>
              <span v-if="row.receiveTime">归还 {{ shortTime(row.receiveTime) }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="审核理由" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.auditReason" class="arb-reason">{{ row.auditReason }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="82" fixed="right" align="center">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click.stop="openDetail(row)">处理</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <EmptyState
            icon="ChatDotRound"
            title="暂无相关认领单"
            :description="activeView === 'open'
              ? '当前没有待处理的争议，被拒绝申请人可在认领详情页发起争议后进入此处'
              : '当前筛选条件下没有认领单，可切换视图或状态'"
          />
        </template>
      </el-table>

      <div v-if="total > pageSize" class="arb-pagination">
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

    <ArbitrationDrawer v-model="drawerVisible" :claim-id="activeClaimId" @refresh="load" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Picture, Refresh as RefreshIcon, User } from '@element-plus/icons-vue'
import { getArbitrationClaimsApi } from '@/api/claim'
import { CLAIM_STATUS_TABS, claimStatusCount, claimStatusMeta } from '@/utils/claimStatus'
import { formatAvatarUrl, formatImageUrl } from '@/utils/url'
import EmptyState from '@/components/common/EmptyState.vue'
import ArbitrationDrawer from '@/components/admin/arbitration/ArbitrationDrawer.vue'

/** 三个工作视图：待仲裁（争议中置顶）/ 已仲裁 / 全部认领（可按状态下钻） */
const VIEWS = [
  { key: 'open', label: '待仲裁', hint: '被拒绝申请人发起的争议单，逐条核查证据链后判定归属或关闭双方' },
  { key: 'resolved', label: '已仲裁', hint: '已作出判定的争议单，可回看仲裁留痕与判定对象' },
  { key: 'all', label: '全部认领', hint: '全平台认领申请总览，支持按状态筛选，点任意单据进入证据链核查' }
]

const route = useRoute()
const router = useRouter()

const activeView = ref('open')
const status = ref(null)
const rows = ref([])
const counts = ref({})
const disputeCounts = ref({})
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const loading = ref(false)

const drawerVisible = ref(false)
const activeClaimId = ref(null)

const openCount = computed(() => Number(disputeCounts.value.open || 0))
const resolvedCount = computed(() => Number(disputeCounts.value.resolved || 0))
const activeViewMeta = computed(() => VIEWS.find((view) => view.key === activeView.value) || VIEWS[0])

const statusCount = (value) => claimStatusCount(counts.value, value)
const shortTime = (value) => (value ? String(value).replace('T', ' ').slice(5, 16) : '—')

const rowClass = ({ row }) => (row.dispute === 1 ? 'is-dispute' : '')

const load = async () => {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize,
      status: status.value ?? undefined
    }
    if (activeView.value === 'open') params.dispute = 1
    else if (activeView.value === 'resolved') params.dispute = 2

    const res = await getArbitrationClaimsApi(params)
    if (res.success) {
      rows.value = res.data?.page?.records || []
      total.value = Number(res.data?.page?.total || 0)
      counts.value = res.data?.statusCounts || {}
      disputeCounts.value = res.data?.disputeCounts || {}
    }
  } finally {
    loading.value = false
  }
}

const reload = () => {
  pageNum.value = 1
  load()
}

const syncQuery = () => {
  router.replace({
    query: {
      ...route.query,
      view: activeView.value === 'open' ? undefined : activeView.value,
      status: status.value === null ? undefined : String(status.value)
    }
  })
}

const switchView = (key) => {
  if (activeView.value === key) return
  activeView.value = key
  status.value = null
  syncQuery()
  reload()
}

const switchStatus = (value) => {
  if (status.value === value) return
  status.value = value
  syncQuery()
  reload()
}

const openDetail = (row) => {
  if (!row?.id) return
  activeClaimId.value = row.id
  drawerVisible.value = true
}

const openFound = (id) => {
  if (id) router.push(`/found/${id}`)
}

// 全局看板漏斗层下钻：?status= 直达对应状态（自动切到全部认领视图）
watch(
  () => route.query.status,
  (value) => {
    const next = value === undefined || value === null || value === '' ? null : Number(value)
    if (!CLAIM_STATUS_TABS.some((tab) => tab.value === next)) return
    if (status.value !== next) {
      status.value = next
      if (next !== null && activeView.value !== 'all') activeView.value = 'all'
      reload()
    }
  }
)

onMounted(() => {
  const initialView = VIEWS.some((view) => view.key === route.query.view) ? route.query.view : 'open'
  activeView.value = initialView
  const initialStatus = route.query.status === undefined ? null : Number(route.query.status)
  status.value = CLAIM_STATUS_TABS.some((tab) => tab.value === initialStatus) ? initialStatus : null
  if (status.value !== null && activeView.value !== 'all') activeView.value = 'all'
  load()
})
</script>

<style scoped>
.arb-page {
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

.page-head__side {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

.head-stats {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  white-space: nowrap;
}

.head-stat em {
  font-style: normal;
  font-size: 17px;
  font-weight: 600;
  color: var(--lf-text-secondary);
  margin-right: 5px;
  font-variant-numeric: tabular-nums;
}

.head-stat em.is-hot {
  color: #b45309;
}

.head-divider {
  width: 1px;
  height: 14px;
  background: var(--lf-border);
}

/* 主视图分段：待仲裁 / 已仲裁 / 全部认领 */
.arb-views {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: var(--lf-bg-soft);
  width: fit-content;
  max-width: 100%;
  overflow-x: auto;
}

.arb-view {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 16px;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  font-size: 13.5px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  white-space: nowrap;
  transition: background-color var(--lf-transition), color var(--lf-transition);
}

.arb-view:hover {
  color: var(--lf-primary);
}

.arb-view.is-active {
  background: #fff;
  color: var(--lf-primary);
  font-weight: 600;
  box-shadow: 0 1px 2px rgba(31, 35, 41, 0.06);
}

.arb-view em {
  font-style: normal;
  font-size: 12px;
  color: var(--lf-text-muted);
  font-variant-numeric: tabular-nums;
}

.arb-view.is-active em {
  color: var(--lf-primary);
}

/* 状态胶囊筛选（视图内叠加）+ 视图说明 */
.arb-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.arb-chips {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.arb-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 12px;
  border: 1px solid var(--lf-border-light);
  border-radius: 999px;
  background: #fff;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  white-space: nowrap;
  transition: all var(--lf-transition);
}

.arb-chip:hover {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.arb-chip.is-active {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.45);
  background: var(--lf-primary-bg);
  font-weight: 500;
}

.arb-chip em {
  font-style: normal;
  font-size: 11.5px;
  color: var(--lf-text-muted);
  font-variant-numeric: tabular-nums;
}

.arb-toolbar__hint {
  font-size: 12px;
}

.arb-table-card {
  padding: 6px 14px 14px;
}

.arb-table :deep(.el-table__row) {
  cursor: pointer;
}

.arb-table :deep(.el-table__row.is-dispute) td:first-child {
  position: relative;
}

.arb-no {
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  font-variant-numeric: tabular-nums;
}

.arb-item {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.arb-item__cover {
  width: 40px;
  height: 40px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
  background: var(--lf-bg-soft);
}

.arb-item__cover--fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
}

.arb-item__main {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.arb-item__title {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
}

.arb-item__title:hover {
  color: var(--lf-primary);
}

.arb-item__main .text-muted {
  font-size: 12px;
}

.arb-user {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.arb-times {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 12px;
  line-height: 1.5;
}

.arb-reason {
  font-size: 12.5px;
  color: var(--lf-text-secondary);
}

.arb-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 12px;
}

@media (max-width: 768px) {
  .page-head {
    flex-direction: column;
    align-items: stretch;
  }

  .page-head__side {
    justify-content: space-between;
    flex-wrap: wrap;
  }

  .arb-views {
    width: 100%;
  }

  .arb-view {
    flex: 1;
    justify-content: center;
    padding: 7px 8px;
  }

  .arb-toolbar {
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
  }

  .arb-toolbar__hint {
    display: none;
  }

  .arb-table-card {
    padding: 0 4px 10px;
  }
}
</style>
