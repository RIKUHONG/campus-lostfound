<template>
  <div class="ai-panel">
    <span class="text-muted ai-scope-hint">分类、地点按同一发布者已发布或入库的识别图片归属统计；未关联调用仅计入全平台</span>
    <div class="ai-split">
      <span class="ai-split-item">发布识别 <b>{{ ai.foundCalls ?? 0 }}</b> 次</span>
      <span class="ai-dot" />
      <span class="ai-split-item">寻物识别 <b>{{ ai.lostCalls ?? 0 }}</b> 次</span>
      <span class="ai-dot" />
      <span class="ai-split-item">台账入库 <b>{{ ai.depotCalls ?? 0 }}</b> 次</span>
    </div>
    <TrendBarChart
      :labels="ai.labels || []"
      :series="series"
      :height="chartHeight(186)"
      :loading="loading"
      empty-title="当前范围暂无识别调用"
      empty-description="发布或入库时触发照片识别，调用记录会汇入此处"
    />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import TrendBarChart from '@/components/charts/TrendBarChart.vue'
import { LINE_PRIMARY, LINE_SECONDARY } from '@/components/charts/chartTheme'

// AI 识别调用统计：业务来源拆分行 + 调用/成功双柱趋势（与发布趋势同分组粒度）
const props = defineProps({
  ai: { type: Object, default: null },
  loading: { type: Boolean, default: false },
  isMobile: { type: Boolean, default: false }
})

const ai = computed(() => props.ai || {})

const series = computed(() => [
  { name: '调用次数', data: ai.value.callTrend || [], color: LINE_PRIMARY },
  { name: '成功次数', data: ai.value.successTrend || [], color: LINE_SECONDARY }
])

const chartHeight = (desktop) => (props.isMobile ? Math.round(desktop * 0.82) : desktop)
</script>

<style scoped>
.ai-panel {
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;
}

.ai-split {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.ai-split-item b {
  font-size: 14px;
  font-weight: 600;
  color: var(--lf-text-secondary);
  margin: 0 1px;
  font-variant-numeric: tabular-nums;
}

.ai-dot {
  width: 1px;
  height: 11px;
  background: var(--lf-border);
}
</style>
