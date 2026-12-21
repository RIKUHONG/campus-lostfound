<template>
  <section class="arb-history">
    <h4 class="arb-history__title">仲裁留痕</h4>

    <p v-if="!records.length" class="arb-history__empty text-muted">
      暂无仲裁记录{{ editable ? '，处理动作将在此留痕并通知双方' : '' }}
    </p>

    <ol v-else class="arb-timeline">
      <li v-for="(record, index) in records" :key="index" class="arb-step">
        <span class="arb-step__dot" :class="record.result === 'award' ? 'is-award' : 'is-close'"></span>
        <div class="arb-step__body">
          <div class="arb-step__head">
            <span class="lf-status" :class="record.result === 'award' ? 'tone-open' : 'tone-closed'">
              {{ record.resultLabel || (record.result === 'award' ? '判定归属' : '关闭双方') }}
            </span>
            <span class="text-muted">
              {{ record.operatorName || '管理员' }}
              <template v-if="record.time"> · {{ record.time }}</template>
            </span>
          </div>
          <p class="arb-step__note">{{ record.note }}</p>
          <span v-if="record.targetClaimNo" class="arb-step__target text-muted">
            判定对象：{{ record.targetClaimNo }}
            {{ record.targetApplicant ? ' · ' + record.targetApplicant : '' }}
          </span>
        </div>
      </li>
    </ol>
  </section>
</template>

<script setup>
/**
 * 仲裁留痕时间线：结论（判定归属/关闭双方）+ 说明 + 操作人 + 时间 + 判定对象
 */
defineProps({
  records: { type: Array, default: () => [] },
  editable: { type: Boolean, default: false }
})
</script>

<style scoped>
.arb-history {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.arb-history__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.arb-history__empty {
  font-size: 12.5px;
  line-height: 1.7;
}

.arb-timeline {
  list-style: none;
  display: flex;
  flex-direction: column;
}

.arb-step {
  position: relative;
  display: flex;
  gap: 12px;
  padding-bottom: 14px;
}

.arb-step:last-child {
  padding-bottom: 0;
}

.arb-step::before {
  content: '';
  position: absolute;
  left: 4.5px;
  top: 14px;
  bottom: 0;
  width: 1px;
  background: var(--lf-border-light);
}

.arb-step:last-child::before {
  display: none;
}

.arb-step__dot {
  width: 10px;
  height: 10px;
  margin-top: 5px;
  border-radius: 50%;
  border: 2px solid #fff;
  flex-shrink: 0;
}

.arb-step__dot.is-award {
  background: var(--lf-primary);
}

.arb-step__dot.is-close {
  background: var(--lf-border);
}

.arb-step__body {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.arb-step__head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 12.5px;
}

.arb-step__note {
  font-size: 13px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
  word-break: break-word;
}

.arb-step__target {
  font-size: 12px;
}
</style>
