<template>
  <BaseChart :option="option" :height="height" :loading="loading" />
</template>

<script setup>
import { computed } from 'vue'
import BaseChart from '@/components/charts/BaseChart.vue'
import {
  AXIS_LABEL,
  AXIS_LINE,
  INBOUND_COLOR,
  LEGEND_TOP,
  OUTBOUND_COLOR,
  SPLIT_LINE,
  TOOLTIP_BASE
} from '@/components/charts/chartTheme'

// 期间出入库对比柱状图（粒度由时间范围决定：按日 / 按7日 / 按月）
const props = defineProps({
  series: { type: Object, default: null },
  height: { type: Number, default: 268 },
  loading: { type: Boolean, default: false }
})

const option = computed(() => {
  const series = props.series || {}
  return {
    tooltip: { ...TOOLTIP_BASE, trigger: 'axis', axisPointer: { type: 'shadow' } },
    legend: { ...LEGEND_TOP },
    grid: { left: 6, right: 6, top: 30, bottom: 0, containLabel: true },
    xAxis: {
      type: 'category',
      data: series.labels || [],
      axisTick: { show: false },
      axisLine: AXIS_LINE,
      axisLabel: { ...AXIS_LABEL, hideOverlap: true }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: SPLIT_LINE,
      axisLabel: AXIS_LABEL
    },
    series: [
      {
        name: '入库',
        type: 'bar',
        data: series.inbound || [],
        barMaxWidth: 16,
        itemStyle: { color: INBOUND_COLOR, borderRadius: [3, 3, 0, 0] }
      },
      {
        name: '领出',
        type: 'bar',
        data: series.outbound || [],
        barMaxWidth: 16,
        itemStyle: { color: OUTBOUND_COLOR, borderRadius: [3, 3, 0, 0] }
      }
    ]
  }
})
</script>
