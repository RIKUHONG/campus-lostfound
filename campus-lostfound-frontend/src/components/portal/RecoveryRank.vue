<template>
  <PortalSection
    title="高找回率分类"
    hint="按归还率统计 · TOP5"
    more-to="/found"
    more-text="看全部"
    plain
    class="b-rank"
  >
    <ListSkeleton v-if="loading" variant="row" :count="4" />
    <EmptyState
      v-else-if="!ranks.length"
      title="暂无统计数据"
      description="有物品完成归还后，这里将展示各分类的找回率"
    />
    <ul v-else class="rr-list">
      <li
        v-for="(row, index) in ranks"
        :key="row.categoryId"
        class="rr-row"
        @click="goCategory(row)"
      >
        <span class="rr-no" :class="{ 'is-top': index < 3 }">{{ String(index + 1).padStart(2, '0') }}</span>
        <div class="rr-main">
          <div class="rr-line">
            <span class="rr-name">{{ row.name }}</span>
            <span class="rr-rate">{{ row.rate }}%</span>
          </div>
          <div class="rr-track">
            <div class="rr-bar" :style="{ width: Math.min(100, row.rate) + '%' }" />
          </div>
          <span class="rr-sub text-muted">{{ row.returned }}/{{ row.total }} 件已归还</span>
        </div>
      </li>
    </ul>
  </PortalSection>
</template>

<script setup>
import { useRouter } from 'vue-router'
import PortalSection from './PortalSection.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'

/**
 * 高找回率分类榜 TOP5：与管理端看板同源同口径（审核通过存续集合），点击带分类进大厅
 */
defineProps({
  ranks: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const router = useRouter()

const goCategory = (row) => {
  router.push({ path: '/found', query: { categoryId: String(row.categoryId) } })
}
</script>

<style scoped>
.rr-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.rr-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 9px 8px;
  border-radius: var(--lf-radius);
  cursor: pointer;
  transition: background-color var(--lf-transition);
}

.rr-row:hover {
  background: #fff;
  box-shadow: inset 0 0 0 1px var(--lf-border-light);
}

.rr-no {
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--lf-text-muted);
  opacity: 0.7;
  line-height: 22px;
}

.rr-no.is-top {
  color: var(--lf-primary);
  opacity: 1;
}

.rr-main {
  flex: 1;
  min-width: 0;
}

.rr-line {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.rr-name {
  font-size: 13.5px;
  color: var(--lf-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rr-rate {
  font-size: 14px;
  font-weight: 600;
  color: var(--lf-primary);
  font-variant-numeric: tabular-nums;
  flex-shrink: 0;
}

.rr-track {
  height: 4px;
  border-radius: 2px;
  background: var(--lf-primary-bg);
  margin-top: 6px;
  overflow: hidden;
}

.rr-bar {
  height: 100%;
  border-radius: 2px;
  background: var(--lf-primary);
  opacity: 0.75;
  transition: width 0.4s ease-out;
}

.rr-sub {
  font-size: 11.5px;
  margin-top: 4px;
  display: inline-block;
}
</style>
