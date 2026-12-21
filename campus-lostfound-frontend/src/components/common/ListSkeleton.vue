<template>
  <div class="list-skeleton" :class="'ls-' + variant">
    <div v-for="index in count" :key="index" class="ls-item">
      <div v-if="variant === 'card'" class="ls-card">
        <div class="ls-block ls-media" />
        <div class="ls-body">
          <div class="ls-block ls-line ls-w60" />
          <div class="ls-block ls-line ls-w90" />
          <div class="ls-block ls-line ls-w40" />
        </div>
      </div>
      <div v-else class="ls-row">
        <div class="ls-block ls-thumb" />
        <div class="ls-body">
          <div class="ls-block ls-line ls-w60" />
          <div class="ls-block ls-line ls-w90" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  count: { type: Number, default: 6 },
  variant: { type: String, default: 'card' }
})
</script>

<style scoped>
/* 骨架占位：极弱透明度脉冲（不做流光/发光），与品牌克制动效一致 */
.ls-block {
  background: rgba(31, 35, 41, 0.06);
  border-radius: 6px;
  animation: ls-pulse 1.4s ease-in-out infinite;
}

@keyframes ls-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.55; }
}

.list-skeleton.ls-card {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}

.list-skeleton.ls-row {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.ls-card {
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  overflow: hidden;
}

.ls-media {
  height: 150px;
  border-radius: 0;
}

.ls-body {
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.ls-line {
  height: 13px;
}

.ls-w90 { width: 90%; }
.ls-w60 { width: 60%; }
.ls-w40 { width: 40%; }

.ls-row {
  display: flex;
  gap: 14px;
  align-items: center;
}

.ls-thumb {
  width: 64px;
  height: 64px;
  flex-shrink: 0;
}

@media (max-width: 1024px) {
  .list-skeleton.ls-card {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 768px) {
  .list-skeleton.ls-card {
    grid-template-columns: 1fr;
  }
}
</style>
