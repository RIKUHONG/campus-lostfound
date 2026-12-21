<template>
  <ChartEmpty v-if="isEmpty" :loading="loading" title="当前范围暂无发布记录" description="审核通过的信息将按日汇入趋势" />
  <BaseChart v-else :option="option" :height="height" :loading="loading" />
</template>

<script setup>
import { computed } from 'vue'
import BaseChart from './BaseChart.vue'
import ChartEmpty from './ChartEmpty.vue'
import { AXIS_LABEL, AXIS_LINE, LEGEND_TOP, SPLIT_LINE, TOOLTIP_BASE } from './chartTheme'

/**
 * 多序列趋势折线（发布趋势 / 调用趋势等时间序列）
 * series: [{ name, data, color }]；area 开启低透明度同色面积（纯色填充，非渐变）
 */
const props = defineProps({
  labels: { type: Array, default: () => [] },
  series: { type: Array, default: () => [] },
  height: { type: Number, default: 268 },
  loading: { type: Boolean, default: false },
  area: { type: Boolean, default: false }
})

const isEmpty = computed(() =>
  !props.labels.length || !(props.series || []).some((item) =>
    (item.data || []).some((value) => Number(value || 0) > 0)
  )
)

const withAlpha = (color, alpha) => {
  if (!color?.startsWith('#') || color.length !== 7) return color
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(color.slice(i, i + 2), 16))
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

const option = computed(() => ({
  tooltip: { ...TOOLTIP_BASE, trigger: 'axis' },
  legend: { ...LEGEND_TOP, show: props.series.length > 1 },
  grid: { left: 8, right: 14, top: props.series.length > 1 ? 32 : 18, bottom: 0, containLabel: true },
  xAxis: {
    type: 'category',
    boundaryGap: false,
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
    type: 'line',
    data: item.data.map((value) => Number(value || 0)),
    color: item.color,
    smooth: 0.3,
    symbol: 'circle',
    symbolSize: 6,
    showSymbol: false,
    lineStyle: { width: 2 },
    emphasis: { focus: 'series' },
    areaStyle: props.area ? { color: withAlpha(item.color, 0.07) } : undefined
  }))
}))
</script>
