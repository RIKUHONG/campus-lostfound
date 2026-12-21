<template>
  <div class="empty-state-lf">
    <el-icon class="es-icon"><component :is="icon" /></el-icon>
    <div class="es-title">{{ title }}</div>
    <div v-if="description" class="es-desc text-muted">{{ description }}</div>
    <el-button v-if="actionText" type="primary" :icon="actionIcon" @click="emit('action')">
      {{ actionText }}
    </el-button>
  </div>
</template>

<script setup>
import { Box } from '@element-plus/icons-vue'

defineProps({
  icon: { type: [Object, String], default: () => Box },
  title: { type: String, default: '暂无数据' },
  description: { type: String, default: '' },
  actionText: { type: String, default: '' },
  actionIcon: { type: [Object, String], default: null }
})

const emit = defineEmits(['action'])
</script>

<style scoped>
.empty-state-lf {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 56px 20px;
  text-align: center;
}

.es-icon {
  font-size: 42px;
  color: rgba(37, 99, 235, 0.32);
}

.es-title {
  font-size: 14.5px;
  color: var(--lf-text-secondary);
}

.es-desc {
  font-size: 12.5px;
  max-width: 380px;
  line-height: 1.7;
}

.es-desc + .el-button {
  margin-top: 8px;
}
</style>
