<template>
  <div class="cqn" :class="{ 'cqn-horizontal': variant === 'horizontal' }">
    <div class="cqn-head">
      <span class="cqn-title">按分类浏览</span>
      <button
        v-if="selectedRootId"
        type="button"
        class="cqn-clear"
        @click="emit('select', null)"
      >
        清除
      </button>
    </div>
    <div class="cqn-list">
      <button
        type="button"
        class="cqn-item"
        :class="{ 'is-active': !selectedRootId }"
        @click="emit('select', null)"
      >
        <el-icon><Menu /></el-icon>
        <span class="cqn-name">全部</span>
        <span v-if="counts" class="cqn-count" :title="countTitle">{{ loading ? '—' : allCount }}</span>
      </button>
      <button
        v-for="node in roots"
        :key="node.id"
        type="button"
        class="cqn-item"
        :class="{ 'is-active': selectedRootId === node.id }"
        @click="emit('select', selectedRootId === node.id ? null : node.id)"
      >
        <el-icon><component :is="iconOf(node)" /></el-icon>
        <span class="cqn-name">{{ node.name }}</span>
        <span v-if="counts" class="cqn-count" :title="countTitle">{{ loading ? '—' : countOf(node) }}</span>
      </button>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Menu } from '@element-plus/icons-vue'
import { getCategoryIcon } from '@/utils/categoryIcons'

const props = defineProps({
  tree: { type: Array, default: () => [] },
  counts: { type: Object, default: null },
  loading: { type: Boolean, default: false },
  selected: { type: [Number, String], default: null },
  variant: { type: String, default: 'vertical' }
})

const emit = defineEmits(['select'])

const roots = computed(() => props.tree)
const countTitle = '符合当前关键词、地点和时间条件的信息数，包含下属分类'
const countOf = (node) => Number(props.counts?.[node.id] || 0) +
  (node.children || []).reduce((sum, child) => sum + countOf(child), 0)
const allCount = computed(() => Object.values(props.counts || {}).reduce((sum, value) => sum + Number(value), 0))

// 选中子类时高亮其所属大类
const selectedRootId = computed(() => {
  if (!props.selected) return null
  const id = Number(props.selected)
  const root = props.tree.find(
    (node) => node.id === id || node.children?.some((child) => child.id === id)
  )
  return root ? root.id : null
})

const iconOf = (node) => getCategoryIcon(node.name)
</script>

<style scoped>
.cqn-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.cqn-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.cqn-clear {
  border: none;
  background: transparent;
  font-size: 12px;
  color: var(--lf-primary);
  cursor: pointer;
  padding: 0;
}

.cqn-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.cqn-item {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  border: none;
  background: transparent;
  border-radius: var(--lf-radius);
  padding: 7px 10px;
  font-size: 13.5px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: background-color var(--lf-transition), color var(--lf-transition);
  text-align: left;
}

.cqn-item .el-icon {
  font-size: 15px;
  opacity: 0.7;
  flex-shrink: 0;
}

.cqn-item:hover {
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
}

.cqn-item.is-active {
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
}

.cqn-item.is-active .el-icon {
  opacity: 1;
}

.cqn-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cqn-count {
  font-size: 11.5px;
  color: var(--lf-text-muted);
  flex-shrink: 0;
}

/* 横向变体：移动端置于内容区上方，横向滚动 */
.cqn.cqn-horizontal {
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: #fff;
  padding: 10px 12px;
  margin-bottom: 14px;
}

.cqn-horizontal .cqn-head {
  display: none;
}

.cqn-horizontal .cqn-list {
  flex-direction: row;
  gap: 8px;
  overflow-x: auto;
  scrollbar-width: none;
}

.cqn-horizontal .cqn-list::-webkit-scrollbar {
  display: none;
}

.cqn-horizontal .cqn-item {
  width: auto;
  flex-shrink: 0;
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  padding: 4px 13px;
}

.cqn-horizontal .cqn-item.is-active {
  border-color: rgba(37, 99, 235, 0.35);
}

.cqn-horizontal .cqn-count {
  display: none;
}
</style>
