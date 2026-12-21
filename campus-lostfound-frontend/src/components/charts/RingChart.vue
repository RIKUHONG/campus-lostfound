<template>
  <div class="ring-chart">
    <template v-if="hasData">
      <BaseChart
        :option="option"
        :height="height"
        :loading="loading"
        class="ring-chart-main"
        @chart-click="onClick"
      />
      <div class="ring-chart-legend">
        <div
          v-for="(item, index) in slices"
          :key="item.name"
          class="ring-legend-row"
          :class="{ 'is-clickable': !!item.id }"
          @click="item.id && onSelect(item)"
      >
          <span class="ring-legend-dot" :style="{ background: palette[index % palette.length] }" />
          <span class="ring-legend-name" :title="item.name">{{ item.name }}</span>
          <span class="ring-legend-value">{{ item.value }}</span>
          <span class="ring-legend-percent text-muted">{{ percentOf(item.value) }}%</span>
        </div>
      </div>
    </template>
    <ChartEmpty v-else :loading="loading" :title="emptyTitle" :description="emptyDescription" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import BaseChart from './BaseChart.vue'
import ChartEmpty from './ChartEmpty.vue'
import { BLUE_SCALE, TOOLTIP_BASE } from './chartTheme'

/**
 * 环形占比图（分类分布等）：环 + 右侧图例明细双栏
 * slices: [{ id, name, value }]，id 非空的扇区/图例行可点击（下钻）
 */
const props = defineProps({
  slices: { type: Array, default: () => [] },
  height: { type: Number, default: 236 },
  loading: { type: Boolean, default: false },
  centerTitle: { type: String, default: '总计' },
  emptyTitle: { type: String, default: '当前范围暂无数据' },
  emptyDescription: { type: String, default: '' }
})

const emit = defineEmits(['select'])

const palette = BLUE_SCALE

const hasData = computed(() => (props.slices || []).some((item) => Number(item.value || 0) > 0))
const total = computed(() => props.slices.reduce((sum, item) => sum + Number(item.value || 0), 0))

const percentOf = (value) => (total.value > 0 ? Math.round((Number(value) / total.value) * 100) : 0)

const onClick = (params) => {
  const slice = props.slices.find((item) => item.name === params.name)
  if (slice?.id) emit('select', slice)
}

const onSelect = (slice) => emit('select', slice)

const option = computed(() => ({
  tooltip: { ...TOOLTIP_BASE, trigger: 'item', formatter: '{b}：{c}（{d}%）' },
  title: {
    text: String(total.value),
    subtext: props.centerTitle,
    left: 'center',
    top: '34%',
    itemGap: 2,
    textStyle: { fontSize: 22, fontWeight: 600, color: '#1f2329' },
    subtextStyle: { fontSize: 11.5, color: 'rgba(31, 35, 41, 0.55)' }
  },
  series: [
    {
      type: 'pie',
      radius: ['58%', '80%'],
      center: ['50%', '50%'],
      label: { show: false },
      labelLine: { show: false },
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      data: (props.slices || []).map((item, index) => ({
        name: item.name,
        value: Number(item.value || 0),
        itemStyle: { color: palette[index % palette.length] },
        cursor: item.id ? 'pointer' : 'default'
      }))
    }
  ]
}))
</script>

<style scoped>
.ring-chart {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 100px;
}

.ring-chart-main {
  flex: 1 1 56%;
  min-width: 0;
}

.ring-chart-legend {
  flex: 1 1 44%;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.ring-legend-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 5px 6px;
  border-radius: var(--lf-radius);
  font-size: 12.5px;
  transition: background-color var(--lf-transition);
}

.ring-legend-row.is-clickable {
  cursor: pointer;
}

.ring-legend-row.is-clickable:hover {
  background: var(--lf-bg-soft);
}

.ring-legend-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}

.ring-legend-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--lf-text-secondary);
}

.ring-legend-value {
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.ring-legend-percent {
  font-size: 11.5px;
  width: 34px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

@media (max-width: 768px) {
  .ring-chart {
    flex-direction: column;
    align-items: stretch;
  }

  .ring-chart-main {
    flex: none;
  }
}
</style>
