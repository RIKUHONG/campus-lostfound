<template>
  <div class="audit-queue">
    <div class="queue-tabs">
      <button
        v-for="tab in TABS"
        :key="tab.key"
        type="button"
        class="queue-tab"
        :class="{ 'is-active': type === tab.key }"
        @click="switchType(tab.key)"
      >
        {{ tab.label }}
        <em class="queue-tab__badge" :class="{ 'is-zero': !pendingCount(tab.key) }">{{ pendingCount(tab.key) }}</em>
      </button>
      <el-tooltip content="刷新待审队列" placement="top">
        <el-icon class="queue-refresh" :class="{ 'is-loading': loading }" @click="reload()"><Refresh /></el-icon>
      </el-tooltip>
    </div>

    <div v-loading="loading" class="queue-body">
      <div v-if="!loading && !rows.length" class="queue-empty">
        <el-icon class="queue-empty__icon"><CircleCheck /></el-icon>
        <p class="text-muted">{{ type === 'found' ? '招领队列已清空' : '寻物队列已清空' }}</p>
        <p class="text-muted queue-empty__sub">新提交的信息将按时间顺序进入队列</p>
      </div>

      <button
        v-for="item in rows"
        :key="item.id"
        type="button"
        class="queue-item"
        :class="{ 'is-active': item.id === selectedId }"
        @click="select(item)"
      >
        <el-image
          :src="formatImageUrl(item.coverImage)"
          fit="cover"
          class="queue-item__cover"
          :preview-src-list="item.coverImage ? [formatImageUrl(item.coverImage)] : []"
          preview-teleported
          @click.stop
        >
          <template #error>
            <div class="queue-item__cover queue-item__cover--fallback">
              <el-icon><Picture /></el-icon>
            </div>
          </template>
        </el-image>

        <span class="queue-item__main">
          <span class="queue-item__title-line">
            <span class="queue-item__title">{{ item.title }}</span>
            <span v-if="item.sensitiveHits?.length" class="queue-item__flag" title="描述命中违禁词">!</span>
          </span>
          <span class="queue-item__meta">
            <span class="queue-item__cat">{{ item.categoryName || '未分类' }}</span>
            <span v-if="item.source === 'staff'" class="queue-item__staff">招领处</span>
            <span v-else-if="item.sensitive" class="queue-item__staff">证件</span>
          </span>
          <span class="queue-item__time text-muted">{{ shortTime(item.createTime) }} 提交</span>
        </span>
      </button>

      <div v-if="total > pageSize" class="queue-pagination">
        <el-pagination
          v-model:current-page="pageNum"
          :page-size="pageSize"
          :total="total"
          layout="prev, pager, next"
          small
          @current-change="load"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { Refresh, Picture, CircleCheck } from '@element-plus/icons-vue'
import { getAuditPageApi } from '@/api/audit'
import { formatImageUrl } from '@/utils/url'

/**
 * 待审核队列（左侧列）：招领/寻物双队列 + 实时角标计数，先进先出
 * 审核动作后由父组件调用 reload() 并自动衔接下一条
 */
const props = defineProps({
  counts: { type: Object, default: () => ({ found: {}, lost: {} }) }
})

const emit = defineEmits(['select'])

const TABS = [
  { key: 'found', label: '招领待审' },
  { key: 'lost', label: '寻物待审' }
]

const type = ref('found')
const rows = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 8
const loading = ref(false)
const selectedId = ref(null)

const pendingCount = (key) => props.counts?.[key]?.[0] || 0
const shortTime = (value) => (value ? String(value).slice(5, 16) : '')

const load = async () => {
  loading.value = true
  try {
    const res = await getAuditPageApi(type.value, { status: 0, pageNum: pageNum.value, pageSize })
    if (res.success) {
      rows.value = res.data?.records || []
      total.value = Number(res.data?.total || 0)
      pickDefault()
    }
  } finally {
    loading.value = false
  }
}

// 选中态衔接：当前选中不在新列表时取首条（审核流不间断）
const pickDefault = () => {
  if (rows.value.some((row) => row.id === selectedId.value)) return
  const first = rows.value[0]
  selectedId.value = first ? first.id : null
  emit('select', first || null)
}

const select = (item) => {
  selectedId.value = item.id
  emit('select', item)
}

const switchType = (key) => {
  if (type.value === key) return
  type.value = key
  pageNum.value = 1
  selectedId.value = null
  emit('select', null)
  load()
}

const reload = () => {
  if (pageNum.value > 1 && total.value % pageSize === 1 && total.value > 0) {
    pageNum.value -= 1
  }
  load()
}

defineExpose({ reload, currentType: type })

load()
</script>

<style scoped>
.audit-queue {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.queue-tabs {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 10px 12px 8px;
  border-bottom: 1px solid var(--lf-border-light);
}

.queue-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  border-radius: var(--lf-radius);
  padding: 5px 10px;
  font-size: 13px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.queue-tab:hover {
  color: var(--lf-primary);
}

.queue-tab.is-active {
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
  font-weight: 600;
}

.queue-tab__badge {
  font-style: normal;
  font-size: 11.5px;
  line-height: 16px;
  min-width: 18px;
  text-align: center;
  border-radius: 999px;
  padding: 0 5px;
  color: #b45309;
  background: rgba(180, 83, 9, 0.1);
  font-weight: 600;
}

.queue-tab__badge.is-zero {
  color: var(--lf-text-muted);
  background: rgba(31, 35, 41, 0.06);
  font-weight: 400;
}

.queue-refresh {
  margin-left: auto;
  font-size: 15px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: color var(--lf-transition);
}

.queue-refresh:hover {
  color: var(--lf-primary);
}

.queue-refresh.is-loading {
  animation: queue-spin 0.9s linear infinite;
}

@keyframes queue-spin {
  to {
    transform: rotate(360deg);
  }
}

.queue-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 6px 8px 10px;
}

.queue-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 60px 16px;
  text-align: center;
}

.queue-empty__icon {
  font-size: 38px;
  color: rgba(37, 99, 235, 0.32);
  margin-bottom: 4px;
}

.queue-empty p {
  font-size: 13px;
}

.queue-empty__sub {
  font-size: 12px;
}

.queue-item {
  display: flex;
  gap: 10px;
  width: 100%;
  text-align: left;
  border: none;
  border-left: 2px solid transparent;
  border-radius: var(--lf-radius);
  background: transparent;
  padding: 10px;
  cursor: pointer;
  transition: background-color var(--lf-transition);
}

.queue-item:hover {
  background: var(--lf-bg-soft);
}

.queue-item.is-active {
  background: var(--lf-primary-bg);
  border-left-color: var(--lf-primary);
}

.queue-item__cover {
  width: 44px;
  height: 44px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
}

.queue-item__cover--fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
  background: var(--lf-bg-soft);
}

.queue-item__main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.queue-item__title-line {
  display: flex;
  align-items: center;
  gap: 6px;
}

.queue-item__title {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.queue-item.is-active .queue-item__title {
  color: var(--lf-primary);
}

.queue-item__flag {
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

.queue-item__meta {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
}

.queue-item__cat {
  color: var(--lf-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.queue-item__staff {
  flex-shrink: 0;
  border: 1px solid rgba(37, 99, 235, 0.3);
  color: var(--lf-primary);
  border-radius: 999px;
  padding: 0 7px;
  font-size: 11px;
  line-height: 17px;
}

.queue-item__time {
  font-size: 11.5px;
}

.queue-pagination {
  display: flex;
  justify-content: center;
  padding-top: 8px;
}
</style>
