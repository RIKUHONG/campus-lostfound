<template>
  <div class="rc-panel">
    <div class="rc-grid">
      <div class="rc-cell">
        <div class="rc-label text-muted">窗口找回率</div>
        <div class="rc-value">
          {{ recoveryRate === null || recoveryRate === undefined ? '—' : recoveryRate }}<i v-if="recoveryRate != null">%</i>
        </div>
        <MiniLineChart :labels="recovery.trendLabels" :values="recovery.rateTrend" :height="chartHeight(52)" unit="%" />
        <div class="rc-foot text-muted">近 7 日累计找回率走势</div>
      </div>
      <div class="rc-cell">
        <div class="rc-label text-muted">平均找回时长</div>
        <div class="rc-value">
          {{ avgHours === null || avgHours === undefined ? '—' : avgHours }}<i v-if="avgHours != null"> 小时</i>
        </div>
        <MiniLineChart
          :labels="recovery.trendLabels"
          :values="recovery.durationTrend"
          :height="chartHeight(52)"
          color="#6e97f0"
          unit=" 小时"
        />
        <div class="rc-foot text-muted">近 7 日各日归还平均耗时</div>
      </div>
    </div>
    <div class="rc-meta text-muted">
      窗口完成归还 <b>{{ returnedCount }}</b> 单 · 找回率 = 已归还 / 审核通过招领 · 时长按拾取到确认收到计
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import MiniLineChart from '@/components/charts/MiniLineChart.vue'

// 找回效率面板：两个核心值 + 7 日迷你走势（数值次级呈现，趋势为主视觉）
const props = defineProps({
  recovery: { type: Object, default: null },
  isMobile: { type: Boolean, default: false }
})

const recovery = computed(() => props.recovery || {})
const recoveryRate = computed(() => recovery.value.recoveryRate)
const avgHours = computed(() => recovery.value.avgRecoveryHours)
const returnedCount = computed(() => recovery.value.returnedCount ?? 0)

const chartHeight = (desktop) => (props.isMobile ? Math.round(desktop * 1.15) : desktop)
</script>

<style scoped>
.rc-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
  flex: 1;
}

.rc-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
  flex: 1;
}

.rc-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.rc-label {
  font-size: 12px;
}

.rc-value {
  font-size: 23px;
  font-weight: 600;
  color: var(--lf-text);
  font-variant-numeric: tabular-nums;
  line-height: 1.25;
}

.rc-value i {
  font-style: normal;
  font-size: 12px;
  font-weight: 400;
  color: var(--lf-text-muted);
  margin-left: 2px;
}

.rc-foot {
  font-size: 11px;
}

.rc-meta {
  font-size: 11.5px;
  padding-top: 8px;
  border-top: 1px solid var(--lf-border-light);
}

.rc-meta b {
  color: var(--lf-text-secondary);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

@media (max-width: 768px) {
  .rc-grid {
    grid-template-columns: 1fr;
    gap: 12px;
  }
}
</style>
