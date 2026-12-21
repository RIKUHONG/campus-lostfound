<template>
  <nav class="type-rail">
    <div class="rail-scroll">
      <button
        type="button"
        class="rail-item"
        :class="{ 'is-active': !modelValue }"
        @click="emit('update:modelValue', '')"
      >
        <el-icon :size="15"><Bell /></el-icon>
        <span class="rail-label">全部消息</span>
        <span v-if="unreadTotal > 0" class="rail-count">{{ unreadTotal > 99 ? '99+' : unreadTotal }}</span>
      </button>

      <button
        v-for="meta in NOTIFY_TYPES"
        :key="meta.value"
        type="button"
        class="rail-item"
        :class="{ 'is-active': modelValue === meta.value }"
        @click="emit('update:modelValue', meta.value)"
      >
        <el-icon :size="15"><component :is="meta.icon" /></el-icon>
        <span class="rail-label">{{ meta.label }}</span>
        <span v-if="unreadOf(meta.value) > 0" class="rail-count">
          {{ unreadOf(meta.value) > 99 ? '99+' : unreadOf(meta.value) }}
        </span>
      </button>
    </div>

    <div class="rail-filter">
      <el-checkbox v-model="onlyUnreadProxy" size="small">仅看未读</el-checkbox>
      <p class="rail-hint text-muted">{{ activeDesc }}</p>
    </div>
  </nav>
</template>

<script setup>
import { computed } from 'vue'
import { Bell } from '@element-plus/icons-vue'
import { NOTIFY_TYPES } from '@/utils/notifyMeta'

const props = defineProps({
  modelValue: { type: String, default: '' },
  onlyUnread: { type: Boolean, default: false },
  unreadTotal: { type: Number, default: 0 },
  unreadByType: { type: Object, default: () => ({}) }
})

const emit = defineEmits(['update:modelValue', 'update:onlyUnread'])

const onlyUnreadProxy = computed({
  get: () => props.onlyUnread,
  set: (value) => emit('update:onlyUnread', value)
})

const unreadOf = (type) => Number(props.unreadByType?.[type]) || 0

const activeDesc = computed(() => {
  const meta = NOTIFY_TYPES.find((item) => item.value === props.modelValue)
  return meta ? meta.desc : '审核结果、匹配命中、认领与归还动态统一汇总在这里'
})
</script>

<style scoped>
.type-rail {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.rail-scroll {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.rail-item {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: var(--lf-radius, 8px);
  background: transparent;
  color: var(--lf-text-secondary, #4e5561);
  font-size: 13.5px;
  cursor: pointer;
  text-align: left;
  transition: background-color var(--lf-transition, 180ms ease-out), color var(--lf-transition, 180ms ease-out);
}

.rail-item:hover {
  background: var(--lf-primary-bg, rgba(37, 99, 235, 0.06));
  color: var(--lf-primary, #2563eb);
}

.rail-item.is-active {
  background: var(--lf-primary-bg, rgba(37, 99, 235, 0.06));
  color: var(--lf-primary, #2563eb);
  font-weight: 600;
}

.rail-label {
  flex: 1;
  white-space: nowrap;
}

.rail-count {
  min-width: 20px;
  padding: 0 6px;
  height: 18px;
  border-radius: 9px;
  background: rgba(37, 99, 235, 0.1);
  color: var(--lf-primary, #2563eb);
  font-size: 11.5px;
  font-weight: 600;
  line-height: 18px;
  text-align: center;
  box-sizing: border-box;
}

.rail-filter {
  padding: 12px 10px 0;
  border-top: 1px solid var(--lf-border-light, rgba(31, 35, 41, 0.08));
}

.rail-hint {
  margin: 8px 0 0;
  font-size: 12.5px;
  line-height: 1.7;
}

@media (max-width: 768px) {
  .rail-scroll {
    flex-direction: row;
    overflow-x: auto;
    padding-bottom: 4px;
  }

  .rail-item {
    width: auto;
    flex-shrink: 0;
    border: 1px solid var(--lf-border-light, rgba(31, 35, 41, 0.08));
    border-radius: 999px;
    padding: 5px 12px;
    font-size: 13px;
  }

  .rail-item.is-active {
    border-color: rgba(37, 99, 235, 0.35);
  }

  /* 移动端筛选入口由列表工具栏的"仅看未读"承担，rail 内不再重复展示 */
  .rail-filter :deep(.el-checkbox) {
    display: none;
  }

  .rail-filter {
    padding-top: 8px;
  }

  .rail-hint {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
}
</style>
