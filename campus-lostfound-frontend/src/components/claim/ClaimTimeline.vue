<template>
  <div class="claim-timeline" role="list">
    <div
      v-for="(step, index) in steps"
      :key="step.key"
      class="ct-step"
      :class="'is-' + step.state + (step.tone === 'danger' || step.tone === 'closed' ? ' is-branch' : '')"
      role="listitem"
    >
      <div class="ct-track">
        <span class="ct-dot" />
        <span v-if="index < steps.length - 1" class="ct-line" :class="{ 'is-done': step.state === 'done' }" />
      </div>
      <div class="ct-body">
        <span class="ct-label">{{ step.label }}</span>
        <span v-if="step.time" class="ct-time">{{ step.time }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { buildClaimTimeline } from '@/utils/claimStatus'

/**
 * 认领状态时间线：提交申请 → 待验证 → 验证通过/已拒绝/已关闭 → 已归还
 * "我发起的 / 我收到的"两视角共用；桌面横向，≤768px 纵向排布
 */
const props = defineProps({
  claim: { type: Object, required: true }
})

const steps = computed(() => buildClaimTimeline(props.claim))
</script>

<style scoped>
.claim-timeline {
  display: flex;
  align-items: flex-start;
  width: 100%;
}

.ct-step {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.ct-track {
  position: relative;
  width: 100%;
  height: 12px;
  display: flex;
  align-items: center;
}

.ct-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  border: 2px solid var(--lf-border);
  background: #fff;
  flex-shrink: 0;
  transition: all var(--lf-transition);
}

.ct-line {
  position: absolute;
  top: 50%;
  left: calc(50% + 8px);
  right: calc(-50% + 8px);
  height: 1px;
  background: var(--lf-border);
}

.ct-line.is-done {
  background: rgba(37, 99, 235, 0.4);
}

.ct-body {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.ct-label {
  font-size: 12px;
  color: var(--lf-text-muted);
  white-space: nowrap;
}

.ct-time {
  font-size: 11.5px;
  color: var(--lf-text-muted);
  opacity: 0.75;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* 状态语义 */
.ct-step.is-done .ct-dot {
  border-color: rgba(37, 99, 235, 0.45);
  background: rgba(37, 99, 235, 0.45);
}

.ct-step.is-done .ct-label {
  color: var(--lf-text-secondary);
}

.ct-step.is-active .ct-dot {
  border-color: var(--lf-primary);
  background: var(--lf-primary);
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.14);
}

.ct-step.is-active .ct-label {
  color: var(--lf-primary);
  font-weight: 600;
}

.ct-step.is-active .ct-time {
  color: var(--lf-primary);
  opacity: 0.8;
}

/* 终态分支：拒绝淡红 / 关闭置灰 */
.ct-step.is-branch.is-active .ct-dot {
  border-color: rgba(192, 64, 47, 0.65);
  background: rgba(192, 64, 47, 0.65);
  box-shadow: 0 0 0 3px rgba(192, 64, 47, 0.12);
}

.ct-step.is-branch.is-active .ct-label,
.ct-step.is-branch.is-active .ct-time {
  color: #c0402f;
}

.ct-step.is-branch.is-active .ct-line {
  background: rgba(192, 64, 47, 0.35);
}

/* 移动端：纵向时间线（左侧竖线） */
@media (max-width: 768px) {
  .claim-timeline {
    flex-direction: column;
    gap: 0;
  }

  .ct-step {
    flex: none;
    flex-direction: row;
    gap: 10px;
    align-items: flex-start;
  }

  .ct-track {
    width: 12px;
    height: auto;
    align-self: stretch;
    flex-direction: column;
    justify-content: flex-start;
    padding-top: 3px;
  }

  .ct-line {
    top: calc(3px + 9px + 4px);
    bottom: -4px;
    left: 50%;
    right: auto;
    width: 1px;
    height: auto;
    transform: translateX(-50%);
  }

  .ct-step:last-child .ct-line {
    display: none;
  }

  .ct-body {
    flex-direction: row;
    align-items: baseline;
    gap: 8px;
    padding-bottom: 12px;
  }

  .ct-label {
    font-size: 12.5px;
  }
}
</style>
