<template>
  <section class="ph">
    <div class="ph-main">
      <div class="ph-eyebrow">
        <span class="ph-eyebrow-dot" />
        <span>校园失物招领处 · 官方服务平台</span>
      </div>
      <h1 class="ph-title">失而复得，从一次搜索开始</h1>
      <p class="ph-sub text-muted">
        拾获物品经 AI 视觉识别登记在架，寻物启事自动匹配相似招领，命中即双向站内提醒
      </p>

      <div class="ph-search">
        <el-input
          v-model="keyword"
          size="large"
          class="ph-search-input"
          clearable
          placeholder="搜索物品关键词，如 蓝牙耳机 / 校园卡 / 钥匙串"
          @keyup.enter="searchFound"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" size="large" class="ph-search-btn" @click="searchFound">
          搜索招领
        </el-button>
        <el-button size="large" class="ph-search-btn" @click="searchLost">搜寻物</el-button>
      </div>

      <div class="ph-quick">
        <span class="ph-quick-label text-muted">快捷直达</span>
        <div class="ph-quick-list">
          <button
            v-for="tag in QUICK_TAGS"
            :key="tag"
            type="button"
            class="ph-quick-tag"
            @click="goQuickTag(tag)"
          >
            {{ tag }}
          </button>
        </div>
      </div>

      <div v-if="statsLine" class="ph-stats text-muted">
        <span v-for="seg in statsLine" :key="seg.label" class="ph-stat">
          {{ seg.label }}<b>{{ seg.value }}</b>
        </span>
      </div>
    </div>

    <aside class="ph-photo">
      <button type="button" class="ph-photo-zone" @click="pickPhoto">
        <span class="ph-photo-camera">
          <el-icon :size="26"><Camera /></el-icon>
        </span>
        <span class="ph-photo-title">拍照寻物</span>
        <span class="ph-photo-desc text-muted">上传丢失物品照片，AI 识别特征，一键生成寻物启事</span>
        <span class="ph-photo-cta">
          <el-icon><Upload /></el-icon>选择物品照片
        </span>
      </button>
      <div class="ph-photo-links">
        <button type="button" class="ph-photo-link" @click="router.push('/publish/found')">
          <el-icon><Box /></el-icon>我拾到了物品
        </button>
        <span class="ph-photo-divider" />
        <button type="button" class="ph-photo-link" @click="router.push('/publish/lost')">
          <el-icon><EditPen /></el-icon>填写寻物启事
        </button>
      </div>
    </aside>

    <input
      ref="fileRef"
      type="file"
      accept="image/jpeg,image/png,image/gif,image/webp,image/bmp"
      class="ph-file-input"
      @change="onFileChange"
    />
  </section>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Camera, Upload, Box, EditPen } from '@element-plus/icons-vue'

/**
 * 门户 Hero：大搜索 + 拍照寻物 AI 入口 + 常见品类快捷直达 + 平台次级指标行
 * 快捷标签按名称匹配分类树节点（子类优先精确命中），点击带 categoryId 直达大厅筛选
 */
const props = defineProps({
  stats: { type: Object, default: null },
  categories: { type: Array, default: () => [] }
})

const emit = defineEmits(['photo'])

const router = useRouter()
const keyword = ref('')
const fileRef = ref(null)

const QUICK_TAGS = ['校园卡', '耳机', '钥匙', '雨伞', '水杯', '眼镜']

const statsLine = computed(() => {
  const stats = props.stats
  if (!stats) return null
  const segments = [
    { label: '在架招领 ', value: stats.foundOpen ?? 0 },
    { label: '寻物中 ', value: stats.lostSearching ?? 0 },
    { label: '累计归还 ', value: stats.returnedCount ?? 0 }
  ]
  if (stats.recoveryRate != null) {
    segments.push({ label: '平台找回率 ', value: `${stats.recoveryRate}%` })
  }
  segments.push({ label: '感谢评价 ', value: stats.thanksCount ?? 0 })
  return segments
})

const searchFound = () => {
  const word = keyword.value.trim()
  if (!word) {
    ElMessage.warning('请输入要搜索的物品关键词')
    return
  }
  router.push({ path: '/found', query: { keyword: word } })
}

const searchLost = () => {
  const word = keyword.value.trim()
  if (!word) {
    router.push('/lost')
    return
  }
  router.push({ path: '/lost', query: { keyword: word } })
}

const flattenNodes = (nodes, bag = []) => {
  ;(nodes || []).forEach((node) => {
    bag.push(node)
    if (node.children?.length) flattenNodes(node.children, bag)
  })
  return bag
}

