<template>
  <div class="ovs-strip">
    <div v-for="group in groups" :key="group.label" class="ovs-group">
      <span class="ovs-group-label">{{ group.label }}</span>
      <span
        v-for="metric in group.metrics"
        :key="metric.label"
        class="ovs-metric"
        :class="metric.class"
        :title="metric.title"
        @click="metric.action && metric.action()"
      >
        {{ metric.label }}
        <b :class="metric.valueClass">{{ metric.value }}</b>
        <i v-if="metric.unit">{{ metric.unit }}</i>
      </span>
    </div>

    <span class="ovs-note text-muted">{{ note }}</span>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'

// 顶部指标条：全部按次级文本呈现（分组小标签 + 行内数字），不占大卡片空间
const props = defineProps({
  overview: { type: Object, default: null },
  rangeLabel: { type: String, default: '' },
  bucketLabel: { type: String, default: '' },
  windowText: { type: String, default: '' }
})

const router = useRouter()

const show = (value) => (value === null || value === undefined ? '—' : String(value))

const o = computed(() => props.overview || {})

const groups = computed(() => [
  {
    label: '发布与审核',
    metrics: [
      { label: '拾获发布', value: show(o.value.foundPublished), unit: '条' },
      { label: '寻物发布', value: show(o.value.lostPublished), unit: '条' },
      {
        label: '待审核',
        value: show(o.value.pendingAudit),
        unit: '条',
        class: { 'is-link': true },
        valueClass: { 'is-hot': Number(o.value.pendingAudit) > 0 },
        title: '进入审核工作台处理待审信息',
        action: () => router.push('/admin/audit')
      }
    ]
  },
  {
    label: '认领与归还',
    metrics: [
      { label: '认领申请', value: show(o.value.claimCount), unit: '单' },
      { label: '完成归还', value: show(o.value.returnedCount), unit: '单' },
      { label: '感谢评价', value: show(o.value.thanksTotal), unit: '条' }
    ]
  },
  {
    label: '实物台账',
    metrics: [
      { label: '在库', value: show(o.value.inStock), unit: '件' },
      {
        label: '逾期上交',
        value: show(o.value.overdue),
        unit: '件',
        valueClass: { 'is-bad': Number(o.value.overdue) > 0 }
      },
      {
        label: '逾期预警',
        value: show(o.value.warnCount),
        unit: '件',
        valueClass: { 'is-warn': Number(o.value.warnCount) > 0 }
      }
    ]
  },
  {
    label: 'AI 识别',
    metrics: [
      { label: '调用', value: show(o.value.aiCalls), unit: '次' },
      {
        label: '成功率',
        value: o.value.aiSuccessRate === null || o.value.aiSuccessRate === undefined ? '—' : `${o.value.aiSuccessRate}%`
      },
      {
        label: '平均耗时',
        value:
          o.value.aiAvgDurationMs === null || o.value.aiAvgDurationMs === undefined
            ? '—'
            : `${Math.round(Number(o.value.aiAvgDurationMs) / 10) / 100}`,
        unit: o.value.aiAvgDurationMs === null || o.value.aiAvgDurationMs === undefined ? '' : 's'
      }
    ]
  }
])

const note = computed(() => {
  const parts = []
  if (props.rangeLabel) parts.push(props.rangeLabel)
  if (props.windowText) parts.push(props.windowText)
  if (props.bucketLabel) parts.push(props.bucketLabel)
  return parts.join(' · ')
})
</script>

<style scoped>
.ovs-strip {
  display: flex;
  align-items: flex-end;
  gap: 22px;
  flex-wrap: wrap;
  padding: 14px 2px 12px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-top: 14px;
}

.ovs-group {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding-right: 22px;
  border-right: 1px solid var(--lf-border-light);
}

.ovs-group:last-of-type {
  border-right: none;
}

.ovs-group-label {
  font-size: 11px;
  letter-spacing: 0.5px;
  color: var(--lf-text-muted);
}

.ovs-metric {
  display: inline-flex;
  align-items: baseline;
  gap: 3px;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  margin-right: 10px;
  white-space: nowrap;
}

.ovs-metric:last-child {
  margin-right: 0;
}

.ovs-metric b {
  font-size: 16px;
  font-weight: 600;
  color: var(--lf-text);
  font-variant-numeric: tabular-nums;
}

.ovs-metric b.is-hot {
  color: #b45309;
}

.ovs-metric b.is-warn {
  color: #b45309;
}

.ovs-metric b.is-bad {
  color: #c0402f;
}

.ovs-metric i {
  font-style: normal;
  font-size: 11px;
  color: var(--lf-text-muted);
}

.ovs-metric.is-link {
  cursor: pointer;
}

.ovs-metric.is-link:hover b {
  color: var(--lf-primary);
}

.ovs-note {
  margin-left: auto;
  font-size: 12px;
  white-space: nowrap;
  padding-bottom: 2px;
}

@media (max-width: 768px) {
  .ovs-strip {
    gap: 12px;
  }

  .ovs-group {
    padding-right: 12px;
    gap: 4px;
  }

  .ovs-metric {
    margin-right: 8px;
  }

  .ovs-note {
    margin-left: 0;
    width: 100%;
    padding-bottom: 0;
  }
}
</style>
