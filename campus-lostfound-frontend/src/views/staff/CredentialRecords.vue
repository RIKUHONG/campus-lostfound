<template>
  <div class="credential-records">
    <!-- 页头 -->
    <header class="cr-header">
      <div class="cr-header-main">
        <div class="cr-title-row">
          <el-icon class="cr-title-icon"><Postcard /></el-icon>
          <h1 class="cr-title">证件核验记录</h1>
        </div>
        <p class="cr-subtitle text-muted">
          证件卡类认领的核验留痕台账：报称学号/工号、姓名与卡面一致性结论，落库后不可修改
        </p>
      </div>
      <div class="cr-header-actions">
        <el-button :icon="Stamp" @click="router.push('/staff/claim-audit')">去认领审核</el-button>
      </div>
    </header>

    <!-- 指标行 -->
    <div class="cr-metrics">
      <span class="cr-metric">
        留痕记录 <b>{{ total }}</b> 条
      </span>
      <span class="cr-metric-sep" />
      <span class="cr-metric">
        卡面一致 <b class="is-ok">{{ consistentCount }}</b> 条
      </span>
      <span class="cr-metric-sep" />
      <span class="cr-metric">
        不一致 <b class="is-bad">{{ inconsistentCount }}</b> 条
      </span>
      <span class="cr-metric-sep" />
      <span class="cr-metric text-muted">每条证件卡类认领的通过/拒绝均对应一条留痕</span>
    </div>

    <!-- 状态筛选 -->
    <div class="cr-toolbar">
      <div class="cr-tabs">
        <button
          v-for="tab in CLAIM_STATUS_TABS"
          :key="String(tab.value)"
          type="button"
          class="cr-tab"
          :class="{ 'is-active': status === tab.value }"
          @click="switchStatus(tab.value)"
        >
          {{ tab.label }}<span v-if="tabCount(tab.value)" class="cr-tab-count">{{ tabCount(tab.value) }}</span>
        </button>
      </div>
      <el-button text :icon="Refresh" :loading="loading" @click="load(false)">刷新</el-button>
    </div>

    <!-- 台账表格 -->
    <div class="cr-table">
      <el-table
        v-loading="loading"
        :data="rows"
        row-key="id"
        :expand-row-keys="expanded"
        size="default"
      >
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="cr-expand">
              <div class="cr-expand-block">
                <label>申请人特征描述</label>
                <p>{{ row.featureDesc || '—' }}</p>
              </div>
              <div v-if="row.credentialCheck?.conclusion" class="cr-expand-block">
                <label>核验补充说明</label>
                <p>{{ row.credentialCheck.conclusion }}</p>
              </div>
              <div class="cr-expand-block">
                <label>核验方式</label>
                <p>{{ row.verifyTypeLabel || '证件核验' }}</p>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="认领单号" min-width="150">
          <template #default="{ row }">
            <span class="cr-no">{{ row.claimNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="核验物品" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="cr-item-cell">
              <span class="cr-item-title">{{ row.foundItem?.title || '—' }}</span>
              <span class="cr-item-sub text-muted">{{ row.foundItem?.categoryName || '' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="申请人" min-width="110">
          <template #default="{ row }">
            <div class="cr-item-cell">
              <span>{{ row.applicant?.nickname || '—' }}</span>
              <span class="cr-item-sub text-muted">档案 {{ row.applicant?.studentNo || '未登记' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="报称学号/工号" min-width="120">
          <template #default="{ row }">
            <span class="cr-mono">{{ row.credentialCheck?.studentNo || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="报称姓名" min-width="90">
          <template #default="{ row }">
            {{ row.credentialCheck?.name || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="卡面一致性" width="100">
          <template #default="{ row }">
            <span class="cr-consistent" :class="row.credentialCheck?.consistent ? 'is-ok' : 'is-bad'">
              {{ row.credentialCheck?.consistent ? '一致' : '不一致' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="核验人" min-width="90">
          <template #default="{ row }">
            {{ row.credentialCheck?.verifierName || row.verifierName || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="核验时间" min-width="135">
          <template #default="{ row }">
            {{ row.credentialCheck?.checkTime || fullTime(row.verifyTime) || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="认领状态" width="95">
          <template #default="{ row }">
            <span class="lf-status" :class="'tone-' + claimStatusMeta(row.status).tone">{{ row.statusLabel }}</span>
          </template>
        </el-table-column>
        <template #empty>
          <EmptyState
            :icon="Postcard"
            title="暂无核验留痕"
            description="在认领审核中处理证件卡类申请后，留痕记录会出现在这里"
          />
        </template>
      </el-table>
    </div>

    <div v-if="rows.length < total" class="cr-more">
      <el-button text :loading="loading" @click="load(true)">
        加载更多（{{ rows.length }}/{{ total }}）
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Postcard, Refresh, Stamp } from '@element-plus/icons-vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { getClaimCredentialRecordsApi } from '@/api/claim'
import { CLAIM_STATUS_TABS, claimStatusMeta } from '@/utils/claimStatus'

/**
 * 证件核验留痕台账（TASK012 留痕数据的查询入口）：
 * credential_check 非空的认领记录，含报称信息、一致性结论与核验人时间
 */
const router = useRouter()

const PAGE_SIZE = 10

const status = ref(null)
const rows = ref([])
const counts = ref({})
const total = ref(0)
const pageNum = ref(1)
const loading = ref(false)
const expanded = ref([])

const countOf = (value) => Number(counts.value?.[value] || 0)
const totalAll = computed(() => Object.values(counts.value || {}).reduce((sum, n) => sum + Number(n || 0), 0))
const tabCount = (value) => (value === null ? totalAll.value : countOf(value))
const consistentCount = computed(() => rows.value.filter((row) => row.credentialCheck?.consistent).length)
const inconsistentCount = computed(() => rows.value.filter((row) => row.credentialCheck && row.credentialCheck.consistent === false).length)

const fullTime = (value) => (value ? String(value).replace('T', ' ').slice(0, 19) : '')

const load = async (append = false) => {
  loading.value = true
  if (!append) pageNum.value = 1
  try {
    const res = await getClaimCredentialRecordsApi({
      pageNum: pageNum.value,
      pageSize: PAGE_SIZE,
      status: status.value
    })
    if (res.success && res.data?.page) {
      counts.value = res.data.statusCounts || {}
      total.value = Number(res.data.page.total || 0)
      const records = res.data.page.records || []
      rows.value = append ? rows.value.concat(records) : records
    }
  } finally {
    loading.value = false
  }
}

const switchStatus = (value) => {
  if (status.value === value) return
  status.value = value
  load(false)
}

onMounted(() => load(false))
</script>

<style scoped>
.credential-records {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

/* ---------- 页头 ---------- */

.cr-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.cr-title-row {
  display: flex;
  align-items: center;
  gap: 9px;
}

.cr-title-icon {
  font-size: 24px;
  color: var(--lf-primary);
}

.cr-title {
  font-size: 22px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0;
}

.cr-subtitle {
  font-size: 13px;
  margin: 6px 0 0;
}

/* ---------- 指标行 ---------- */

.cr-metrics {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
}

.cr-metric b {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 2px;
}

.cr-metric b.is-ok {
  color: #2f7d51;
}

.cr-metric b.is-bad {
  color: #c0402f;
}

.cr-metric-sep {
  width: 1px;
  height: 12px;
  background: var(--lf-border);
}

/* ---------- 工具行 ---------- */

.cr-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.cr-tabs {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.cr-tab {
  border: 1px solid transparent;
  background: transparent;
  border-radius: 999px;
  padding: 3px 13px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.cr-tab:hover {
  color: var(--lf-primary);
}

.cr-tab.is-active {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
}

.cr-tab-count {
  margin-left: 4px;
  font-size: 11.5px;
  opacity: 0.8;
}

/* ---------- 表格 ---------- */

.cr-table {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  overflow: hidden;
}

.cr-table :deep(.el-table) {
  --el-table-border-color: var(--lf-border-light);
  --el-table-header-bg-color: var(--lf-bg-soft);
}

.cr-table :deep(.el-table th.el-table__cell) {
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  font-weight: 600;
}

.cr-table :deep(.el-table .el-table__cell) {
  padding: 10px 0;
}

.cr-no {
  font-family: 'SF Mono', Consolas, monospace;
  font-size: 12px;
  letter-spacing: 0.3px;
}

.cr-mono {
  font-family: 'SF Mono', Consolas, monospace;
  font-size: 12.5px;
}

.cr-item-cell {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.cr-item-title {
  font-size: 13px;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cr-item-sub {
  font-size: 11.5px;
}

.cr-consistent {
  display: inline-flex;
  align-items: center;
  border: 1px solid;
  border-radius: 999px;
  padding: 0 9px;
  line-height: 19px;
  font-size: 12px;
}

.cr-consistent.is-ok {
  color: #2f7d51;
  border-color: rgba(47, 125, 81, 0.3);
}

.cr-consistent.is-bad {
  color: #c0402f;
  border-color: rgba(192, 64, 47, 0.3);
}

.cr-expand {
  display: grid;
  grid-template-columns: 1.4fr 1fr 0.6fr;
  gap: 16px;
  padding: 4px 12px;
}

.cr-expand-block label {
  display: block;
  font-size: 11.5px;
  color: var(--lf-text-muted);
  margin-bottom: 3px;
}

.cr-expand-block p {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
}

.cr-more {
  display: flex;
  justify-content: center;
  padding: 4px 0;
}

/* ---------- 响应式 ---------- */

@media (max-width: 992px) {
  .cr-expand {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .cr-table {
    overflow-x: auto;
  }

  .cr-toolbar {
    align-items: stretch;
    flex-direction: column;
    gap: 10px;
  }

  .cr-tabs {
    overflow-x: auto;
    flex-wrap: nowrap;
    padding-bottom: 2px;
  }

  .cr-tab {
    white-space: nowrap;
    flex-shrink: 0;
  }
}
</style>
