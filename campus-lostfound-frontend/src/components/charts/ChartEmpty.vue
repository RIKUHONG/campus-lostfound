<template>
  <div class="chart-empty">
    <el-icon class="chart-empty-icon"><PieChartIcon /></el-icon>
    <p class="chart-empty-title">{{ loading ? '数据加载中…' : title }}</p>
    <p v-if="description && !loading" class="text-muted">{{ description }}</p>
  </div>
</template>

<script setup>
import { PieChart as PieChartIcon } from '@element-plus/icons-vue'

// 图表面板内紧凑空态（区别于整页 EmptyState），窗口内无数据时占位
defineProps({
  title: { type: String, default: '当前范围暂无数据' },
  description: { type: String, default: '' },
  loading: { type: Boolean, default: false }
})
</script>

<style scoped>
.chart-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  padding: 20px 12px;
  text-align: center;
  min-height: 120px;
}

.chart-empty-icon {
  font-size: 26px;
  color: rgba(37, 99, 235, 0.26);
  margin-bottom: 5px;
}

.chart-empty-title {
  font-size: 13px;
  color: var(--lf-text-secondary);
}

.chart-empty p {
  font-size: 12px;
}
</style>
