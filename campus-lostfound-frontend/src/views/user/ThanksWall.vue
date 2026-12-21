<template>
  <div class="thanks-wall">
    <!-- 页头 -->
    <header class="tw-header">
      <div class="tw-header-main">
        <div class="tw-title-row">
          <el-icon class="tw-title-icon"><Present /></el-icon>
          <h1 class="tw-title">感谢墙</h1>
        </div>
        <p class="tw-subtitle text-muted">
          每一次双确认归还的背后，都是一次拾金不昧的相遇；这里收藏失主与拾获方互致的谢意
        </p>
      </div>
      <div class="tw-header-actions">
        <el-button v-if="userStore.isLoggedIn" :icon="Stamp" @click="router.push('/claim')">
          去认领中心
        </el-button>
      </div>
    </header>

    <!-- 次级指标行（文本呈现，不占卡片空间） -->
    <div class="tw-metrics">
      <span class="tw-metric">累计感谢 <b>{{ stats.totalCount }}</b> 条</span>
      <span class="tw-metric-sep" />
      <span class="tw-metric">平均星级 <b>{{ stats.avgRating ?? '—' }}</b></span>
      <span class="tw-metric-sep" />
      <span class="tw-metric">精选 <b>{{ stats.featuredCount }}</b> 条</span>
      <span class="tw-metric-hint text-muted">归还完成后双方可互评一次，优质感谢由平台精选展示</span>
    </div>

    <!-- 视图切换 -->
    <div class="tw-toolbar">
      <el-segmented v-model="tab" :options="tabOptions" />
      <span class="tw-toolbar-note text-muted">
        {{ tabNote }}
      </span>
    </div>

    <!-- 时间流（双栏瀑布，精选条目仅淡色角标标识） -->
    <ListSkeleton v-if="loading && !rows.length" variant="row" :count="4" />
    <EmptyState
      v-else-if="!rows.length"
      :icon="Present"
      :title="emptyTitle"
      :description="emptyDesc"
    />
    <template v-else>
      <div class="tw-wall">
        <div v-for="item in rows" :id="`thanks-${item.id}`" :key="item.id" :class="{ 'tw-selected': Number(item.id) === selectedId }">
          <span v-if="Number(item.id) === selectedId" class="text-muted">从首页选中的感谢</span>
          <ThanksWallCard :thanks="item" />
        </div>
      </div>
      <div v-if="rows.length < total" class="tw-more">
        <el-button text :loading="loading" @click="load(true)">
          加载更多（{{ rows.length }}/{{ total }}）
        </el-button>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { Present, Stamp } from '@element-plus/icons-vue'
import ThanksWallCard from '@/components/thanks/ThanksWallCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import { getThanksMineApi, getThanksWallApi } from '@/api/thanks'
import { useUserStore } from '@/stores/user'

