<template>
  <div v-if="!values.length" class="mini-empty text-muted">{{ loading ? '加载中…' : '暂无样本' }}</div>
  <BaseChart v-else :option="option" :height="height" />
</template>

<script setup>
import { computed } from 'vue'
import BaseChart from './BaseChart.vue'
import { TOOLTIP_BASE } from './chartTheme'

/**
 * 迷你趋势线（sparkline）：指标旁的 7 日走势快照，无坐标轴占位
 */
const props = defineProps({
  labels: { type: Array, default: () => [] },
  values: { type: Array, default: () => [] },
  height: { type: Number, default: 56 },
  color: { type: String, default: '#2563eb' },
  unit: { type: String, default: '' },
  loading: { type: Boolean, default: false }
})

const option = computed(() => ({
  tooltip: {
    ...TOOLTIP_BASE,
    trigger: 'axis',
    formatter: (params) => {
      const point = params?.[0]
      return point ? `${point.name}<br/>${point.value}${props.unit}` : ''
    }
  },
  grid: { left: 0, right: 0, top: 8, bottom: 0 },
  xAxis: {
    type: 'category',
    boundaryGap: false,
    show: false,
    data: props.labels
  },
  yAxis: { type: 'value', show: false },
  series: [
    {
      type: 'line',
      data: props.values.map((value) => Number(value || 0)),
      color: props.color,
      smooth: 0.35,
      symbol: 'circle',
      symbolSize: 5,
      showSymbol: false,
      lineStyle: { width: 1.6 },
      areaStyle: { color: 'rgba(37, 99, 235, 0.07)' },
      emphasis: { focus: 'series' }
    }
  ]
}))
</script>

<style scoped>
.mini-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  min-height: 56px;
}
</style>
