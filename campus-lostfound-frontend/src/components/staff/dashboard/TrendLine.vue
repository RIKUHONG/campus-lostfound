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

// 近 6 个月出入库趋势折线（固定窗口，与时间范围筛选互补的长期走势）
const props = defineProps({
  series: { type: Object, default: null },
  height: { type: Number, default: 236 },
  loading: { type: Boolean, default: false }
})

const option = computed(() => {
  const series = props.series || {}
  return {
    tooltip: { ...TOOLTIP_BASE, trigger: 'axis' },
    legend: { ...LEGEND_TOP },
    grid: { left: 6, right: 10, top: 30, bottom: 0, containLabel: true },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: series.labels || [],
      axisTick: { show: false },
      axisLine: AXIS_LINE,
      axisLabel: AXIS_LABEL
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
        type: 'line',
        smooth: 0.25,
        symbol: 'circle',
        symbolSize: 5,
        data: series.inbound || [],
        lineStyle: { width: 2, color: INBOUND_COLOR },
        itemStyle: { color: INBOUND_COLOR, borderColor: '#fff', borderWidth: 1 },
        areaStyle: { color: 'rgba(37, 99, 235, 0.07)' }
      },
      {
        name: '领出',
        type: 'line',
        smooth: 0.25,
        symbol: 'circle',
        symbolSize: 4,
        data: series.outbound || [],
        lineStyle: { width: 1.8, color: OUTBOUND_COLOR },
        itemStyle: { color: OUTBOUND_COLOR, borderColor: '#fff', borderWidth: 1 },
        areaStyle: { color: 'rgba(157, 184, 242, 0.08)' }
      }
    ]
  }
})
</script>
