<template>
  <div class="hall-page">
    <header class="hall-header">
      <div class="hall-head-main">
        <div class="hall-title-row">
          <el-icon class="hall-title-icon"><component :is="typeIcon" /></el-icon>
          <h1 class="hall-title">{{ title }}</h1>
        </div>
        <p class="hall-subtitle text-muted">
          {{ subtitle }}
          <span v-if="!firstLoading" class="hall-count">· 共 {{ total }} 条{{ unit }}</span>
        </p>
      </div>
      <div class="hall-head-actions">
        <el-button text :icon="Right" @click="router.push(switchHall.path)">{{ switchHall.label }}</el-button>
        <el-button type="primary" :icon="Plus" @click="router.push(primaryAction.path)">
          {{ primaryAction.label }}
        </el-button>
      </div>
    </header>

    <HallFilters
      :filters="filters"
      :category-options="categoryTree"
      :location-options="locationTree"
      @change="onFiltersChange"
    />

    <div class="hall-layout">
      <aside class="hall-aside">
        <div class="hall-aside-card">
          <CategoryQuickNav
            :variant="isNarrow ? 'horizontal' : 'vertical'"
            :tree="categoryTree"
            :counts="categoryCounts"
            :loading="firstLoading || pageLoading"
            :selected="filters.categoryId"
            @select="onCategorySelect"
          />
        </div>
        <div class="hall-tips">
          <slot name="aside" />
        </div>
      </aside>

      <main ref="mainRef" class="hall-main" v-loading="pageLoading">
        <ListSkeleton v-if="firstLoading" :count="6" variant="card" />
        <EmptyState
          v-else-if="!rows.length"
          :icon="hasFilter ? Search : Box"
          :title="hasFilter ? '没有符合条件的信息' : emptyTitle"
          :description="hasFilter ? '试试放宽筛选范围、更换关键词，或切换时间段' : emptyDescription"
          :action-text="hasFilter ? '清除筛选' : ''"
          @action="clearFilters"
        />
        <template v-else>
          <div class="hall-grid">
            <ItemCard v-for="item in rows" :key="item.id" :item="item" :type="type" />
          </div>
          <div v-if="total > pageSize" class="hall-pagination">
            <el-pagination
              v-model:current-page="pageNum"
              :page-size="pageSize"
              :total="total"
              layout="prev, pager, next"
              background
              @current-change="onPageChange"
            />
          </div>
        </template>
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus, Right, Box, Search } from '@element-plus/icons-vue'
import HallFilters from './HallFilters.vue'
import CategoryQuickNav from './CategoryQuickNav.vue'
import ItemCard from './ItemCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import { getFoundHallApi } from '@/api/found'
import { getLostHallApi } from '@/api/lost'
import { getCategoryTreeApi, getLocationTreeApi } from '@/api/dict'
import { useIsMobile } from '@/composables/useResponsive'

const props = defineProps({
  type: { type: String, required: true },
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  unit: { type: String, default: '信息' },
  switchHall: { type: Object, required: true },
  primaryAction: { type: Object, required: true },
  emptyTitle: { type: String, default: '暂无信息' },
  emptyDescription: { type: String, default: '' }
})

const route = useRoute()
const router = useRouter()

// ≤1024px 侧栏分类导航收起为内容区上方的横向分类条
const isNarrow = useIsMobile(1024)
const isFound = computed(() => props.type === 'found')

const categoryTree = ref([])
const categoryCounts = ref(null)
const locationTree = ref([])
const rows = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 12
const firstLoading = ref(true)
const pageLoading = ref(false)
const mainRef = ref(null)
let loadSequence = 0

const filters = reactive({
  keyword: '',
  categoryId: null,
  locationId: null,
  period: 'all',
  dateRange: null,
  sort: 'latest'
})

const hasFilter = computed(() =>
  !!(filters.keyword || filters.categoryId || filters.locationId ||
    (filters.period !== 'all' && (filters.period !== 'custom' || filters.dateRange?.length)) ||
    filters.sort !== 'latest')
)

const typeIcon = computed(() => (isFound.value ? Box : Search))

/* ---------- 筛选条件与 URL query 双向同步（门户/看板可带参直达大厅） ---------- */

const buildQuery = () => {
  const query = {}
  if (filters.keyword) query.keyword = filters.keyword
  if (filters.categoryId) query.categoryId = String(filters.categoryId)
  if (filters.locationId) query.locationId = String(filters.locationId)
  if (filters.period === 'custom') {
    if (filters.dateRange?.[0]) query.begin = filters.dateRange[0]
    if (filters.dateRange?.[1]) query.end = filters.dateRange[1]
  } else if (filters.period !== 'all') {
    query.days = filters.period.replace('d', '')
  }
  if (filters.sort !== 'latest') query.sort = filters.sort
  if (pageNum.value > 1) query.page = String(pageNum.value)
  return query
}

const stateFromQuery = (query) => {
  const next = {
    keyword: typeof query.keyword === 'string' ? query.keyword : '',
    categoryId: query.categoryId ? Number(query.categoryId) : null,
    locationId: query.locationId ? Number(query.locationId) : null,
    period: 'all',
    dateRange: null,
    sort: query.sort === 'hot' ? 'hot' : 'latest'
  }
  if (query.days && ['3', '7', '30'].includes(query.days)) {
    next.period = `${query.days}d`
  } else if (query.begin && query.end) {
    next.period = 'custom'
    next.dateRange = [query.begin, query.end]
  }
  return next
}