/**
 * 感谢墙：时间流双栏瀑布（全部/精选），登录后可切换"我发出的/我收到的"；
 * 统计以次级文本呈现；移动端单列
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const PAGE_SIZE = 12

const WALL_TABS = [
  { label: '全部', value: 'all' },
  { label: '精选', value: 'featured' }
]
const MINE_TABS = [
  { label: '我发出的', value: 'sent' },
  { label: '我收到的', value: 'received' }
]

const tab = ref('all')
const rows = ref([])
const total = ref(0)
const pageNum = ref(1)
const loading = ref(false)
const selectedId = ref(null)
let focusHandled = false
const stats = ref({ totalCount: 0, avgRating: null, featuredCount: 0 })

const tabOptions = computed(() =>
  userStore.isLoggedIn ? [...WALL_TABS, ...MINE_TABS] : WALL_TABS
)

const isWallTab = computed(() => tab.value === 'all' || tab.value === 'featured')

const tabNote = computed(() => {
  if (tab.value === 'featured') return '平台运营精选的真挚感谢'
  if (tab.value === 'sent') return '你送出的每一份感谢'
  if (tab.value === 'received') return '因你拾金不昧而收获的谢意'
  return '按时间倒序，最新感谢在前'
})

const emptyTitle = computed(() =>
  tab.value === 'featured' ? '精选暂未开放' : tab.value === 'sent'
    ? '还没有送出过感谢' : tab.value === 'received' ? '还没有收到感谢' : '感谢墙暂无内容'
)

const emptyDesc = computed(() =>
  tab.value === 'sent'
    ? '在认领中心完成归还双确认后，可对拾获方送出感谢评价'
    : tab.value === 'received'
      ? '你拾获的物品被认领归还后，失主的感谢会出现在这里'
      : '完成认领归还后送出的感谢，将按时间流展示在这里'
)

const fetchRows = async () => {
  if (isWallTab.value) {
    const res = await getThanksWallApi({
      pageNum: pageNum.value,
      pageSize: PAGE_SIZE,
      featuredOnly: tab.value === 'featured' || undefined
    })
    if (res.success && res.data?.page) {
      stats.value = {
        totalCount: Number(res.data.totalCount || 0),
        avgRating: res.data.avgRating,
        featuredCount: Number(res.data.featuredCount || 0)
      }
      total.value = Number(res.data.page.total || 0)
      return res.data.page.records || []
    }
    return []
  }
  const res = await getThanksMineApi({
    direction: tab.value,
    pageNum: pageNum.value,
    pageSize: PAGE_SIZE
  })
  if (res.success && res.data) {
    total.value = Number(res.data.total || 0)
    return res.data.records || []
  }
  return []
}

const load = async (append = false) => {
  loading.value = true
  if (!append) pageNum.value = 1
  try {
    const next = await fetchRows()
    rows.value = append ? rows.value.concat(next) : next
    const target = Number(route.query.thanksId)
    if (!append && !focusHandled && Number.isInteger(target) && target > 0 && isWallTab.value) {
      focusHandled = true
      while (!rows.value.some(item => Number(item.id) === target) && pageNum.value < Math.ceil(total.value / PAGE_SIZE)) {
        pageNum.value += 1
        const more = await fetchRows()
        if (!more.length) break
        rows.value.push(...more)
      }
      if (rows.value.some(item => Number(item.id) === target)) {
        selectedId.value = target
        await nextTick()
        document.getElementById(`thanks-${target}`)?.scrollIntoView({ block: 'center', behavior: 'smooth' })
      } else {
        ElMessage.info('这条感谢暂不可见，可能已被隐藏')
      }
    }
  } finally {
    loading.value = false
  }
}

watch(tab, () => {
  rows.value = []
  load()
})

onMounted(() => {
  const queryTab = String(route.query.tab || '')
  if (tabOptions.value.some((option) => option.value === queryTab)) {
    tab.value = queryTab
  } else {
    load()
  }
})
</script>

<style scoped>
.thanks-wall {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.tw-selected {
  outline: 2px solid var(--lf-primary);
  outline-offset: 4px;
  border-radius: var(--lf-radius);
  scroll-margin-top: 80px;
}

/* ---------- 页头 ---------- */

.tw-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.tw-title-row {
  display: flex;
  align-items: center;
  gap: 9px;
}

.tw-title-icon {
  font-size: 24px;
  color: #b45309;
}

.tw-title {
  font-size: 22px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0;
}

.tw-subtitle {
  font-size: 13px;
  margin: 6px 0 0;
  max-width: 620px;
}

/* ---------- 指标行 ---------- */

.tw-metrics {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
}

.tw-metric b {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 2px;
}

.tw-metric-sep {
  width: 1px;
  height: 12px;
  background: var(--lf-border);
}

.tw-metric-hint {
  font-size: 12px;
}

/* ---------- 工具行 ---------- */

.tw-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.tw-toolbar-note {
  font-size: 12px;
}

/* ---------- 时间流瀑布 ---------- */

.tw-wall {
  columns: 2;
  column-gap: 14px;
}

.tw-more {
  display: flex;
  justify-content: center;
  padding: 6px 0 2px;
}

/* ---------- 响应式 ---------- */

@media (max-width: 768px) {
  .tw-wall {
    columns: 1;
  }

  .tw-toolbar {
    align-items: stretch;
    flex-direction: column;
    gap: 8px;
  }

  .tw-metrics {
    gap: 8px;
  }

  .tw-metric-hint {
    width: 100%;
  }
}
</style>
