<template>
  <ChartEmpty v-if="!labels.length" :loading="loading" :title="emptyTitle" :description="emptyDescription" />
  <BaseChart v-else :option="option" :height="height" :loading="loading" />
</template>

<script setup>
import { computed } from 'vue'
import BaseChart from './BaseChart.vue'
import ChartEmpty from './ChartEmpty.vue'
import { AXIS_LABEL, AXIS_LINE, LEGEND_TOP, SPLIT_LINE, TOOLTIP_BASE } from './chartTheme'

/**
 * 多序列纵向柱状（可选堆叠）：AI 调用趋势（分组）/ 在库实物结构（堆叠）
 * series: [{ name, data, color }]
 */
const props = defineProps({
  labels: { type: Array, default: () => [] },
  series: { type: Array, default: () => [] },
  stack: { type: Boolean, default: false },
  height: { type: Number, default: 244 },
  loading: { type: Boolean, default: false },
  emptyTitle: { type: String, default: '当前范围暂无数据' },
  emptyDescription: { type: String, default: '' }
})

const option = computed(() => ({
  tooltip: { ...TOOLTIP_BASE, trigger: 'axis' },
  legend: { ...LEGEND_TOP, show: props.series.length > 1 },
  grid: { left: 8, right: 10, top: props.series.length > 1 ? 32 : 18, bottom: 0, containLabel: true },
  xAxis: {
    type: 'category',
    data: props.labels,
    axisLabel: { ...AXIS_LABEL, hideOverlap: true },
    axisLine: AXIS_LINE,
    axisTick: { show: false }
  },
  yAxis: {
    type: 'value',
    minInterval: 1,
    axisLabel: AXIS_LABEL,
    splitLine: SPLIT_LINE
  },
  series: props.series.map((item) => ({
    name: item.name,
    type: 'bar',
    stack: props.stack ? 'total' : undefined,
    data: item.data.map((value) => Number(value || 0)),
    color: item.color,
    barMaxWidth: 22,
    itemStyle: props.stack ? undefined : { borderRadius: [3, 3, 0, 0] },
    emphasis: { focus: 'series' }
  }))
}))
</script>
