<template>
  <section class="feature-card">
    <header class="fc-head">
      <span class="fc-title">识别特征</span>
      <span v-if="hasAi" class="fc-source">
        <el-icon><MagicStick /></el-icon>AI 识别
      </span>
      <span v-else class="fc-source is-manual">
        <el-icon><EditPen /></el-icon>手动登记
      </span>
    </header>

    <template v-if="hasAi">
      <dl class="fc-facts">
        <div v-for="fact in facts" :key="fact.label" class="fc-fact">
          <dt>{{ fact.label }}</dt>
          <dd>{{ fact.value }}</dd>
        </div>
      </dl>

      <div v-if="styleChips.length || distinctChips.length" class="fc-chips">
        <span v-for="chip in styleChips" :key="'s-' + chip" class="chip">{{ chip }}</span>
        <span v-for="chip in distinctChips" :key="'d-' + chip" class="chip chip-primary">{{ chip }}</span>
      </div>

      <p v-if="features.summary" class="fc-summary">{{ features.summary }}</p>
    </template>

    <p v-else class="fc-manual-tip">
      发布者手动登记了物品信息，可辨识特征以描述与照片为准；若信息模糊，建议认领时与拾获方线下核对。
    </p>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import { EditPen, MagicStick } from '@element-plus/icons-vue'

const props = defineProps({
  // 后端 VisionResult 结构（categoryName/color/brand/model/styleFeatures/distinctFeatures/valueRange/summary）
  features: { type: Object, default: null }
})

// 任一字段有值即视为存在 AI 识别快照，避免"半空识别卡"
const hasAi = computed(() => {
  const f = props.features
  if (!f) return false
  return !!(f.categoryName || f.color || f.brand || f.model || f.valueRange || f.summary
    || f.styleFeatures?.length || f.distinctFeatures?.length)
})

const facts = computed(() => {
  const f = props.features || {}
  return [
    { label: '主色', value: f.color },
    { label: '品牌', value: f.brand },
    { label: '型号', value: f.model },
    { label: '价值区间', value: f.valueRange }
  ].filter((fact) => fact.value)
})

const styleChips = computed(() => props.features?.styleFeatures || [])
const distinctChips = computed(() => props.features?.distinctFeatures || [])
</script>

<style scoped>
.feature-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.fc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.fc-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.fc-source {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  line-height: 20px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid rgba(37, 99, 235, 0.35);
  color: var(--lf-primary);
}

.fc-source.is-manual {
  border-color: var(--lf-border);
  color: var(--lf-text-muted);
}

.fc-facts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 16px;
  margin: 0;
}

.fc-fact {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.fc-fact dt {
  font-size: 12px;
  color: var(--lf-text-muted);
}

.fc-fact dd {
  margin: 0;
  font-size: 13.5px;
  color: var(--lf-text);
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.fc-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.fc-summary {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-muted);
  padding: 8px 10px;
  border-left: 2px solid rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
  border-radius: 0 6px 6px 0;
}

.fc-manual-tip {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-muted);
}

@media (max-width: 768px) {
  .fc-facts {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
