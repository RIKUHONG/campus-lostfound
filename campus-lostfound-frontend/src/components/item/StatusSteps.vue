<template>
  <div class="status-steps">
    <template v-if="closed">
      <div class="ss-closed">
        <el-icon><CircleClose /></el-icon>
        <span>该信息已关闭，流程未继续</span>
      </div>
    </template>
    <template v-else>
      <div v-for="(step, index) in steps" :key="step.label" class="ss-step">
        <div class="ss-track">
          <span class="ss-dot" :class="stepState(index)" />
          <span v-if="index < steps.length - 1" class="ss-line" :class="{ 'is-done': index < active }" />
        </div>
        <span class="ss-label" :class="stepState(index)">{{ step.label }}</span>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { CircleClose } from '@element-plus/icons-vue'

const props = defineProps({
  status: { type: Number, required: true },
  type: { type: String, default: 'found' } // found: 0待审核/1招领中/2待认领/3已归还/4已关闭
})

const FOUND_STEPS = [
  { label: '发布待审' },
  { label: '招领中' },
  { label: '待认领' },
  { label: '已归还' }
]

const LOST_STEPS = [
  { label: '发布待审' },
  { label: '寻找中' },
  { label: '已找到' }
]

const steps = computed(() => (props.type === 'found' ? FOUND_STEPS : LOST_STEPS))

// 已关闭走旁路：不展示主流程进度，由详情页横幅说明原因
const closed = computed(() =>
  props.type === 'found' ? props.status === 4 : props.status === 3
)

const active = computed(() => Math.min(props.status, steps.value.length - 1))

const stepState = (index) => ({
  'is-active': index === active.value,
  'is-done': index < active.value
})
</script>

<style scoped>
.status-steps {
  display: flex;
  align-items: flex-start;
}

.ss-step {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.ss-track {
  position: relative;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.ss-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  border: 2px solid var(--lf-border);
  background: #fff;
  flex-shrink: 0;
  transition: all var(--lf-transition);
}

.ss-dot.is-done {
  border-color: rgba(37, 99, 235, 0.45);
  background: rgba(37, 99, 235, 0.45);
}

.ss-dot.is-active {
  border-color: var(--lf-primary);
  background: var(--lf-primary);
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.14);
}

.ss-line {
  position: absolute;
  top: 50%;
  left: calc(50% + 9px);
  right: calc(-50% + 9px);
  height: 1px;
  background: var(--lf-border);
}

.ss-line.is-done {
  background: rgba(37, 99, 235, 0.4);
}

.ss-label {
  font-size: 12px;
  color: var(--lf-text-muted);
  white-space: nowrap;
}

.ss-label.is-done {
  color: var(--lf-text-secondary);
}

.ss-label.is-active {
  color: var(--lf-primary);
  font-weight: 600;
}

.ss-closed {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  padding: 6px 0;
}

.ss-closed .el-icon {
  font-size: 14px;
  opacity: 0.7;
}
</style>
