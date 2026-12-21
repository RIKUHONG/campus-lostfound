<template>
  <div ref="chartRef" class="radar-chart" :style="{ height: height + 'px' }" />
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { RadarChart } from 'echarts/charts'
import { TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { MATCH_DIMENSIONS } from '@/utils/matchDimensions'

echarts.use([RadarChart, TooltipComponent, CanvasRenderer])

const props = defineProps({
  // 四维得分 { category, time, location, feature }，键缺失按 0 展示
  scores: { type: Object, default: () => ({}) },
  height: { type: Number, default: 180 }
})

const chartRef = ref(null)
let chart = null
let resizeObserver = null

const render = () => {
  if (!chart) return
  const indicators = MATCH_DIMENSIONS.map((dim) => ({
    name: dim.label,
    max: 100
  }))
  const values = MATCH_DIMENSIONS.map((dim) => Number(props.scores?.[dim.key] ?? 0))

  chart.setOption({
    tooltip: {
      trigger: 'item',
      confine: true,
      padding: [6, 10],
      textStyle: { fontSize: 12 },
      formatter: () => MATCH_DIMENSIONS
        .map((dim) => `${dim.label}　${Number(props.scores?.[dim.key] ?? 0)}`)
        .join('<br/>')
    },
    radar: {
      indicator: indicators,
      radius: '68%',
      center: ['50%', '52%'],
      splitNumber: 4,
      axisName: {
        color: 'rgba(31, 35, 41, 0.62)',
        fontSize: 10.5
      },
      axisNameGap: 6,
      axisLine: {
        lineStyle: { color: 'rgba(31, 35, 41, 0.12)' }
      },
      splitLine: {
        lineStyle: { color: 'rgba(31, 35, 41, 0.1)' }
      },
      splitArea: { show: false }
    },
    series: [{
      type: 'radar',
      symbol: 'circle',
      symbolSize: 3.5,
      data: [{
        value: values,
        itemStyle: { color: '#2563eb', borderColor: '#fff', borderWidth: 1 },
        lineStyle: { color: '#2563eb', width: 1.6 },
        areaStyle: { color: 'rgba(37, 99, 235, 0.12)' }
      }]
    }]
  })
}

onMounted(() => {
  chart = echarts.init(chartRef.value)
  render()
  resizeObserver = new ResizeObserver(() => chart?.resize())
  resizeObserver.observe(chartRef.value)
})

watch(() => props.scores, render, { deep: true })

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  resizeObserver = null
  chart?.dispose()
  chart = null
})
</script>

<style scoped>
.radar-chart {
  width: 100%;
  min-width: 0;
}
</style>
