<template>
  <section class="gallery">
    <div class="gallery-stage" @touchstart="onTouchStart" @touchend="onTouchEnd">
      <el-image
        v-if="displayImages.length"
        :src="currentUrl"
        :preview-src-list="previewList"
        :initial-index="currentIndex"
        fit="cover"
        class="gallery-main"
        :alt="title"
      >
        <template #error>
          <div class="gallery-fallback">
            <el-icon><Picture /></el-icon>
          </div>
        </template>
        <template #placeholder>
          <div class="gallery-fallback is-loading">
            <el-icon class="is-turning"><Loading /></el-icon>
          </div>
        </template>
      </el-image>
      <div v-else class="gallery-empty gallery-main" role="status">
        <el-icon><Picture /></el-icon>
        <span>{{ emptyText }}</span>
      </div>

      <span v-if="displayImages.length > 1" class="gallery-counter">
        <el-icon><Picture /></el-icon>{{ currentIndex + 1 }} / {{ displayImages.length }}
      </span>

      <button
        v-if="displayImages.length > 1"
        type="button"
        class="gallery-arrow is-prev"
        aria-label="上一张"
        @click.stop="step(-1)"
      >
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <button
        v-if="displayImages.length > 1"
        type="button"
        class="gallery-arrow is-next"
        aria-label="下一张"
        @click.stop="step(1)"
      >
        <el-icon><ArrowRight /></el-icon>
      </button>
    </div>

    <div v-if="displayImages.length > 1" class="gallery-thumbs">
      <button
        v-for="(image, index) in displayImages"
        :key="image"
        type="button"
        class="gallery-thumb"
        :class="{ 'is-active': index === currentIndex }"
        @click="currentIndex = index"
      >
        <el-image :src="formatImageUrl(image)" fit="cover" class="gallery-thumb-img" lazy>
          <template #error>
            <div class="gallery-thumb-img gallery-thumb-fallback">
              <el-icon><Picture /></el-icon>
            </div>
          </template>
        </el-image>
      </button>
    </div>
  </section>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ArrowLeft, ArrowRight, Loading, Picture } from '@element-plus/icons-vue'
import { formatImageUrl } from '@/utils/url'

const props = defineProps({
  images: { type: Array, default: () => [] },
  categoryName: { type: String, default: '' },
  title: { type: String, default: '' },
  emptyText: { type: String, default: '暂无物品照片' }
})

const currentIndex = ref(0)
const touchStartX = ref(null)

// 无图是明确空态，不请求外部图库，也不把通用素材显示成物品原照。
const displayImages = computed(() => props.images.filter((image) => typeof image === 'string' && image.trim()))
watch(displayImages, (images) => {
  if (currentIndex.value >= images.length) currentIndex.value = 0
})

const previewList = computed(() => displayImages.value.map(formatImageUrl))
const currentUrl = computed(() => previewList.value[currentIndex.value] || '')

const step = (offset) => {
  const total = displayImages.value.length
  if (!total) return
  currentIndex.value = (currentIndex.value + offset + total) % total
}

// 移动端滑动切图（位移超过 40px 视为一次滑动）
const onTouchStart = (event) => {
  touchStartX.value = event.changedTouches?.[0]?.clientX ?? null
}

const onTouchEnd = (event) => {
  if (touchStartX.value === null) return
  const endX = event.changedTouches?.[0]?.clientX ?? touchStartX.value
  const delta = endX - touchStartX.value
  if (Math.abs(delta) > 40) step(delta < 0 ? 1 : -1)
  touchStartX.value = null
}
</script>

<style scoped>
.gallery {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 12px;
}

.gallery-stage {
  position: relative;
  border-radius: var(--lf-radius);
  overflow: hidden;
  background: var(--lf-bg-soft);
}

.gallery-main {
  display: block;
  width: 100%;
  aspect-ratio: 4 / 3;
  cursor: zoom-in;
}

.gallery-fallback {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: rgba(31, 35, 41, 0.24);
  font-size: 44px;
}

.gallery-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: var(--lf-text-muted);
  cursor: default;
}

.gallery-empty .el-icon {
  font-size: 44px;
  color: var(--lf-text-tertiary);
}

.is-turning {
  animation: gallery-spin 1.1s linear infinite;
}

@keyframes gallery-spin {
  to {
    transform: rotate(360deg);
  }
}

.gallery-counter {
  position: absolute;
  right: 10px;
  bottom: 10px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 0 10px;
  font-size: 12px;
  line-height: 22px;
  color: #fff;
  background: rgba(31, 35, 41, 0.55);
  border-radius: 999px;
}

.gallery-arrow {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--lf-border);
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.9);
  color: var(--lf-text-secondary);
  font-size: 15px;
  cursor: pointer;
  transition: border-color var(--lf-transition), color var(--lf-transition);
}

.gallery-arrow:hover {
  border-color: rgba(37, 99, 235, 0.4);
  color: var(--lf-primary);
}

.gallery-arrow.is-prev {
  left: 10px;
}

.gallery-arrow.is-next {
  right: 10px;
}

.gallery-thumbs {
  display: flex;
  gap: 8px;
  margin-top: 10px;
  overflow-x: auto;
  padding-bottom: 2px;
}

.gallery-thumb {
  flex: 0 0 auto;
  width: 64px;
  height: 48px;
  padding: 0;
  border: 1px solid var(--lf-border);
  border-radius: 6px;
  overflow: hidden;
  cursor: pointer;
  background: var(--lf-bg-soft);
  transition: border-color var(--lf-transition);
}

.gallery-thumb.is-active {
  border-color: var(--lf-primary);
}

.gallery-thumb-img {
  display: block;
  width: 100%;
  height: 100%;
}

.gallery-thumb-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: rgba(31, 35, 41, 0.24);
  font-size: 16px;
}

/* 移动端：箭头按钮隐藏，依赖手势滑动与缩略图切换 */
@media (max-width: 768px) {
  .gallery {
    padding: 8px;
  }

  .gallery-arrow {
    display: none;
  }

  .gallery-thumb {
    width: 56px;
    height: 42px;
  }
}
</style>
