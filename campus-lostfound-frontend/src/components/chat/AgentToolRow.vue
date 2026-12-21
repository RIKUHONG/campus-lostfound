<template>
  <div class="tool-line" :class="`is-${tool.status || 'pending'}`">
    <button type="button" class="tool-inspect" :aria-label="`${tool.label || tool.name}，${statusLabel}，查看详情`" @click="emit('inspect', tool)">
      <el-icon :size="16" class="tool-icon" :class="{ 'is-loading': tool.status === 'running' }"><Loading v-if="tool.status === 'running'" /><component :is="toolIcon" v-else /></el-icon>
      <span class="tool-label">{{ tool.label || tool.name || '工具调用' }}</span><el-icon v-if="tool.status === 'completed'" :size="13"><CircleCheck /></el-icon><el-icon v-if="tool.status === 'failed'" :size="13"><CircleClose /></el-icon><span class="tool-status">{{ statusLabel }}</span><span v-if="duration" class="tool-duration">{{ duration }}</span><el-icon :size="13" class="tool-arrow"><ArrowRight /></el-icon>
    </button>
    <button v-if="tool.status === 'failed'" type="button" class="tool-retry" :disabled="busy" aria-label="重试此工具" @click="emit('retry', tool)"><el-icon :size="12"><RefreshRight /></el-icon><span>重试</span></button>
  </div>
</template>
<script setup>
import { computed } from 'vue'
import { ArrowRight, CircleCheck, CircleClose, Document, Files, Loading, Picture, RefreshRight, Search, SetUp } from '@element-plus/icons-vue'
const props = defineProps({ tool: { type: Object, required: true }, busy: { type: Boolean, default: false } })
const emit = defineEmits(['inspect', 'retry'])
const statusLabel = computed(() => ({ pending: '待执行', running: '正在执行', completed: '完成', failed: '失败', stopped: '已停止' }[props.tool.status] || '待执行'))
const duration = computed(() => Number.isFinite(props.tool.durationMs) ? `${(props.tool.durationMs / 1000).toFixed(1)}s` : '')
const toolIcon = computed(() => { const name = `${props.tool.name || ''} ${props.tool.label || ''}`.toLowerCase(); if (/image|vision|photo|图|识别/.test(name)) return Picture; if (/guide|document|policy|指南|流程/.test(name)) return Document; if (/search|retrieve|检索|搜索|查询/.test(name)) return Search; if (/match|比对|匹配/.test(name)) return Files; return SetUp })
</script>
<style scoped>
.tool-line { display: flex; align-items: center; gap: 6px; height: 34px; }
.tool-inspect { display: flex; flex: 1; min-width: 0; height: 34px; align-items: center; gap: 8px; padding: 0 4px 0 0; border: 0; background: transparent; color: var(--lf-text-muted); font-family: inherit; font-size: 12px; text-align: left; cursor: pointer; }
.tool-icon { flex-shrink: 0; color: var(--lf-text-muted); }
.tool-label { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; color: var(--lf-text-secondary); }
.tool-status { font-size: 11px; flex-shrink: 0; opacity: .75; }
.tool-duration { font-size: 11px; flex-shrink: 0; opacity: .65; font-variant-numeric: tabular-nums; }
.tool-arrow { opacity: 0; transition: opacity .15s; flex-shrink: 0; }
.tool-inspect:hover .tool-arrow, .tool-inspect:focus-visible .tool-arrow { opacity: .8; }
.tool-inspect:hover .tool-label { color: var(--lf-text); }
.is-running .tool-icon, .is-running .tool-status { color: var(--lf-primary); }
.is-failed .tool-status, .is-failed .tool-icon { color: #b45309; }
.tool-retry { flex-shrink: 0; display: inline-flex; align-items: center; gap: 3px; border: 0; background: transparent; color: var(--lf-primary); padding: 0; font: inherit; font-size: 11px; cursor: pointer; }
.tool-retry:disabled { opacity: .45; cursor: not-allowed; }
button:focus-visible { outline: 1px solid var(--lf-primary); outline-offset: 2px; }
</style>
