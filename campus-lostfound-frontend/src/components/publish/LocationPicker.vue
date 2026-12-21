<template>
  <div class="location-picker">
    <el-cascader
      :model-value="id"
      :options="options"
      :props="cascaderProps"
      placeholder="选择校区与具体地点"
      clearable
      filterable
      class="lp-cascader"
      @update:model-value="onCascade"
    />

    <el-input
      :model-value="detail"
      class="lp-detail"
      type="text"
      maxlength="200"
      show-word-limit
      placeholder="补充具体位置，如 三楼自习区靠窗 04 排座位"
      @update:model-value="(value) => emit('update:detail', value)"
    />

    <div v-if="campusOnly" class="lp-hint">
      <el-icon><InfoFilled /></el-icon>
      已选择校区级地点，建议进一步选择建筑/区域，帮助失主更快定位
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { InfoFilled } from '@element-plus/icons-vue'

const props = defineProps({
  id: { type: [Number, String], default: null },
  detail: { type: String, default: '' },
  options: { type: Array, default: () => [] }
})

const emit = defineEmits(['update:id', 'update:detail'])

const cascaderProps = { value: 'id', label: 'name', children: 'children', emitPath: false, checkStrictly: true }

const findNode = (nodes, targetId) => {
  for (const node of nodes) {
    if (node.id === targetId) return node
    if (node.children?.length) {
      const hit = findNode(node.children, targetId)
      if (hit) return hit
    }
  }
  return null
}

// 仅选到校区（第一级）时给出提示，引导选择到建筑/区域
const campusOnly = computed(() => {
  if (!props.id) return false
  const node = findNode(props.options, props.id)
  return !!node && node.type === 'campus'
})

const onCascade = (value) => {
  emit('update:id', value ?? null)
}
</script>

<style scoped>
.location-picker {
  display: flex;
  flex-direction: column;
  gap: 10px;
  width: 100%;
}

.lp-cascader,
.lp-detail {
  width: 100%;
}

.lp-hint {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.lp-hint .el-icon {
  font-size: 13px;
  color: rgba(37, 99, 235, 0.55);
}
</style>
