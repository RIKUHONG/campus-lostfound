<template>
  <PortalSection
    title="最新拾获招领"
    :hint="hint"
    more-to="/found"
    more-text="进招领大厅"
    class="b-found"
  >
    <ListSkeleton v-if="loading" variant="card" :count="4" class="fg-grid" />
    <EmptyState
      v-else-if="!items.length"
      title="暂无在架招领"
      description="拾获物品审核通过后将第一时间展示在这里"
    />
    <div v-else class="fg-grid">
      <ItemCard v-for="item in items" :key="item.id" :item="item" type="found" compact />
    </div>
  </PortalSection>
</template>

<script setup>
import { computed } from 'vue'
import PortalSection from './PortalSection.vue'
import ItemCard from '@/components/hall/ItemCard.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'

/**
 * 最新拾获招领网格（8 条）：紧凑缩略图，根据区块可用宽度切换三列或两列。
 */
const props = defineProps({
  items: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const hint = computed(() => (props.items.length ? `最近更新 ${props.items.length} 条在架招领` : ''))
</script>

<style scoped>
.b-found {
  container: found-section / inline-size;
}

.fg-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

@container found-section (min-width: 720px) {
  .fg-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .fg-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }
}
</style>