const goQuickTag = (tag) => {
  const node = flattenNodes(props.categories).find((item) => item.name === tag)
  if (node) {
    router.push({ path: '/found', query: { categoryId: String(node.id) } })
    return
  }
  router.push({ path: '/found', query: { keyword: tag } })
}

const pickPhoto = () => fileRef.value?.click()

const onFileChange = (event) => {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  if (!/^image\/(jpeg|png|gif|webp|bmp)$/.test(file.type)) {
    ElMessage.error('仅支持 jpg / png / gif / webp / bmp 格式图片')
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.error('图片大小不能超过 10MB')
    return
  }
  emit('photo', file)
}
</script>

<style scoped>
.ph {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  gap: 28px;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 30px 32px 26px;
  margin-bottom: 20px;
}

/* 主区 */
.ph-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  letter-spacing: 0.5px;
}

.ph-eyebrow-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--lf-primary);
  opacity: 0.65;
}

.ph-title {
  font-size: 27px;
  font-weight: 700;
  color: var(--lf-text);
  letter-spacing: 0.5px;
  margin-top: 10px;
  line-height: 1.35;
}

.ph-sub {
  font-size: 13.5px;
  margin-top: 8px;
  max-width: 560px;
}

/* 搜索行 */
.ph-search {
  display: flex;
  gap: 10px;
  margin-top: 20px;
}

.ph-search-input {
  flex: 1;
  min-width: 0;
}

.ph-search-btn {
  flex-shrink: 0;
}

/* 快捷标签 */
.ph-quick {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 14px;
  flex-wrap: wrap;
}

.ph-quick-label {
  font-size: 12.5px;
  flex-shrink: 0;
}

.ph-quick-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.ph-quick-tag {
  padding: 3px 13px;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--lf-text-secondary);
  background: transparent;
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  cursor: pointer;
  transition: color var(--lf-transition), border-color var(--lf-transition),
    background-color var(--lf-transition);
}

.ph-quick-tag:hover {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.4);
  background: var(--lf-primary-bg);
}

/* 次级指标行（纯文本，不占卡片空间） */
.ph-stats {
  display: flex;
  gap: 22px;
  flex-wrap: wrap;
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid var(--lf-border-light);
  font-size: 12.5px;
}

.ph-stat b {
  color: var(--lf-text);
  font-weight: 600;
  margin-left: 3px;
  font-size: 13.5px;
}

/* 拍照寻物侧位 */
.ph-photo {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.ph-photo-zone {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 6px;
  padding: 26px 20px 22px;
  background: var(--lf-bg-soft);
  border: 1px dashed rgba(37, 99, 235, 0.38);
  border-radius: var(--lf-radius);
  cursor: pointer;
  transition: border-color var(--lf-transition), background-color var(--lf-transition);
}

.ph-photo-zone:hover {
  border-color: rgba(37, 99, 235, 0.6);
  background: var(--lf-primary-bg);
}

.ph-photo-camera {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: #fff;
  border: 1px solid rgba(37, 99, 235, 0.3);
  color: var(--lf-primary);
}

.ph-photo-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  margin-top: 4px;
}

.ph-photo-desc {
  font-size: 12px;
  line-height: 1.6;
}

.ph-photo-cta {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-top: 10px;
  font-size: 12.5px;
  color: var(--lf-primary);
  border: 1px solid rgba(37, 99, 235, 0.35);
  border-radius: 999px;
  padding: 3px 14px;
}

.ph-photo-links {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
}

.ph-photo-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  background: transparent;
  border: none;
  cursor: pointer;
  padding: 2px 4px;
  transition: color var(--lf-transition);
}

.ph-photo-link:hover {
  color: var(--lf-primary);
}

.ph-photo-link .el-icon {
  font-size: 13px;
  opacity: 0.7;
}

.ph-photo-divider {
  width: 1px;
  height: 12px;
  background: var(--lf-border);
}

.ph-file-input {
  display: none;
}

@container user-content (max-width: 1064px) {
  .ph {
    grid-template-columns: 1fr;
    gap: 20px;
    padding: 24px 22px;
  }

  .ph-photo-zone {
    padding: 20px 16px 18px;
  }
}

@media (max-width: 768px) {
  .ph {
    padding: 20px 16px;
    margin-bottom: 14px;
  }

  .ph-title {
    font-size: 21px;
  }

  .ph-search {
    flex-direction: column;
  }

  .ph-search-btn {
    width: 100%;
  }

  .ph-stats {
    gap: 14px 18px;
    margin-top: 14px;
    padding-top: 12px;
  }
}
</style>
