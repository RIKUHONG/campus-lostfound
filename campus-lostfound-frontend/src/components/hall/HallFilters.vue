<template>
  <div class="hall-filters">
    <!-- 桌面端：一行筛选条 -->
    <template v-if="!isMobile">
      <el-input
        v-model="draft.keyword"
        class="hf-search"
        :prefix-icon="Search"
        placeholder="搜索物品名称 / 颜色 / 特征"
        clearable
        maxlength="40"
        @keyup.enter="apply"
        @clear="apply"
      />
      <el-cascader
        v-model="draft.categoryId"
        class="hf-cascader"
        :options="categoryOptions"
        :props="cascaderProps"
        placeholder="全部分类"
        clearable
        @change="apply"
      />
      <el-cascader
        v-model="draft.locationId"
        class="hf-cascader"
        :options="locationOptions"
        :props="cascaderProps"
        placeholder="全部地点"
        clearable
        @change="apply"
      />
      <el-segmented v-model="draft.period" :options="periodOptions" @change="onPeriodChange" />
      <el-date-picker
        v-if="draft.period === 'custom'"
        ref="rangeRef"
        v-model="draft.dateRange"
        class="hf-range"
        type="daterange"
        range-separator="至"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        value-format="YYYY-MM-DD"
        :clearable="false"
        :disabled-date="disableFuture"
        @change="onDateChange"
      />
      <div class="hf-spacer" />
      <el-segmented v-model="draft.sort" :options="sortOptions" @change="apply" />
      <el-button v-if="activeCount > 0" text type="primary" size="small" :icon="RefreshLeft" @click="reset">
        重置
      </el-button>
    </template>

    <!-- 移动端：搜索框 + 筛选抽屉入口 -->
    <template v-else>
      <el-input
        v-model="draft.keyword"
        class="hf-search hf-search-mobile"
        :prefix-icon="Search"
        placeholder="搜索物品 / 特征"
        clearable
        @keyup.enter="apply"
        @clear="apply"
      />
      <el-badge :value="activeCount" :hidden="activeCount === 0" :offset="[-4, 4]">
        <el-button :icon="Operation" @click="openDrawer">筛选</el-button>
      </el-badge>

      <el-drawer
        v-model="drawerVisible"
        direction="btt"
        size="auto"
        class="hf-drawer"
        :with-header="true"
        title="筛选条件"
      >
        <div class="hf-drawer-body">
          <div class="hf-field">
            <div class="hf-label">分类</div>
            <el-cascader
              v-model="draft.categoryId"
              class="hf-field-control"
              :options="categoryOptions"
              :props="cascaderProps"
              placeholder="全部分类"
              clearable
            />
          </div>
          <div class="hf-field">
            <div class="hf-label">地点</div>
            <el-cascader
              v-model="draft.locationId"
              class="hf-field-control"
              :options="locationOptions"
              :props="cascaderProps"
              placeholder="全部地点"
              clearable
            />
          </div>
          <div class="hf-field">
            <div class="hf-label">时间段</div>
            <el-segmented v-model="draft.period" :options="periodOptions" @change="onPeriodChange" />
          </div>
          <div v-if="draft.period === 'custom'" class="hf-field">
            <div class="hf-label">日期范围</div>
            <el-date-picker
              ref="rangeRef"
              v-model="draft.dateRange"
              class="hf-field-control"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              value-format="YYYY-MM-DD"
              :clearable="false"
              :disabled-date="disableFuture"
              @change="onDateChange"
            />
          </div>
          <div class="hf-field">
            <div class="hf-label">排序</div>
            <el-segmented v-model="draft.sort" :options="sortOptions" @change="apply" />
          </div>
          <div class="hf-drawer-actions">
            <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
            <el-button type="primary" class="hf-drawer-submit" @click="applyFromDrawer">查看结果</el-button>
          </div>
        </div>
      </el-drawer>
    </template>
  </div>
</template>

<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { Search, Operation, RefreshLeft } from '@element-plus/icons-vue'
import { useIsMobile } from '@/composables/useResponsive'

const props = defineProps({
  filters: { type: Object, required: true },
  categoryOptions: { type: Array, default: () => [] },
  locationOptions: { type: Array, default: () => [] }
})

const emit = defineEmits(['change'])

const isMobile = useIsMobile()

const PERIOD_OPTIONS = [
  { label: '全部', value: 'all' },
  { label: '近3天', value: '3d' },
  { label: '近7天', value: '7d' },
  { label: '近30天', value: '30d' },
  { label: '自定义', value: 'custom' }
]
const SORT_OPTIONS = [
  { label: '最新', value: 'latest' },
  { label: '最热', value: 'hot' }
]
const periodOptions = PERIOD_OPTIONS
const sortOptions = SORT_OPTIONS

const cascaderProps = { value: 'id', label: 'name', children: 'children', emitPath: false, checkStrictly: true }

const draft = reactive({
  keyword: '',
  categoryId: null,
  locationId: null,
  period: 'all',
  dateRange: null,
  sort: 'latest'
})

const drawerVisible = ref(false)
const rangeRef = ref(null)

const activeCount = computed(() => {
  const f = props.filters
  let count = 0
  if (f.keyword) count++
  if (f.categoryId) count++
  if (f.locationId) count++
  if (f.period !== 'all') count++
  if (f.sort !== 'latest') count++
  return count
})

watch(
  () => props.filters,
  (next) => Object.assign(draft, JSON.parse(JSON.stringify(next))),
  { deep: true, immediate: true }
)

const syncDraft = () => Object.assign(draft, JSON.parse(JSON.stringify(props.filters)))

const apply = () => emit('change', JSON.parse(JSON.stringify(draft)))

const applyFromDrawer = () => {
  drawerVisible.value = false
  apply()
}

const openDrawer = () => {
  syncDraft()
  drawerVisible.value = true
}

// 选“自定义”时自动弹出日期面板，日期选定后再随提交生效（悬空的自定义等同全部）
const onPeriodChange = (value) => {
  if (value === 'custom') {
    nextTick(() => rangeRef.value?.focus())
    return
  }
  draft.dateRange = null
  if (!drawerVisible.value) apply()
}

const onDateChange = () => {
  if (drawerVisible.value) applyFromDrawer()
  else apply()
}

const reset = () => {
  draft.keyword = ''
  draft.categoryId = null
  draft.locationId = null
  draft.period = 'all'
  draft.dateRange = null
  draft.sort = 'latest'
  apply()
}

const disableFuture = (date) => date.getTime() > Date.now()
</script>

<style scoped>
.hall-filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding: 12px 14px;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  margin-bottom: 16px;
}

.hf-search {
  width: 260px;
}

.hf-search-mobile {
  flex: 1;
  width: auto;
}

.hf-cascader {
  width: 168px;
}

.hf-range {
  width: 240px;
}

.hf-spacer {
  flex: 1;
}

/* 移动端筛选抽屉 */
.hf-drawer-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 4px 2px 8px;
}

.hf-field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.hf-label {
  font-size: 13px;
  color: var(--lf-text-secondary);
}

.hf-field-control {
  width: 100%;
}

.hf-drawer-actions {
  display: flex;
  gap: 12px;
  padding-top: 4px;
}

.hf-drawer-submit {
  flex: 1;
}

@media (max-width: 768px) {
  .hall-filters {
    padding: 10px 12px;
  }
}
</style>
