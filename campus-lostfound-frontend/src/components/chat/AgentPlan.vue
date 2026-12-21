<template>
  <div class="agent-plan">
    <button type="button" class="plan-toggle" :aria-expanded="expanded" @click="override = !expanded"><el-icon :size="13"><ArrowDown v-if="expanded" /><ArrowRight v-else /></el-icon><span>处理计划</span><span class="plan-count">{{ completed }}/{{ steps.length }}</span></button>
    <ol v-if="expanded" class="plan-list">
      <li v-for="step in steps" :key="step.id" class="plan-step" :class="`is-${step.status || 'pending'}`">
        <el-icon :size="15" :class="{ 'is-loading': step.status === 'running' }"><Loading v-if="step.status === 'running'" /><CircleCheck v-else-if="step.status === 'completed'" /><CircleClose v-else-if="step.status === 'failed'" /><VideoPause v-else-if="step.status === 'stopped'" /><Remove v-else /></el-icon>
        <span class="plan-title">{{ step.title }}</span><span class="plan-status">{{ statusLabel(step.status) }}</span>
      </li>
    </ol>
  </div>
</template>
<script setup>
import { computed, ref } from 'vue'
import { ArrowDown, ArrowRight, CircleCheck, CircleClose, Loading, Remove, VideoPause } from '@element-plus/icons-vue'
const props = defineProps({ steps: { type: Array, default: () => [] } })
const override = ref(null)
const expanded = computed(() => override.value ?? props.steps.some(step => ['running', 'pending'].includes(step.status)))
const completed = computed(() => props.steps.filter(step => step.status === 'completed').length)
const statusLabel = status => ({ pending: '待处理', running: '进行中', completed: '已完成', failed: '失败', stopped: '已停止' }[status] || '待处理')
</script>
<style scoped>
.agent-plan { width: 100%; color: var(--lf-text-muted); }
.plan-toggle { display: flex; align-items: center; gap: 6px; padding: 0; min-height: 26px; background: transparent; border: 0; color: inherit; font: inherit; font-size: 12px; cursor: pointer; }
.plan-toggle:hover { color: var(--lf-text-secondary); }
.plan-count { margin-left: 4px; font-size: 11px; font-variant-numeric: tabular-nums; opacity: .8; }
.plan-list { list-style: none; margin: 3px 0 0 19px; padding: 0; }
.plan-step { display: flex; align-items: center; gap: 8px; min-height: 28px; font-size: 12px; line-height: 1.5; }
.plan-step > .el-icon { flex-shrink: 0; }
.plan-title { overflow-wrap: anywhere; }
.plan-status { font-size: 10.5px; opacity: .65; flex-shrink: 0; }
.is-running { color: var(--lf-primary); }
.is-completed > .el-icon { color: var(--lf-text-muted); }
.is-completed .plan-title { color: var(--lf-text-secondary); }
.is-failed { color: #b45309; }
.plan-toggle:focus-visible { outline: 1px solid var(--lf-primary); outline-offset: 3px; }
</style>
