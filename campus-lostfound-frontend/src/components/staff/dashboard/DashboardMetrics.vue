<template>
  <div class="sd-metrics">
    <span class="sd-metric">在库 <b>{{ show(m.inStock) }}</b> 件</span>
    <span class="sd-sep" />
    <span class="sd-metric">已领出 <b>{{ show(m.outbound) }}</b> 件</span>
    <span class="sd-sep" />
    <span class="sd-metric">逾期上交 <b :class="{ 'is-bad': m.overdue > 0 }">{{ show(m.overdue) }}</b> 件</span>
    <span class="sd-sep" />
    <span class="sd-metric" :class="{ 'is-warn': m.warnCount > 0 }">
      预警 <b>{{ show(m.warnCount) }}</b> 件
    </span>

    <span class="sd-sep sd-sep-gap" />

    <span class="sd-metric">{{ rangeLabel }}入库 <b>{{ show(m.rangeInbound) }}</b> 件</span>
    <span class="sd-sep" />
    <span class="sd-metric">领出 <b>{{ show(m.rangeOutbound) }}</b> 件</span>

    <span class="sd-note text-muted">保管期 {{ show(m.overdueDays) }} 天 · 预警线剩余 ≤ {{ show(m.warnDays) }} 天</span>
  </div>
</template>

<script setup>
import { computed } from 'vue'

// 指标行：存量规模 + 期间流量，按次级文本呈现（不占卡片空间，与台账页口径一致）
const props = defineProps({
  metrics: { type: Object, default: null },
  rangeLabel: { type: String, default: '' }
})

const m = computed(() => props.metrics || {})
const show = (value) => (value === null || value === undefined ? '—' : value)
</script>

<style scoped>
.sd-metrics {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-top: 16px;
}

.sd-metric b {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 2px;
  font-variant-numeric: tabular-nums;
}

.sd-metric.is-warn b {
  color: #b45309;
}

.sd-metric b.is-bad {
  color: #c0402f;
}

.sd-sep {
  width: 1px;
  height: 12px;
  background: var(--lf-border);
}

.sd-sep-gap {
  width: auto;
  height: 12px;
  background: transparent;
  border-left: 1px dashed var(--lf-border);
  margin: 0 4px;
}

.sd-note {
  margin-left: auto;
  font-size: 12px;
  white-space: nowrap;
}

@media (max-width: 768px) {
  .sd-note {
    margin-left: 0;
    width: 100%;
  }
}
</style>
