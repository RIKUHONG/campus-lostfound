<template>
  <ChartEmpty v-if="!bars.length" :loading="loading" :title="emptyTitle" :description="emptyDescription" />
  <BaseChart v-else :option="option" :height="height" :loading="loading" @chart-click="onClick" />
</template>

<script setup>
import { computed } from 'vue'
import BaseChart from './BaseChart.vue'
import ChartEmpty from './ChartEmpty.vue'
import { AXIS_LABEL, AXIS_LINE, BLUE_SCALE, SPLIT_LINE, TOOLTIP_BASE } from './chartTheme'

/**
 * 横向排行条形（高发地点 TOP10 / 感谢热度 TOP 等）
 * bars: [{ id, name, value, tips: [{label, text}] }]，按数组顺序自上而下展示；
 * id 非空的柱条可点击（下钻），tips 作为 tooltip 追加行
 */
const props = defineProps({
  bars: { type: Array, default: () => [] },
  height: { type: Number, default: 268 },
  loading: { type: Boolean, default: false },
  unit: { type: String, default: '条' },
  emptyTitle: { type: String, default: '当前范围暂无数据' },
  emptyDescription: { type: String, default: '' }
})

const emit = defineEmits(['select'])

const onClick = (params) => {
  const bar = props.bars.find((item) => item.name === params.name)
  if (bar?.id) emit('select', bar)
}

const option = computed(() => ({
  tooltip: {
    ...TOOLTIP_BASE,
    trigger: 'item',
    formatter: (p) => {
      const bar = props.bars.find((item) => item.name === p.name)
      const lines = [`${p.name}：${p.value} ${props.unit}`]
      bar?.tips?.forEach((tip) => lines.push(`${tip.label}：${tip.text}`))
      return lines.join('<br/>')
    }
  },
  grid: { left: 8, right: 44, top: 4, bottom: 0, containLabel: true },
  xAxis: {
    type: 'value',
    minInterval: 1,
    axisLabel: { show: false },
    axisLine: { show: false },
    axisTick: { show: false },
    splitLine: { show: false }
  },
  yAxis: {
    type: 'category',
    inverse: true,
    data: props.bars.map((item) => item.name),
    axisLabel: { ...AXIS_LABEL, width: 72, overflow: 'truncate' },
    axisLine: AXIS_LINE,
    axisTick: { show: false },
    splitLine: { show: false }
  },
  series: [
    {
      type: 'bar',
      data: props.bars.map((item, index) => ({
        name: item.name,
        value: Number(item.value || 0),
        itemStyle: {
          color: BLUE_SCALE[index % BLUE_SCALE.length],
          borderRadius: [0, 4, 4, 0],
          opacity: 0.92
        },
        cursor: item.id ? 'pointer' : 'default'
      })),
      barMaxWidth: 14,
      label: {
        show: true,
        position: 'right',
        fontSize: 11,
        color: 'rgba(31, 35, 41, 0.62)',
        formatter: '{c}'
      }
    }
  ]
}))
</script>
