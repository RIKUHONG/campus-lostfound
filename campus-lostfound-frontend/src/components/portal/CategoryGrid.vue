<template>
  <PortalSection title="按分类找一找" hint="点击直达招领大厅" more-to="/found" more-text="全部分类" class="b-cat">
    <div class="cg-grid">
      <button
        v-for="node in topCategories"
        :key="node.id"
        type="button"
        class="cg-item"
        @click="goCategory(node)"
      >
        <span class="cg-icon">
          <el-icon :size="18"><component :is="getCategoryIcon(node.name)" /></el-icon>
        </span>
        <span class="cg-name">{{ node.name }}</span>
        <span v-if="node.children?.length" class="cg-sub text-muted">{{ node.children.length }} 个子类</span>
      </button>
    </div>
  </PortalSection>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import PortalSection from './PortalSection.vue'
import { getCategoryIcon } from '@/utils/categoryIcons'

/**
 * 分类快捷入口宫格：分类字典驱动取启用大类，线性图标 + 名称，点击带 categoryId 进大厅
 */
const props = defineProps({
  categories: { type: Array, default: () => [] }
})

const router = useRouter()

const topCategories = computed(() => (props.categories || []).filter((node) => node.status !== 0))

const goCategory = (node) => {
  router.push({ path: '/found', query: { categoryId: String(node.id) } })
}
</script>

<style scoped>
.cg-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.cg-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  padding: 13px 6px 11px;
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--lf-radius);
  cursor: pointer;
  transition: background-color var(--lf-transition), border-color var(--lf-transition);
}

.cg-item:hover {
  background: var(--lf-primary-bg);
  border-color: rgba(37, 99, 235, 0.22);
}

.cg-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 10px;
  border: 1px solid var(--lf-border-light);
  background: #fff;
  color: var(--lf-primary);
  opacity: 0.85;
}

.cg-name {
  font-size: 13px;
  color: var(--lf-text);
  margin-top: 4px;
}

.cg-sub {
  font-size: 11px;
  line-height: 1.2;
}

@media (max-width: 768px) {
  .cg-grid {
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 6px;
  }

  .cg-item {
    padding: 10px 4px 9px;
  }

  .cg-sub {
    display: none;
  }
}
</style>
