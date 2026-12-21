<template>
  <ChartEmpty
    v-if="isEmpty"
    :loading="loading"
    title="当前范围暂无转化数据"
    description="信息发布、匹配与认领的转化链路将在此呈现"
  />
  <BaseChart v-else :option="option" :height="height" :loading="loading" @chart-click="onClick" />
</template>

<script setup>
import { computed } from 'vue'
import BaseChart from './BaseChart.vue'
import ChartEmpty from './ChartEmpty.vue'
import { BLUE_SCALE, TOOLTIP_BASE } from './chartTheme'

/**
 * 转化漏斗（发布→匹配→申请→验证通过→归还）
 * stages: [{ key, name, value }]，层序即数组顺序；点击层触发下钻
 */
const props = defineProps({
  stages: { type: Array, default: () => [] },
  height: { type: Number, default: 268 },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['select'])

const isEmpty = computed(() => !props.stages.length || props.stages.every((s) => Number(s.value || 0) === 0))

const topValue = computed(() => Number(props.stages[0]?.value || 0))

const percentOfTop = (stage) => (topValue.value > 0 ? Math.round((Number(stage.value || 0) * 100) / topValue.value) : 0)

const percentOfPrev = (index) => {
  const prev = Number(props.stages[index - 1]?.value || 0)
  return prev > 0 ? Math.round((Number(props.stages[index]?.value || 0) * 100) / prev) : null
}

const onClick = (params) => {
  const stage = props.stages.find((item) => item.name === params.name)
  if (stage) emit('select', stage)
}

const option = computed(() => ({
  tooltip: {
    ...TOOLTIP_BASE,
    trigger: 'item',
    formatter: (p) => {
      const index = props.stages.findIndex((item) => item.name === p.name)
      const prev = percentOfPrev(index)
      const lines = [`${p.name}：${p.value} 条`]
      if (index > 0) lines.push(`相对发布转化 ${percentOfTop(props.stages[index])}%`)
      if (prev !== null) lines.push(`较上一层留存 ${prev}%`)
      return lines.join('<br/>')
    }
  },
  series: [
    {
      type: 'funnel',
      sort: 'none',
      gap: 3,
      left: 6,
      width: '50%',
      top: 12,
      bottom: 12,
      minSize: '14%',
      cursor: 'pointer',
      label: {
        show: true,
        position: 'right',
        fontSize: 11.5,
        color: 'rgba(31, 35, 41, 0.72)',
        formatter: (p) => {
          const stage = props.stages.find((item) => item.name === p.name)
          return `{n|${p.name}}  {v|${p.value}}  {p|${percentOfTop(stage)}%}`
        },
        rich: {
          n: { fontSize: 11.5, color: 'rgba(31, 35, 41, 0.72)' },
          v: { fontSize: 12.5, fontWeight: 600, color: '#1f2329' },
          p: { fontSize: 11, color: 'rgba(37, 99, 235, 0.72)' }
        }
      },
      labelLine: { show: true, length: 8, lineStyle: { color: 'rgba(31, 35, 41, 0.16)' } },
      itemStyle: { borderColor: '#fff', borderWidth: 1 },
      emphasis: { label: { fontSize: 12 } },
      data: props.stages.map((stage, index) => ({
        name: stage.name,
        value: Number(stage.value || 0),
        itemStyle: { color: BLUE_SCALE[index % BLUE_SCALE.length] }
      }))
    }
  ]
}))
</script>
