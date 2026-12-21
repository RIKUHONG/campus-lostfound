<template>
  <PortalSection
    title="最新寻物启事"
    hint="失主正在急寻，看一眼或许就能帮上忙"
    more-to="/lost"
    more-text="全部启事"
    class="b-lost"
  >
    <ListSkeleton v-if="loading" variant="row" :count="4" />
    <EmptyState
      v-else-if="!items.length"
      title="暂无寻物启事"
      description="丢失物品的师生会在这里发布寻找信息"
    />
    <ul v-else class="ll-list">
      <li v-for="item in items" :key="item.id" class="ll-row" @click="goDetail(item)">
        <div class="ll-thumb">
          <el-image :src="coverUrl(item)" fit="cover" class="ll-img" lazy>
            <template #error>
              <div class="ll-img ll-fallback"><el-icon><Picture /></el-icon></div>
            </template>
          </el-image>
        </div>
        <div class="ll-info">
          <div class="ll-line1">
            <span class="ll-title">{{ item.title }}</span>
            <span class="chip">{{ shortCategory(item.categoryName) }}</span>
          </div>
          <p class="ll-summary">{{ item.summary || '暂无描述' }}</p>
          <div class="ll-meta text-muted">
            <span class="ll-meta-item">
              <el-icon><Clock /></el-icon>丢失于 {{ shortTime(item.lostTime) }}
            </span>
            <span class="ll-meta-item is-ellipsis">
              <el-icon><Location /></el-icon>{{ item.locationName || '未填写地点' }}
            </span>
            <span v-if="lostDays(item) > 0" class="ll-days" :class="{ 'is-urgent': lostDays(item) > 7 }">
              已丢失 {{ lostDays(item) }} 天
            </span>
          </div>
        </div>
        <el-icon class="ll-arrow"><ArrowRight /></el-icon>
      </li>
    </ul>
  </PortalSection>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { Picture, Clock, Location, ArrowRight } from '@element-plus/icons-vue'
import PortalSection from './PortalSection.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { formatImageUrl } from '@/utils/url'
import { getCategoryFallbackImage } from '@/utils/categoryImages'

/**
 * 最新寻物启事紧凑列表（6 条）：行式布局突出丢失时间与地点，整行点击进详情
 */
defineProps({
  items: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const router = useRouter()

const coverUrl = (item) =>
  item.coverImage ? formatImageUrl(item.coverImage) : getCategoryFallbackImage(item.categoryName)

const shortCategory = (name) => (name ? name.split('-').pop() : '未分类')

const shortTime = (value) => (value ? String(value).slice(5, 16) : '—')

const lostDays = (item) => {
  if (!item.lostTime) return 0
  const lost = new Date(String(item.lostTime).replace(/-/g, '/'))
  return Math.max(0, Math.floor((Date.now() - lost.getTime()) / 86400000))
}

const goDetail = (item) => {
  router.push(`/lost/${item.id}`)
}
</script>

<style scoped>
.ll-list {
  display: flex;
  flex-direction: column;
}

.ll-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 2px;
  cursor: pointer;
  transition: background-color var(--lf-transition);
}

.ll-row + .ll-row {
  border-top: 1px solid var(--lf-border-light);
}

.ll-row:hover {
  background: rgba(37, 99, 235, 0.03);
}

.ll-row:hover .ll-title {
  color: var(--lf-primary);
}

.ll-thumb {
  flex-shrink: 0;
}

.ll-img {
  width: 52px;
  height: 52px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.ll-fallback {
  background: var(--lf-bg-soft);
  color: var(--lf-text-muted);
  font-size: 18px;
}

.ll-info {
  flex: 1;
  min-width: 0;
}

.ll-line1 {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.ll-title {
  font-size: 14px;
  font-weight: 500;
  color: var(--lf-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transition: color var(--lf-transition);
}

.ll-summary {
  font-size: 12.5px;
  color: var(--lf-text-muted);
  margin-top: 3px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ll-meta {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 4px;
  font-size: 12px;
  min-width: 0;
}

.ll-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.ll-meta-item .el-icon {
  font-size: 12px;
  opacity: 0.7;
}

.ll-meta-item.is-ellipsis {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.ll-days {
  flex-shrink: 0;
  font-size: 11.5px;
  color: var(--lf-text-muted);
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  padding: 0 8px;
  line-height: 18px;
}

.ll-days.is-urgent {
  color: #b45309;
  border-color: rgba(180, 83, 9, 0.35);
}

.ll-arrow {
  flex-shrink: 0;
  font-size: 14px;
  color: var(--lf-text-muted);
  opacity: 0;
  transform: translateX(-4px);
  transition: opacity var(--lf-transition), transform var(--lf-transition);
}

.ll-row:hover .ll-arrow {
  opacity: 0.8;
  transform: translateX(0);
}

@media (max-width: 768px) {
  .ll-summary {
    display: none;
  }

  .ll-meta {
    gap: 10px;
    flex-wrap: wrap;
  }
}
</style>