const syncUrl = () => {
  const query = buildQuery()
  if (JSON.stringify(query) !== JSON.stringify(route.query)) {
    router.replace({ query })
  }
}

watch(
  () => route.query,
  (query) => {
    // 自身 syncUrl 触发的 replace 与当前状态等价时跳过，避免重复请求
    const next = stateFromQuery(query)
    const nextPage = query.page ? Number(query.page) || 1 : 1
    const same = JSON.stringify(next) === JSON.stringify({ ...filters }) && nextPage === pageNum.value
    if (same) return
    Object.assign(filters, next)
    pageNum.value = nextPage
    load()
  }
)

/* ---------- 数据加载 ---------- */

const load = async () => {
  const sequence = ++loadSequence
  const loadingRef = rows.value.length ? pageLoading : firstLoading
  loadingRef.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize,
      categoryId: filters.categoryId || undefined,
      locationId: filters.locationId || undefined,
      keyword: filters.keyword?.trim() || undefined
    }
    if (filters.period === 'custom' && filters.dateRange?.length === 2) {
      params.beginDate = filters.dateRange[0]
      params.endDate = filters.dateRange[1]
    } else if (filters.period !== 'all') {
      params.days = Number(filters.period.replace('d', ''))
    }
    if (filters.sort !== 'latest') params.sort = filters.sort

    const res = isFound.value ? await getFoundHallApi(params) : await getLostHallApi(params)
    if (sequence !== loadSequence) return
    if (res.success) {
      rows.value = res.data?.records || []
      total.value = Number(res.data?.total || 0)
      categoryCounts.value = res.data?.categoryCounts || null
    }
  } finally {
    if (sequence === loadSequence) {
      firstLoading.value = false
      pageLoading.value = false
    }
  }
}

const onFiltersChange = (next) => {
  // 选了“自定义”但未选完整日期区间时视为全部，避免该暂态写进 URL 同步链路
  if (next.period === 'custom' && next.dateRange?.length !== 2) {
    next.period = 'all'
    next.dateRange = null
  }
  Object.assign(filters, next)
  pageNum.value = 1
  syncUrl()
  load()
}

const onCategorySelect = (categoryId) => {
  if (filters.categoryId === categoryId) return
  filters.categoryId = categoryId
  pageNum.value = 1
  syncUrl()
  load()
}

const clearFilters = () => {
  Object.assign(filters, {
    keyword: '',
    categoryId: null,
    locationId: null,
    period: 'all',
    dateRange: null,
    sort: 'latest'
  })
  pageNum.value = 1
  syncUrl()
  load()
}

const onPageChange = () => {
  syncUrl()
  load()
  mainRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

const normalizeTree = (nodes) =>
  (nodes || []).map((node) => ({
    ...node,
    children: node.children?.length ? normalizeTree(node.children) : undefined
  }))

onMounted(async () => {
  Object.assign(filters, stateFromQuery(route.query))
  pageNum.value = route.query.page ? Number(route.query.page) || 1 : 1
  const [categoryRes, locationRes] = await Promise.all([getCategoryTreeApi(), getLocationTreeApi()])
  if (categoryRes.success) categoryTree.value = normalizeTree(categoryRes.data)
  if (locationRes.success) locationTree.value = normalizeTree(locationRes.data)
  load()
})
</script>

<style scoped>
.hall-page {
  padding: 6px 2px 30px;
}

/* 页头 */
.hall-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-bottom: 16px;
}

.hall-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.hall-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
}

.hall-title {
  font-size: 21px;
  font-weight: 600;
}

.hall-subtitle {
  font-size: 13px;
  margin-top: 5px;
}

.hall-count {
  margin-left: 4px;
}

.hall-head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

/* 双栏：左侧分类导航 + 右侧卡片流 */
.hall-layout {
  display: grid;
  grid-template-columns: 228px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.hall-aside {
  display: flex;
  flex-direction: column;
  gap: 14px;
  position: sticky;
  top: 12px;
  min-width: 0;
}

.hall-aside-card {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 14px;
}

.hall-tips {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 4px 16px 8px;
}

.hall-main {
  min-width: 0;
  min-height: 320px;
}

/* 卡片网格：桌面 3 列 / 平板 2 列 / 手机 1 列 */
.hall-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}

.hall-pagination {
  display: flex;
  justify-content: center;
  padding-top: 22px;
}

@media (max-width: 1200px) {
  .hall-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 1024px) {
  .hall-layout {
    grid-template-columns: 1fr;
  }

  .hall-aside {
    position: static;
  }

  .hall-aside-card {
    padding: 0;
    border: none;
    background: transparent;
  }
}

@media (max-width: 768px) {
  .hall-header {
    flex-direction: column;
    align-items: stretch;
  }

  .hall-head-actions {
    justify-content: flex-end;
  }

  .hall-title {
    font-size: 19px;
  }

  .hall-grid {
    grid-template-columns: 1fr;
    gap: 14px;
  }

  /* 提示条让位于内容，移动端保留横向分类条即可 */
  .hall-tips {
    display: none;
  }
}
</style>
