<template>
  <div class="lifecycle-panel">
    <div class="lc-toolbar">
      <div class="lc-toolbar__line">
        <el-segmented v-model="type" :options="TYPE_OPTIONS" size="default" @change="switchType" />
        <div class="lc-status-tabs">
          <button
            v-for="option in statusOptions"
            :key="String(option.value)"
            type="button"
            class="lc-status-tab"
            :class="{ 'is-active': statusFilter === option.value }"
            @click="setStatus(option.value)"
          >
            {{ option.label }}
            <em v-if="option.value !== null" class="lc-status-tab__count">{{ statusCount(option.value) }}</em>
          </button>
        </div>
        <span class="lc-total text-muted">共 {{ total }} 条</span>
      </div>

      <div class="lc-toolbar__line lc-filters">
        <el-input
          v-model="filters.keyword"
          placeholder="搜索标题 / 描述 / 地点"
          clearable
          class="lc-filter lc-filter--keyword"
          :prefix-icon="Search"
          @keyup.enter="search"
          @clear="search"
        />
        <el-cascader
          v-model="filters.categoryId"
          :options="categoryOptions"
          :props="cascaderProps"
          placeholder="物品分类"
          clearable
          class="lc-filter"
          @change="search"
        />
        <el-cascader
          v-model="filters.locationId"
          :options="locationOptions"
          :props="cascaderProps"
          placeholder="所在校区"
          clearable
          class="lc-filter"
          @change="search"
        />
        <el-select
          v-if="type === 'found'"
          v-model="filters.source"
          placeholder="发布来源"
          clearable
          class="lc-filter lc-filter--source"
          @change="search"
        >
          <el-option label="用户发布" value="user" />
          <el-option label="招领处入库" value="staff" />
        </el-select>
        <el-date-picker
          v-model="filters.range"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="提交开始"
          end-placeholder="提交结束"
          unlink-panels
          class="lc-filter lc-filter--date"
          @change="search"
        />
        <el-button :icon="Refresh" @click="reset">重置</el-button>
      </div>
    </div>

    <div class="table-scroll">
      <el-table v-loading="loading" :data="rows" class="lc-table">
        <el-table-column label="物品信息" min-width="260">
          <template #default="{ row }">
            <div class="lc-item">
              <el-image
                :src="formatImageUrl(row.coverImage)"
                fit="cover"
                class="lc-item__cover"
                :preview-src-list="row.coverImage ? [formatImageUrl(row.coverImage)] : []"
                preview-teleported
              >
                <template #error>
                  <div class="lc-item__cover lc-item__cover--fallback"><el-icon><Picture /></el-icon></div>
                </template>
              </el-image>
              <div class="lc-item__main">
                <div class="lc-item__title-line">
                  <span class="lc-item__title" @click="openDrawer(row)">{{ row.title }}</span>
                  <el-tooltip v-if="row.sensitiveHits?.length" content="描述命中违禁词，审核时注意核查" placement="top">
                    <span class="lc-item__flag">!</span>
                  </el-tooltip>
                </div>
                <div class="lc-item__meta text-muted">
                  {{ row.categoryName || '未分类' }}
                  <template v-if="row.sensitive"> · 证件卡类</template>
                  <template v-if="row.source === 'staff'"> · 招领处入库</template>
                  <template v-if="row.imageCount"> · {{ row.imageCount }} 张照片</template>
                </div>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="发布者" width="150">
          <template #default="{ row }">
            <div class="lc-publisher">
              <el-avatar :size="24" :src="formatAvatarUrl(row.publisher?.avatar)">
                <el-icon :size="12"><User /></el-icon>
              </el-avatar>
              <span class="lc-publisher__name">{{ row.publisher?.nickname || '未知用户' }}</span>
              <span v-if="row.publisher?.role === 'staff'" class="chip">招领处</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="地点" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="lc-cell">{{ row.locationName || '未填写' }}</span>
            <span v-if="row.locationDetail" class="text-muted lc-cell__sub">{{ row.locationDetail }}</span>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="92" align="center">
          <template #default="{ row }">
            <span class="lf-status" :class="'tone-' + statusMetaOf(row).tone">{{ row.statusLabel }}</span>
          </template>
        </el-table-column>

        <el-table-column label="浏览" width="70" align="center">
          <template #default="{ row }">
            <span class="text-muted lc-cell--num">{{ row.viewCount || 0 }}</span>
          </template>
        </el-table-column>

        <el-table-column label="提交时间" width="130">
          <template #default="{ row }">
            <span class="lc-cell">{{ shortTime(row.createTime) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="审核留痕" min-width="180">
          <template #default="{ row }">
            <template v-if="row.auditUserName">
              <div class="lc-cell">{{ row.auditUserName }} · {{ shortTime(row.auditTime) }}</div>
              <div v-if="row.rejectReason" class="lc-cell__reason">驳回：{{ row.rejectReason }}</div>
              <div v-else-if="row.closeReason" class="lc-cell__reason">关闭：{{ row.closeReason }}</div>
            </template>
            <span v-else class="text-muted">尚未审核</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="196" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDrawer(row)">预览</el-button>
            <el-button v-if="row.status === 0" link type="primary" size="small" :disabled="busy" @click="runRowAction(row, 'pass')">
              通过
            </el-button>
            <el-button v-if="row.status === 0" link type="danger" size="small" :disabled="busy" @click="openReason(row, 'reject')">
              驳回
            </el-button>
            <el-button
              v-if="(row.type === 'found' ? [1, 2] : [1]).includes(row.status)"
              link
              type="danger"
              size="small"
              :disabled="busy"
              @click="openReason(row, 'takedown')"
            >
              下架
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="lc-pagination">
      <el-pagination
        v-model:current-page="pageNum"
        :page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next"
        background
        @current-change="load"
      />
    </div>

    <el-drawer
      v-model="drawerVisible"
      :title="drawerTitle"
      :size="isMobile ? viewportWidth : '46%'"
      append-to-body
      destroy-on-close
    >
      <el-alert v-if="drawerError" :title="drawerError" type="error" :closable="false" show-icon>
        <el-button size="small" @click="loadDrawerDetail">重试加载详情</el-button>
      </el-alert>
      <AuditDetailPanel
        v-else
        :detail="drawerDetail"
        :loading="drawerLoading"
        :busy="busy"
        class="lc-drawer-body"
        @action="handleDrawerAction"
      />
    </el-drawer>

    <AuditReasonDialog
      v-model:visible="reasonVisible"
      :title="reasonConfig.title"
      :tip="reasonConfig.tip"
      :placeholder="reasonConfig.placeholder"
      :confirm-text="reasonConfig.confirmText"
      :presets="reasonConfig.presets"
      :loading="busy"
      @confirm="submitReason"
    />
  </div>
</template>

<script setup>
import { computed, onActivated, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { Search, Refresh, Picture, User } from '@element-plus/icons-vue'
import AuditDetailPanel from './AuditDetailPanel.vue'
import AuditReasonDialog from './AuditReasonDialog.vue'
import { getAuditDetailApi, getAuditPageApi } from '@/api/audit'
import { getCategoryTreeApi, getLocationTreeApi } from '@/api/dict'
import { foundStatusMeta, lostStatusMeta } from '@/utils/itemStatus'
import { formatImageUrl, formatAvatarUrl } from '@/utils/url'
import { useAuditAction } from '@/composables/useAuditAction'
import { useIsMobile } from '@/composables/useResponsive'
import { useWindowSize } from '@vueuse/core'

/**
 * 全生命周期总览：状态 tab（角标计数）+ 五维筛选 + 表格 + 抽屉预览审核
 */
const props = defineProps({
  counts: { type: Object, default: () => ({ found: {}, lost: {} }) }
})

const emit = defineEmits(['changed'])

const TYPE_OPTIONS = [
  { label: '招领信息', value: 'found' },
  { label: '寻物启事', value: 'lost' }
]

const FOUND_STATUS = [
  { label: '全部', value: null },
  { label: '待审核', value: 0 },
  { label: '招领中', value: 1 },
  { label: '待认领', value: 2 },
  { label: '已归还', value: 3 },
  { label: '已关闭', value: 4 }
]

const LOST_STATUS = [
  { label: '全部', value: null },
  { label: '待审核', value: 0 },
  { label: '寻找中', value: 1 },
  { label: '已找到', value: 2 },
  { label: '已关闭', value: 3 }
]

const REJECT_PRESETS = ['描述与物品明显不符', '疑似违规内容', '信息不完整，无法核实', '图片与物品不一致']
const TAKEDOWN_PRESETS = ['内容违规，不予展示', '重复发布的信息', '疑似虚假或欺诈信息', '线下已另行处理']

const isMobile = useIsMobile()
const { width: viewportWidth } = useWindowSize()
const route = useRoute()
const { busy, runAudit } = useAuditAction()

const type = ref('found')
const statusFilter = ref(null)
const filters = reactive({ keyword: '', categoryId: null, locationId: null, source: null, range: [] })
const rows = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const loading = ref(false)

const categoryOptions = ref([])
const locationOptions = ref([])
const cascaderProps = { checkStrictly: true, emitPath: false }

const statusOptions = computed(() => (type.value === 'found' ? FOUND_STATUS : LOST_STATUS))
const statusCount = (status) => props.counts?.[type.value]?.[status] || 0
const statusMetaOf = (row) => (row.type === 'found' ? foundStatusMeta(row.status) : lostStatusMeta(row.status))
const shortTime = (value) => (value ? String(value).slice(5, 16) : '—')

const buildOptions = (nodes) => (nodes || []).map((node) => ({
  value: node.id,
  label: node.name,
  children: node.children?.length ? buildOptions(node.children) : undefined
}))

const loadDicts = async () => {
  const [categoryRes, locationRes] = await Promise.all([getCategoryTreeApi(), getLocationTreeApi()])
  if (categoryRes.success) categoryOptions.value = buildOptions(categoryRes.data)
  if (locationRes.success) locationOptions.value = buildOptions(locationRes.data)
}

const load = async () => {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize,
      status: statusFilter.value,
      keyword: filters.keyword || undefined,
      categoryId: filters.categoryId ?? undefined,
      locationId: filters.locationId ?? undefined,
      source: type.value === 'found' ? filters.source || undefined : undefined,
      beginDate: filters.range?.[0],
      endDate: filters.range?.[1]
    }
    const res = await getAuditPageApi(type.value, params)
    if (res.success) {
      rows.value = res.data?.records || []
      total.value = Number(res.data?.total || 0)
    }
  } finally {
    loading.value = false
  }
}

const search = () => {
  pageNum.value = 1
  load()
}

const setStatus = (value) => {
  if (statusFilter.value === value) return
  statusFilter.value = value
  search()
}

const switchType = () => {
  statusFilter.value = null
  filters.source = null
  search()
}

const reset = () => {
  filters.keyword = ''
  filters.categoryId = null
  filters.locationId = null
  filters.source = null
  filters.range = []
  search()
}

// ==================== 抽屉预览与审核动作 ====================

const drawerVisible = ref(false)
const drawerDetail = ref(null)
const drawerLoading = ref(false)
const drawerError = ref('')
const drawerTarget = ref(null)
let drawerLoadSeq = 0

const drawerTitle = computed(() => {
  const target = drawerDetail.value || drawerTarget.value
  const prefix = target?.type === 'found' ? '招领信息' : '寻物启事'
  return target ? `${prefix} · ${target.title}` : '信息预览'
})

const openDrawer = async (row) => {
  drawerTarget.value = { type: row.type, id: row.id, title: row.title }
  drawerVisible.value = true
  await loadDrawerDetail()
}

const loadDrawerDetail = async () => {
  const target = drawerTarget.value
  if (!target) return
  const seq = ++drawerLoadSeq
  drawerDetail.value = null
  drawerError.value = ''
  drawerLoading.value = true
  try {
    const res = await getAuditDetailApi(target.type, target.id)
    if (!res.success || !res.data) throw new Error(res.message || '详情加载失败，请重试')
    if (seq === drawerLoadSeq && drawerVisible.value) drawerDetail.value = res.data
  } catch (error) {
    if (seq === drawerLoadSeq) drawerError.value = `详情加载失败：${error?.message || '请检查网络后重试'}`
  } finally {
    if (seq === drawerLoadSeq) drawerLoading.value = false
  }
}

const refreshDrawer = async () => {
  if (drawerVisible.value) await loadDrawerDetail()
}

const handleDrawerAction = (action) => {
  if (!drawerDetail.value) return
  if (action === 'pass') {
    runRowAction(drawerDetail.value, 'pass')
    return
  }
  openReason(drawerDetail.value, action)
}

const runRowAction = async (item, action, reason) => {
  const ok = await runAudit(item, action, reason)
  if (ok) {
    emit('changed')
    load()
    refreshDrawer()
  }
}

// ==================== 理由对话框 ====================

const reasonVisible = ref(false)
const reasonTarget = ref(null)
const reasonAction = ref('reject')

const reasonConfig = computed(() => {
  if (reasonAction.value === 'takedown') {
    return {
      title: '违规下架',
      tip: `下架后「${reasonTarget.value?.title || ''}」立即从大厅隐藏，发布者会收到含原因的站内信，操作将留痕。`,
      placeholder: '请填写下架原因（2-200 字）',
      confirmText: '确认下架',
      presets: TAKEDOWN_PRESETS
    }
  }
  return {
    title: '驳回信息',
    tip: `驳回后「${reasonTarget.value?.title || ''}」将被关闭，发布者会收到含驳回理由的站内信，可修改后重新提交。`,
    placeholder: '请填写驳回理由（2-200 字）',
    confirmText: '确认驳回',
    presets: REJECT_PRESETS
  }
})

const openReason = (item, action) => {
  reasonTarget.value = item
  reasonAction.value = action
  reasonVisible.value = true
}

const submitReason = (reason) => {
  reasonVisible.value = false
  if (reasonTarget.value) {
    runRowAction(reasonTarget.value, reasonAction.value, reason)
  }
}

// 看板下钻带参直达：?categoryId= / ?locationId= / ?type=（缺省招领）
const queryFilters = () => {
  const categoryId = Number(route.query.categoryId)
  const locationId = Number(route.query.locationId)
  return {
    type: route.query.type === 'lost' ? 'lost' : 'found',
    categoryId: Number.isFinite(categoryId) && categoryId > 0 ? categoryId : null,
    locationId: Number.isFinite(locationId) && locationId > 0 ? locationId : null
  }
}

const applyQueryFilters = () => {
  const next = queryFilters()
  if (type.value === next.type && filters.categoryId === next.categoryId
    && filters.locationId === next.locationId) {
    return false
  }
  type.value = next.type
  filters.categoryId = next.categoryId
  filters.locationId = next.locationId
  return true
}

onMounted(() => {
  applyQueryFilters()
  loadDicts()
  load()
})

// KeepAlive 缓存下再次下钻（带新参数回到本页）时同步筛选并刷新
let skipFirstActivated = true
onActivated(() => {
  if (skipFirstActivated) {
    skipFirstActivated = false
    return
  }
  if (applyQueryFilters()) {
    statusFilter.value = null
    filters.source = null
    load()
  }
})
</script>

<style scoped>
.lifecycle-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.lc-toolbar__line {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.lc-status-tabs {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}

.lc-status-tab {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid transparent;
  background: transparent;
  border-radius: 999px;
  padding: 3px 12px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.lc-status-tab:hover {
  color: var(--lf-primary);
}

.lc-status-tab.is-active {
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
  font-weight: 600;
}

.lc-status-tab__count {
  font-style: normal;
  font-size: 11.5px;
  color: var(--lf-text-muted);
}

.lc-status-tab.is-active .lc-status-tab__count {
  color: rgba(37, 99, 235, 0.75);
}

.lc-total {
  margin-left: auto;
  font-size: 12.5px;
  white-space: nowrap;
}

.lc-filters {
  padding-bottom: 2px;
}

.lc-filter {
  width: 168px;
}

.lc-filter--keyword {
  width: 230px;
}

.lc-filter--source {
  width: 128px;
}

.lc-filter--date {
  width: 260px;
}

.table-scroll {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  overflow-x: auto;
}

.lc-table {
  min-width: 1080px;
}

.lc-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 0;
}

.lc-item__cover {
  width: 44px;
  height: 44px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
}

.lc-item__cover--fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
  background: var(--lf-bg-soft);
}

.lc-item__main {
  min-width: 0;
}

.lc-item__title-line {
  display: flex;
  align-items: center;
  gap: 6px;
}

.lc-item__title {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
  transition: color var(--lf-transition);
}

.lc-item__title:hover {
  color: var(--lf-primary);
}

.lc-item__flag {
  flex-shrink: 0;
  width: 15px;
  height: 15px;
  border-radius: 50%;
  border: 1px solid rgba(220, 38, 38, 0.4);
  color: #b91c1c;
  font-size: 11px;
  font-weight: 700;
  line-height: 13px;
  text-align: center;
}

.lc-item__meta {
  font-size: 12px;
  margin-top: 3px;
}

.lc-publisher {
  display: flex;
  align-items: center;
  gap: 6px;
}

.lc-publisher__name {
  font-size: 13px;
  max-width: 70px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.lc-cell {
  font-size: 12.5px;
  color: var(--lf-text);
  line-height: 1.5;
}

.lc-cell--num {
  font-size: 12.5px;
}

.lc-cell__sub {
  display: block;
  font-size: 12px;
  line-height: 1.5;
}

.lc-cell__reason {
  font-size: 12px;
  color: #b45309;
  line-height: 1.5;
  margin-top: 2px;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.lc-pagination {
  display: flex;
  justify-content: flex-end;
}

.lc-drawer-body {
  padding: 0 4px;
}

@media (max-width: 768px) {
  .lc-total {
    margin-left: 0;
    width: 100%;
  }

  .lc-filter,
  .lc-filter--keyword,
  .lc-filter--source,
  .lc-filter--date {
    width: 100%;
  }

  .lc-pagination {
    justify-content: center;
  }
}
</style>
