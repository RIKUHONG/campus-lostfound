<template>
  <div class="stage-bar">
    <div
      v-for="(step, index) in STEPS"
      :key="step.key"
      class="stage-step"
      :class="stepClass(step.key)"
    >
      <div class="stage-node">
        <span class="stage-dot">
          <el-icon v-if="isPast(step.key)" class="stage-check"><Check /></el-icon>
          <el-icon v-else-if="isActive(step.key) && running" class="stage-loading"><Loading /></el-icon>
        </span>
        <span v-if="index < STEPS.length - 1" class="stage-line" />
      </div>
      <div class="stage-text">
        <span class="stage-label">{{ step.label }}</span>
        <span v-if="isActive(step.key) && hintOf(step.key)" class="stage-hint">{{ hintOf(step.key) }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Check, Loading } from '@element-plus/icons-vue'

/**
 * 匹配分析阶段条：随 SSE phase 事件推进（retrieve → compare → done）
 * running 为 false（完成/出错）时保留最后点亮状态，不显示加载图标
 */
const props = defineProps({
  stage: { type: String, default: 'idle' },
  running: { type: Boolean, default: false },
  candidateCount: { type: Number, default: null },
  compare: { type: Object, default: null }
})

const STEPS = [
  { key: 'retrieve', label: '检索候选信息' },
  { key: 'compare', label: '比对物品特征' },
  { key: 'done', label: '生成匹配报告' }
]

const orderIndex = { idle: -1, retrieve: 0, compare: 1, done: 2 }
const currentIndex = computed(() => orderIndex[props.stage] ?? -1)

const isActive = (key) => currentIndex.value === STEPS.findIndex((s) => s.key === key)
const isPast = (key) => currentIndex.value > STEPS.findIndex((s) => s.key === key)

const stepClass = (key) => ({
  'is-active': isActive(key),
  'is-past': isPast(key)
})

const hintOf = (key) => {
  if (key === 'retrieve') {
    if (props.candidateCount === null) return ''
    return props.candidateCount > 0 ? `已检索到 ${props.candidateCount} 条候选` : '暂无候选'
  }
  if (key === 'compare' && props.compare) {
    return `第 ${props.compare.current} / ${props.compare.total} 对`
  }
  return ''
}
</script>

<style scoped>
.stage-bar {
  display: flex;
  align-items: flex-start;
}

.stage-step {
  flex: 1;
  min-width: 0;
}

.stage-node {
  position: relative;
  display: flex;
  align-items: center;
}

.stage-dot {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  border: 1.5px solid var(--lf-border);
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: border-color var(--lf-transition), background-color var(--lf-transition);
}

.stage-line {
  flex: 1;
  height: 1.5px;
  margin: 0 6px;
  background: var(--lf-border-light);
  transition: background-color var(--lf-transition);
}

.stage-step.is-past .stage-dot,
.stage-step.is-active .stage-dot {
  border-color: var(--lf-primary);
}

.stage-step.is-past .stage-dot {
  background: var(--lf-primary);
}

.stage-step.is-past .stage-line {
  background: rgba(37, 99, 235, 0.4);
}

.stage-check {
  font-size: 11px;
  color: #fff;
}

.stage-loading {
  font-size: 12px;
  color: var(--lf-primary);
  animation: stage-spin 1s linear infinite;
}

@keyframes stage-spin {
  to { transform: rotate(360deg); }
}

.stage-text {
  display: flex;
  flex-direction: column;
  gap: 1px;
  margin-top: 6px;
}

.stage-label {
  font-size: 12px;
  color: var(--lf-text-muted);
  transition: color var(--lf-transition);
  white-space: nowrap;
}

.stage-step.is-active .stage-label,
.stage-step.is-past .stage-label {
  color: var(--lf-text);
  font-weight: 500;
}

.stage-hint {
  font-size: 11.5px;
  color: var(--lf-primary);
  opacity: 0.85;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
