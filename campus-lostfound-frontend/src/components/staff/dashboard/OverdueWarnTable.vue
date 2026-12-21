<template>
  <div class="ow-wrap">
    <template v-if="hasRows">
      <el-table v-loading="loading" :data="rows" class="ow-table" @row-click="emitRow">
        <el-table-column label="台账编号" min-width="150">
          <template #default="{ row }">
            <div class="ow-no-cell">
              <span class="ow-no">{{ row.depotNo }}</span>
              <span class="ow-no-sub text-muted">{{ shortDate(row.inboundTime) }} 入库</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="物品" min-width="170">
          <template #default="{ row }">
            <div class="ow-item-cell">
              <el-image
                :src="formatImageUrl(row.coverImage)"
                fit="cover"
                class="ow-thumb"
                :preview-src-list="row.coverImage ? [formatImageUrl(row.coverImage)] : []"
                preview-teleported
                hide-on-click-modal
                @click.stop
              >
                <template #error>
                  <div class="ow-thumb ow-thumb-fallback"><el-icon><Picture /></el-icon></div>
                </template>
              </el-image>
              <div class="ow-item-info">
                <span class="ow-item-name">{{ row.itemName }}</span>
                <span class="ow-item-sub text-muted">{{ row.categoryName || '未分类' }}</span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="保管位置" min-width="96">
          <template #default="{ row }">
            <span class="ow-loc">{{ row.storageLocation }}</span>
          </template>
        </el-table-column>

        <el-table-column label="剩余保管期" min-width="128">
          <template #default="{ row }">
            <div class="ow-countdown" :class="toneOf(row)">
              <span class="ow-days">{{ daysText(row) }}</span>
              <div class="ow-track">
                <div class="ow-bar" :class="toneOf(row)" :style="{ width: barWidth(row) + '%' }" />
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="认领情况" min-width="118">
          <template #default="{ row }">
            <div v-if="row.outboundable" class="ow-plain">
              <span class="chip chip-primary">可领出</span>
              <span class="ow-plain-sub text-muted">
                {{ row.claimNo }}{{ row.claimantName ? ' · ' + row.claimantName : '' }}
              </span>
            </div>
            <span v-else class="text-muted">待认领</span>
          </template>
        </el-table-column>

        <el-table-column width="40" align="center">
          <template #default>
            <el-icon class="ow-arrow"><Right /></el-icon>
          </template>
        </el-table-column>
      </el-table>
      <p class="ow-foot text-muted">按剩余保管天数升序 · 点击行定位台账</p>
    </template>

    <div v-else class="ow-empty">
      <el-icon class="ow-empty-icon"><CircleCheck /></el-icon>
      <p class="ow-empty-title">{{ loading ? '数据加载中…' : '暂无逾期预警' }}</p>
      <p class="text-muted">在库物品保管天数均充裕，剩余 ≤ 预警线时将在此按紧急程度排序</p>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Picture, Right, CircleCheck } from '@element-plus/icons-vue'
import { formatImageUrl } from '@/utils/url'

// 逾期预警列表（在库剩余保管天数 ≤ 预警线，后端已按剩余天数升序返回）
const props = defineProps({
  rows: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['goto'])

const hasRows = computed(() => (props.rows || []).length > 0)

const shortDate = (value) => (value ? String(value).replace('T', ' ').slice(5, 16) : '')

const toneOf = (row) => (Number(row.remainingDays) <= 0 ? 'is-due' : 'is-warn')

const daysText = (row) => {
  const days = Number(row.remainingDays)
  return days > 0 ? `剩 ${days} 天` : '已到期'
}

// 剩余天数相对预警线的占比（≤ 预警线才出现在此列表，满条即已到期）
const barWidth = (row) => {
  const days = Number(row.remainingDays)
  if (days <= 0) return 100
  return Math.max(10, Math.min(100, Math.round((days / 7) * 100)))
}

const emitRow = (row) => emit('goto', row)
</script>

<style scoped>
.ow-wrap {
  min-height: 120px;
}

.ow-table {
  --el-table-border-color: var(--lf-border-light);
}

.ow-table :deep(.el-table__row) {
  cursor: pointer;
}

.ow-table :deep(th.el-table__cell) {
  font-size: 12px;
  color: var(--lf-text-secondary);
  font-weight: 600;
  background: var(--lf-bg-soft);
}

.ow-table :deep(.el-table .el-table__cell) {
  padding: 8px 0;
}

.ow-no-cell {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.ow-no {
  font-family: 'SF Mono', Consolas, monospace;
  font-size: 12px;
  letter-spacing: 0.3px;
}

.ow-no-sub {
  font-size: 11.5px;
}

.ow-item-cell {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}

.ow-thumb {
  width: 38px;
  height: 38px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
}

.ow-thumb-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
  font-size: 14px;
  background: var(--lf-bg-soft);
}

.ow-item-info {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.ow-item-name {
  font-size: 13px;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ow-item-sub {
  font-size: 11.5px;
}

.ow-loc {
  font-family: 'SF Mono', Consolas, monospace;
  font-size: 12.5px;
}

.ow-countdown {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 96px;
}

.ow-days {
  font-size: 12px;
  color: #b45309;
  font-variant-numeric: tabular-nums;
}

.ow-countdown.is-due .ow-days {
  color: #c0402f;
}

.ow-track {
  height: 3px;
  border-radius: 2px;
  background: var(--lf-border-light);
  overflow: hidden;
}

.ow-bar {
  height: 100%;
  border-radius: 2px;
  background: rgba(180, 83, 9, 0.45);
  transition: width 200ms ease-out;
}

.ow-bar.is-due {
  background: rgba(192, 64, 47, 0.5);
}

.ow-plain {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
}

.ow-plain-sub {
  font-size: 11.5px;
}

.ow-arrow {
  font-size: 13px;
  color: var(--lf-text-muted);
  opacity: 0.45;
  transition: opacity var(--lf-transition), transform var(--lf-transition);
}

.ow-table :deep(.el-table__row:hover) .ow-arrow {
  opacity: 1;
  transform: translateX(2px);
  color: var(--lf-primary);
}

.ow-foot {
  font-size: 11.5px;
  padding-top: 10px;
}

.ow-empty {
  text-align: center;
  padding: 32px 16px;
}

.ow-empty-icon {
  font-size: 30px;
  color: rgba(37, 99, 235, 0.28);
  margin-bottom: 8px;
}

.ow-empty-title {
  font-size: 13px;
  color: var(--lf-text-secondary);
  margin-bottom: 4px;
}

.ow-empty p {
  font-size: 12px;
}
</style>
