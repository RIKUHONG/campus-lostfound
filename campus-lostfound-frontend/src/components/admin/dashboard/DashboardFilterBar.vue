<template>
  <div class="dfb-bar">
    <div class="dfb-range">
      <button
        v-for="item in RANGES"
        :key="item.value"
        type="button"
        class="dfb-range-btn"
        :class="{ 'is-active': range === item.value }"
        @click="emit('update:range', item.value); emit('change')"
      >
        {{ item.label }}
      </button>
    </div>

    <el-cascader
      :model-value="categoryId"
      :options="categoryOptions"
      :props="cascaderProps"
      placeholder="物品分类"
      clearable
      class="dfb-cascader"
      @update:model-value="onDictChange('update:categoryId', $event)"
    />

    <el-cascader
      :model-value="locationId"
      :options="locationOptions"
      :props="cascaderProps"
      placeholder="所在校区"
      clearable
      class="dfb-cascader"
      @update:model-value="onDictChange('update:locationId', $event)"
    />

    <el-button
      v-if="categoryId || locationId"
      text
      :icon="RefreshLeft"
      class="dfb-reset"
      @click="clearDict"
    >
      清除筛选
    </el-button>

    <div class="dfb-spacer" />

    <el-dropdown trigger="click" @command="onExport">
      <el-button :loading="exporting" :icon="Download">月度报表</el-button>
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item command="3">近 3 个月</el-dropdown-item>
          <el-dropdown-item command="6">近 6 个月</el-dropdown-item>
          <el-dropdown-item command="12">近 12 个月</el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>

    <el-button text :icon="Refresh" :loading="loading" @click="emit('refresh')">刷新</el-button>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { Download, Refresh, RefreshLeft } from '@element-plus/icons-vue'
import { getCategoryTreeApi, getLocationTreeApi } from '@/api/dict'

// 看板筛选条：时间范围 + 分类 + 地点（可组合）+ 月度报表导出，全部图表联动
const props = defineProps({
  range: { type: String, default: '30d' },
  categoryId: { type: Number, default: null },
  locationId: { type: Number, default: null },
  loading: { type: Boolean, default: false },
  exporting: { type: Boolean, default: false }
})

const emit = defineEmits([
  'update:range',
  'update:categoryId',
  'update:locationId',
  'change',
  'export',
  'refresh'
])

const RANGES = [
  { label: '近30天', value: '30d' },
  { label: '近3月', value: 'quarter' },
  { label: '近半年', value: 'half' }
]

const cascaderProps = { checkStrictly: true, emitPath: false }
const categoryOptions = ref([])
const locationOptions = ref([])

const buildOptions = (nodes) =>
  (nodes || []).map((node) => ({
    value: node.id,
    label: node.name,
    children: node.children?.length ? buildOptions(node.children) : undefined
  }))

const onDictChange = (event, value) => {
  emit(event, value ?? null)
  emit('change')
}

const clearDict = () => {
  emit('update:categoryId', null)
  emit('update:locationId', null)
  emit('change')
}

const onExport = (months) => emit('export', Number(months))

onMounted(async () => {
  const [categoryRes, locationRes] = await Promise.all([getCategoryTreeApi(), getLocationTreeApi()])
  if (categoryRes.success) categoryOptions.value = buildOptions(categoryRes.data)
  if (locationRes.success) locationOptions.value = buildOptions(locationRes.data)
})
</script>

<style scoped>
.dfb-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 16px;
}

.dfb-range {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 3px;
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  flex-shrink: 0;
}

.dfb-range-btn {
  border: none;
  background: transparent;
  border-radius: 999px;
  padding: 3px 13px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.dfb-range-btn:hover {
  color: var(--lf-primary);
}

.dfb-range-btn.is-active {
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
}

.dfb-cascader {
  width: 176px;
}

.dfb-cascader :deep(.el-input__wrapper) {
  border-radius: 999px;
}

.dfb-reset {
  margin-left: -4px;
}

.dfb-spacer {
  flex: 1;
}

@media (max-width: 768px) {
  .dfb-bar {
    gap: 8px;
  }

  .dfb-range {
    width: 100%;
    justify-content: space-between;
  }

  .dfb-range-btn {
    flex: 1;
    text-align: center;
    padding: 3px 4px;
  }

  .dfb-cascader {
    flex: 1;
    min-width: 0;
  }

  .dfb-spacer {
    display: none;
  }
}
</style>
