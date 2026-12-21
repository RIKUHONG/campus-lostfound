<template>
  <div class="hall-tip">
    <div class="hall-tip-head">
      <el-icon><component :is="icon" /></el-icon>
      <span>{{ title }}</span>
    </div>
    <p class="hall-tip-desc text-muted">{{ description }}</p>
    <slot />
  </div>
</template>

<script setup>
defineProps({
  icon: { type: [Object, String], required: true },
  title: { type: String, required: true },
  description: { type: String, default: '' }
})
</script>

<style scoped>
.hall-tip {
  padding: 12px 0;
}

.hall-tip + .hall-tip {
  border-top: 1px solid var(--lf-border-light);
}

.hall-tip-head {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
  margin-bottom: 6px;
}

.hall-tip-head .el-icon {
  font-size: 15px;
  color: var(--lf-primary);
}

.hall-tip-desc {
  font-size: 12.5px;
  line-height: 1.7;
}
</style>
