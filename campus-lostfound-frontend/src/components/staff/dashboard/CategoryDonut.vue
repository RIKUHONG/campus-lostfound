<template>
  <div class="cat-donut">
    <template v-if="hasData">
      <BaseChart :option="option" :height="height" :loading="loading" class="cat-donut-chart" />
      <div class="cat-legend">
        <div v-for="(item, index) in slices" :key="item.name" class="cat-legend-row">
          <span class="cat-dot" :style="{ background: palette[index % palette.length] }" />
          <span class="cat-name" :title="item.name">{{ item.name }}</span>
          <span class="cat-value">{{ item.value }}</span>
          <span class="cat-percent text-muted">{{ percentOf(item.value) }}%</span>
        </div>
      </div>
    </template>
    <div v-else class="cat-empty">
      <el-icon class="cat-empty-icon"><PieChartIcon /></el-icon>
      <p class="cat-empty-title">{{ loading ? '数据加载中…' : '当前范围暂无入库记录' }}</p>
      <p class="text-muted">在入库页登记拾获实物后，类别结构会在此呈现</p>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { PieChart as PieChartIcon } from '@element-plus/icons-vue'
import BaseChart from '@/components/charts/BaseChart.vue'
import { BLUE_SCALE, TOOLTIP_BASE } from '@/components/charts/chartTheme'

// 期间入库类别分布（大类归并）：环形图 + 图例明细双栏
const props = defineProps({
  slices: { type: Array, default: () => [] },
  height: { type: Number, default: 236 },
  loading: { type: Boolean, default: false }
})

const palette = BLUE_SCALE

const hasData = computed(() => (props.slices || []).length > 0)
const total = computed(() => props.slices.reduce((sum, item) => sum + Number(item.value || 0), 0))

const percentOf = (value) => (total.value > 0 ? Math.round((Number(value) / total.value) * 100) : 0)

const option = computed(() => ({
  tooltip: { ...TOOLTIP_BASE, trigger: 'item', formatter: '{b}：{c} 件（{d}%）' },
  title: {
    text: String(total.value),
    subtext: '期间入库',
    left: 'center',
    top: '34%',
    itemGap: 2,
    textStyle: { fontSize: 22, fontWeight: 600, color: '#1f2329' },
    subtextStyle: { fontSize: 11.5, color: 'rgba(31, 35, 41, 0.55)' }
  },
  series: [
    {
      type: 'pie',
      radius: ['58%', '80%'],
      center: ['50%', '50%'],
      label: { show: false },
      labelLine: { show: false },
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      data: (props.slices || []).map((item, index) => ({
        name: item.name,
        value: Number(item.value || 0),
        itemStyle: { color: palette[index % palette.length] }
      }))
    }
  ]
}))
</script>

<style scoped>
.cat-donut {
  display: flex;
  width: 100%;
  min-width: 0;
  align-items: center;
  gap: 12px;
  min-height: 100px;
}

.cat-donut-chart {
  flex: 1 1 58%;
  min-width: 0;
}

.cat-legend {
  flex: 1 1 42%;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.cat-legend-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 5px 6px;
  border-radius: var(--lf-radius);
  font-size: 12.5px;
  transition: background-color var(--lf-transition);
}

.cat-legend-row:hover {
  background: var(--lf-bg-soft);
}

.cat-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}

.cat-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--lf-text-secondary);
}

.cat-value {
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.cat-percent {
  font-size: 11.5px;
  width: 34px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.cat-empty {
  flex: 1;
  text-align: center;
  padding: 26px 16px;
}

.cat-empty-icon {
  font-size: 30px;
  color: rgba(37, 99, 235, 0.28);
  margin-bottom: 8px;
}

.cat-empty-title {
  font-size: 13px;
  color: var(--lf-text-secondary);
  margin-bottom: 4px;
}

.cat-empty p {
  font-size: 12px;
}

@media (max-width: 768px) {
  .cat-donut {
    flex-direction: column;
    align-items: stretch;
  }

  .cat-donut-chart {
    flex: none;
  }
}
</style>
