<template>
  <section class="similar-strip">
    <header class="sm-head">
      <div class="sm-head-main">
        <h2 class="sm-title">
          {{ isFound ? '相似招领推荐' : '相似寻物推荐' }}
          <span v-if="!loading && items.length" class="sm-count">{{ items.length }} 条</span>
        </h2>
        <p class="sm-rule text-muted">同类别 · 前后 14 天内 · 同校区优先</p>
      </div>
      <el-button text type="primary" :icon="Right" @click="goHall">去{{ isFound ? '招领大厅' : '寻物大厅' }}</el-button>
    </header>

    <div v-if="loading" class="sm-scroll">
      <div v-for="index in 4" :key="index" class="sm-skeleton">
        <div class="sm-skeleton-media" />
        <div class="sm-skeleton-line is-w70" />
        <div class="sm-skeleton-line is-w90" />
      </div>
    </div>

    <div v-else-if="items.length" class="sm-scroll">
      <article v-for="item in items" :key="item.id" class="sm-card" @click="goDetail(item)">
        <div class="sm-media">
          <el-image :src="coverOf(item)" fit="cover" class="sm-img" lazy>
            <template #error>
              <div class="sm-img sm-fallback">
                <el-icon><Picture /></el-icon>
              </div>
            </template>
          </el-image>
          <span class="sm-status" :class="'tone-' + statusMetaOf(item).tone">
            {{ statusMetaOf(item).label }}
          </span>
        </div>
        <div class="sm-body">
          <span class="chip sm-chip">{{ item.categoryName || '未分类' }}</span>
          <h3 class="sm-item-title">{{ item.title }}</h3>
          <div class="sm-meta">
            <span class="sm-meta-item">
              <el-icon><Clock /></el-icon>{{ isFound ? '拾获' : '丢失' }}{{ shortTime(itemTimeOf(item)) }}
            </span>
            <span class="sm-meta-item is-ellipsis">
              <el-icon><Location /></el-icon>{{ item.locationName || '地点未填写' }}
            </span>
          </div>
        </div>
      </article>
    </div>

    <div v-else class="sm-empty">
      <el-icon><Box /></el-icon>
      <span>暂无同类别、时间相近的{{ isFound ? '在架招领' : '寻找中物品' }}，可到大厅按条件筛选</span>
    </div>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { Box, Clock, Location, Picture, Right } from '@element-plus/icons-vue'
import { formatImageUrl } from '@/utils/url'
import { getCategoryFallbackImage } from '@/utils/categoryImages'
import { foundStatusMeta, lostStatusMeta } from '@/utils/itemStatus'

const props = defineProps({
  items: { type: Array, default: () => [] },
  type: { type: String, default: 'found' },
  loading: { type: Boolean, default: false }
})

const router = useRouter()
const isFound = computed(() => props.type === 'found')

const coverOf = (item) =>
  item.coverImage ? formatImageUrl(item.coverImage) : getCategoryFallbackImage(item.categoryName)

const statusMetaOf = (item) =>
  isFound.value ? foundStatusMeta(item.status) : lostStatusMeta(item.status)

const itemTimeOf = (item) => (isFound.value ? item.pickupTime : item.lostTime)

const shortTime = (value) => (value ? String(value).slice(5, 16) : '—')

const goDetail = (item) => router.push(`/${props.type}/${item.id}`)

const goHall = () => router.push(isFound.value ? '/found' : '/lost')
</script>

<style scoped>
.similar-strip {
  margin-top: 22px;
}

.sm-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-bottom: 14px;
}

.sm-title {
  font-size: 16px;
  font-weight: 600;
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.sm-count {
  font-size: 12px;
  font-weight: 400;
  color: var(--lf-text-muted);
}

.sm-rule {
  font-size: 12px;
  margin-top: 3px;
}

.sm-scroll {
  display: flex;
  gap: 14px;
  overflow-x: auto;
  padding: 2px 2px 10px;
  scroll-snap-type: x proximity;
}

.sm-card {
  flex: 0 0 232px;
  scroll-snap-align: start;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  overflow: hidden;
  cursor: pointer;
  transition: border-color var(--lf-transition);
}

.sm-card:hover {
  border-color: rgba(37, 99, 235, 0.32);
}

.sm-media {
  position: relative;
  aspect-ratio: 16 / 10;
  background: var(--lf-bg-soft);
}

.sm-img {
  display: block;
  width: 100%;
  height: 100%;
}

.sm-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: rgba(31, 35, 41, 0.24);
  font-size: 26px;
}

.sm-status {
  position: absolute;
  top: 8px;
  right: 8px;
  font-size: 11.5px;
  line-height: 20px;
  padding: 0 9px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid var(--lf-border);
  color: var(--lf-text-muted);
  white-space: nowrap;
}

.sm-status.tone-open {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.sm-status.tone-claiming {
  color: #0e7490;
  border-color: rgba(14, 116, 144, 0.3);
}

.sm-body {
  padding: 10px 12px 12px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.sm-chip {
  align-self: flex-start;
  font-size: 11.5px;
  padding: 1px 8px;
}

.sm-item-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sm-meta {
  display: flex;
  flex-direction: column;
  gap: 3px;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.sm-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
}

.sm-meta-item .el-icon {
  font-size: 12.5px;
  opacity: 0.65;
  flex-shrink: 0;
}

.sm-meta-item.is-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sm-empty {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 26px 16px;
  font-size: 13px;
  color: var(--lf-text-muted);
  border: 1px dashed var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
}

.sm-empty .el-icon {
  font-size: 18px;
  opacity: 0.5;
}

.sm-skeleton {
  flex: 0 0 232px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding-bottom: 12px;
  overflow: hidden;
}

.sm-skeleton-media {
  aspect-ratio: 16 / 10;
  background: rgba(31, 35, 41, 0.06);
}

.sm-skeleton-line {
  height: 12px;
  margin: 10px 12px 0;
  border-radius: 6px;
  background: rgba(31, 35, 41, 0.06);
  animation: sm-pulse 1.4s ease-in-out infinite;
}

.sm-skeleton-line.is-w70 {
  width: 70%;
}

.sm-skeleton-line.is-w90 {
  width: 90%;
}

@keyframes sm-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.55; }
}

@media (max-width: 768px) {
  .sm-card,
  .sm-skeleton {
    flex-basis: 196px;
  }

  .sm-head-main {
    min-width: 0;
  }
}
</style>
