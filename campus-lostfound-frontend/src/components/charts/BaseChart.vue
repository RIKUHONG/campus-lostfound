<template>
  <div ref="chartRef" class="base-chart" :style="{ height: height + 'px' }" />
</template>

<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, FunnelChart, LineChart, PieChart, RadarChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TitleComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

// 看板图表按需注册（TASK015/016/017 复用，新图表类型在此追加）
echarts.use([
  BarChart,
  FunnelChart,
  LineChart,
  PieChart,
  RadarChart,
  GridComponent,
  LegendComponent,
  TitleComponent,
  TooltipComponent,
  CanvasRenderer
])

const emit = defineEmits(['chart-click'])

const props = defineProps({
  // ECharts option，外部用 computed 组装，变化即整体重绘（notMerge 防旧序列残留）
  option: { type: Object, required: true },
  height: { type: Number, default: 260 },
  loading: { type: Boolean, default: false }
})

const chartRef = ref(null)
let chart = null
let resizeObserver = null

const render = () => {
  chart?.setOption(props.option, { notMerge: true })
}

const syncLoading = () => {
  if (!chart) return
  if (props.loading) {
    chart.showLoading('default', {
      text: '',
      color: '#2563eb',
      maskColor: 'rgba(255, 255, 255, 0.65)',
      spinnerRadius: 11,
      lineWidth: 1.4
    })
  } else {
    chart.hideLoading()
  }
}

onMounted(() => {
  chart = echarts.init(chartRef.value)
  render()
  syncLoading()
  // 下钻入口：透出 ECharts 原生 click 事件（分类扇区 / 地点柱条 / 漏斗层等）
  chart.on('click', (params) => emit('chart-click', params))
  resizeObserver = new ResizeObserver(() => chart?.resize())
  resizeObserver.observe(chartRef.value)
})

watch(() => props.option, render, { deep: true })
watch(() => props.loading, syncLoading)
watch(() => props.height, () => nextTick(() => chart?.resize()))

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  resizeObserver = null
  chart?.dispose()
  chart = null
})
</script>

<style scoped>
.base-chart {
  width: 100%;
  min-width: 0;
}
</style>
