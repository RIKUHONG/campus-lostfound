<template>
  <article class="ic-card" :class="{ 'is-compact': compact }" @click="goDetail">
    <div class="ic-media">
      <el-image :src="coverUrl" :fit="compact ? 'contain' : 'cover'" lazy class="ic-img">
        <template #error>
          <div class="ic-img ic-fallback">
            <el-icon><Picture /></el-icon>
          </div>
        </template>
      </el-image>
      <span v-if="(item.imageCount || 0) > 1" class="ic-badge ic-count">
        <el-icon><Picture /></el-icon>{{ item.imageCount }}
      </span>
      <span v-if="isStaffSource" class="ic-badge ic-depot">招领处代管</span>
      <span class="ic-badge ic-status" :class="'tone-' + statusMeta.tone">{{ statusMeta.label }}</span>
    </div>

    <div class="ic-body">
      <div class="ic-chips">
        <span class="chip">{{ item.categoryName || '未分类' }}</span>
        <span v-if="item.sensitive" class="chip">证件卡类</span>
      </div>
      <h3 class="ic-title">{{ item.title }}</h3>
      <p v-if="item.summary" class="ic-summary">{{ item.summary }}</p>
      <div class="ic-meta">
        <span class="ic-meta-item">
          <el-icon><Clock /></el-icon>{{ isFound ? '拾获于' : '丢失于' }}{{ shortTime(itemTime) }}
        </span>
        <span class="ic-meta-item is-ellipsis">
          <el-icon><Location /></el-icon>{{ locationText }}
        </span>
      </div>
      <div class="ic-foot">
        <span class="text-muted">
          <el-icon><View /></el-icon>{{ item.viewCount || 0 }} 次浏览
        </span>
        <span v-if="isFound" class="text-muted">发布于 {{ shortDate(item.createTime) }}</span>
        <span v-else class="ic-days" :class="{ 'is-urgent': lostDays > 7 }">{{ lostDaysText }}</span>
      </div>
    </div>
  </article>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { Picture, Clock, Location, View } from '@element-plus/icons-vue'
import { formatImageUrl } from '@/utils/url'
import { getCategoryFallbackImage } from '@/utils/categoryImages'
import { foundStatusMeta, lostStatusMeta } from '@/utils/itemStatus'

const props = defineProps({
  item: { type: Object, required: true },
  type: { type: String, default: 'found' },
  compact: { type: Boolean, default: false }
})

const router = useRouter()
const isFound = computed(() => props.type === 'found')
const itemTime = computed(() => (isFound.value ? props.item.pickupTime : props.item.lostTime))
const statusMeta = computed(() =>
  isFound.value ? foundStatusMeta(props.item.status) : lostStatusMeta(props.item.status)
)
const isStaffSource = computed(() => isFound.value && props.item.source === 'staff')

const coverUrl = computed(() =>
  props.item.coverImage
    ? formatImageUrl(props.item.coverImage)
    : getCategoryFallbackImage(props.item.categoryName)
)

const locationText = computed(() => {
  const name = props.item.locationName || '未填写地点'
  return props.item.locationDetail ? `${name} · ${props.item.locationDetail}` : name
})

const lostDays = computed(() => {
  if (isFound.value || !props.item.lostTime) return 0
  const lost = new Date(String(props.item.lostTime).replace(/-/g, '/'))
  return Math.max(0, Math.floor((Date.now() - lost.getTime()) / 86400000))
})

const lostDaysText = computed(() => (lostDays.value === 0 ? '今天丢失' : `已丢失 ${lostDays.value} 天`))

const shortTime = (value) => (value ? String(value).slice(5, 16) : '—')
const shortDate = (value) => (value ? String(value).slice(5, 10) : '')

const goDetail = () => {
  router.push(`/${props.type}/${props.item.id}`)
}
</script>

<style scoped>
.ic-card {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  overflow: hidden;
  cursor: pointer;
  transition: border-color var(--lf-transition);
  display: flex;
  flex-direction: column;
}

.ic-card:hover {
  border-color: rgba(37, 99, 235, 0.32);
}

/* 媒体区 */
.ic-media {
  position: relative;
  aspect-ratio: 16 / 10;
  flex-shrink: 0;
  overflow: hidden;
  background: var(--lf-bg-soft);
}

.ic-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  display: block;
}

.ic-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: rgba(31, 35, 41, 0.28);
  font-size: 30px;
}

.ic-badge {
  position: absolute;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 12px;
  line-height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  white-space: nowrap;
}

.ic-badge .el-icon {
  font-size: 12px;
}

.ic-count {
  top: 8px;
  left: 8px;
  color: #fff;
  background: rgba(31, 35, 41, 0.55);
}

.ic-depot {
  bottom: 8px;
  left: 8px;
  color: var(--lf-text-secondary);
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid var(--lf-border);
}

.ic-status {
  top: 8px;
  right: 8px;
  background: rgba(255, 255, 255, 0.92);
  color: var(--lf-text-muted);
  border: 1px solid var(--lf-border);
}

.ic-status.tone-open {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.ic-status.tone-claiming {
  color: #0e7490;
  border-color: rgba(14, 116, 144, 0.3);
}

/* 内容区 */
.ic-body {
  padding: 12px 14px 13px;
  display: flex;
  flex-direction: column;
  gap: 7px;
  flex: 1;
}

.ic-chips {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.ic-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ic-summary {
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--lf-text-muted);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.ic-meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
}

.ic-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
}

.ic-meta-item.is-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ic-meta-item .el-icon {
  font-size: 13px;
  opacity: 0.65;
  flex-shrink: 0;
}

.ic-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  margin-top: auto;
  padding-top: 9px;
  border-top: 1px solid var(--lf-border-light);
}

.ic-foot .text-muted {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.ic-foot .el-icon {
  font-size: 13px;
  opacity: 0.65;
}

.ic-days {
  color: var(--lf-text-muted);
  flex-shrink: 0;
}

.ic-days.is-urgent {
  color: #b45309;
}

/* 首页以缩略图呈现，完整保留物品轮廓，为标题和地点腾出空间。 */
.is-compact .ic-media {
  height: 144px;
  aspect-ratio: auto;
}

.is-compact .ic-body {
  padding: 10px 12px;
  gap: 6px;
}

.is-compact .ic-title { font-size: 14px; }
.is-compact .ic-summary { -webkit-line-clamp: 1; }
.is-compact .ic-foot { flex-wrap: wrap; gap: 4px 8px; }

@media (max-width: 768px) {
  .is-compact .ic-media { height: 120px; }
  .is-compact .ic-body { padding: 10px; }
}
</style>
