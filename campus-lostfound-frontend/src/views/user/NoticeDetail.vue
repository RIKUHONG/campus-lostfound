<template>
  <div class="notice-detail">
    <div class="nd-back">
      <router-link to="/notice" class="nd-back__link">
        <el-icon><ArrowLeft /></el-icon>
        返回公告列表
      </router-link>
    </div>

    <ListSkeleton v-if="loading" variant="row" :count="4" />

    <EmptyState
      v-else-if="!notice"
      :icon="Notification"
      title="公告不存在或已下线"
      description="该公告可能已被管理员下线或删除，可返回公告列表查看其他内容"
      action-text="返回公告列表"
      :action-icon="ArrowLeft"
      @action="router.push('/notice')"
    />

    <template v-else>
      <article class="nd-article">
        <header class="nd-head">
          <div class="nd-tags">
            <span class="chip" :class="notice.type === 'platform' ? 'chip-primary' : ''">
              {{ notice.typeLabel }}
            </span>
            <span v-if="notice.top" class="chip">置顶</span>
          </div>
          <h1 class="nd-title">{{ notice.title }}</h1>
          <div class="nd-meta text-muted">
            <span class="nd-publisher">
              <el-avatar :size="22" :src="formatAvatarUrl(notice.publisher?.avatar)">
                <el-icon><User /></el-icon>
              </el-avatar>
              {{ notice.publisher?.nickname || '平台' }}
            </span>
            <span v-if="notice.publishTime">发布于 {{ notice.publishTime }}</span>
            <span v-if="updatedRecently">最近更新 {{ notice.updateTime }}</span>
          </div>
        </header>

        <!-- 正文为后台富文本，入库前后端已 Jsoup 白名单清洗，渲染前再过 DOMPurify 双保险 -->
        <div class="nd-content" v-html="safeContent" />
      </article>

      <section class="nd-more">
        <div class="nd-more__head">
          <h3 class="nd-more__title">其他公告</h3>
          <router-link to="/notice" class="nd-more__all">全部公告</router-link>
        </div>
        <ul v-if="others.length" class="nd-more__list">
          <li v-for="item in others" :key="item.id">
            <router-link :to="`/notice/${item.id}`" class="nd-more__link">
              <span class="nd-more__name">{{ item.title }}</span>
              <span class="text-muted">{{ String(item.publishTime || '').slice(0, 10) }}</span>
            </router-link>
          </li>
        </ul>
        <p v-else class="text-muted nd-more__empty">暂无其他公告</p>
      </section>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import DOMPurify from 'dompurify'
import { ArrowLeft, Notification, User } from '@element-plus/icons-vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { fetchPublicNoticeDetail, fetchPublicNoticePage } from '@/api/notice'
import { formatAvatarUrl } from '@/utils/url'

/**
 * 前台公告详情：富文本正文（Jsoup + DOMPurify 双重清洗）、发布信息与相关公告
 */
const route = useRoute()
const router = useRouter()

const notice = ref(null)
const others = ref([])
const loading = ref(false)

const safeContent = computed(() => (notice.value?.content ? DOMPurify.sanitize(notice.value.content) : ''))

/** 发布后短时间内有更新才提示“最近更新”，避免与发布时间几乎相同的时间重复展示 */
const updatedRecently = computed(() => {
  const n = notice.value
  if (!n?.updateTime || !n?.publishTime) return false
  return n.updateTime.slice(0, 10) !== n.publishTime.slice(0, 10)
})

const load = async (id) => {
  loading.value = true
  notice.value = null
  others.value = []
  try {
    const res = await fetchPublicNoticeDetail(id)
    if (res.success) {
      notice.value = res.data
      const page = await fetchPublicNoticePage({ pageSize: 4 })
      if (page.success) {
        others.value = (page.data?.records || []).filter((item) => item.id !== Number(id)).slice(0, 3)
      }
    }
  } catch {
    // 拦截器已提示错误原因，此处仅收敛为空态展示
  } finally {
    loading.value = false
  }
}

onMounted(() => load(route.params.id))

watch(
  () => route.params.id,
  (id) => {
    if (id && route.name === 'notice-detail') load(id)
  }
)
</script>

<style scoped>
.notice-detail {
  display: flex;
  flex-direction: column;
  gap: 18px;
  max-width: 860px;
  margin: 0 auto;
}

.nd-back {
  display: flex;
}

.nd-back__link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13px;
  color: var(--lf-text-muted);
  text-decoration: none;
  transition: color var(--lf-transition);
}

.nd-back__link:hover {
  color: var(--lf-primary);
}

.nd-article {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 32px 40px 36px;
}

.nd-head {
  padding-bottom: 18px;
  border-bottom: 1px solid var(--lf-border-light);
}

.nd-tags {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.nd-title {
  font-size: 23px;
  font-weight: 600;
  line-height: 1.45;
  color: var(--lf-text);
}

.nd-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 16px;
  margin-top: 12px;
  font-size: 12.5px;
}

.nd-publisher {
  display: inline-flex;
  align-items: center;
  gap: 7px;
}

/* 富文本正文排版 */
.nd-content {
  padding-top: 22px;
  font-size: 14.5px;
  line-height: 1.85;
  color: var(--lf-text-secondary);
  word-break: break-word;
}

.nd-content :deep(p) {
  margin: 0 0 12px;
}

.nd-content :deep(h1),
.nd-content :deep(h2),
.nd-content :deep(h3),
.nd-content :deep(h4) {
  margin: 20px 0 10px;
  font-weight: 600;
  color: var(--lf-text);
  line-height: 1.5;
}

.nd-content :deep(h2) {
  font-size: 18px;
}

.nd-content :deep(h3) {
  font-size: 16px;
}

.nd-content :deep(ul),
.nd-content :deep(ol) {
  margin: 0 0 12px;
  padding-left: 22px;
}

.nd-content :deep(li) {
  margin-bottom: 5px;
}

.nd-content :deep(img) {
  max-width: 100%;
  border-radius: 8px;
  margin: 6px 0;
}

.nd-content :deep(a) {
  color: var(--lf-primary);
  text-decoration: none;
}

.nd-content :deep(a:hover) {
  text-decoration: underline;
}

.nd-content :deep(blockquote) {
  margin: 12px 0;
  padding: 8px 14px;
  border-left: 3px solid rgba(37, 99, 235, 0.35);
  border-radius: 0 8px 8px 0;
  background: var(--lf-bg-soft);
  color: var(--lf-text-muted);
}

.nd-content :deep(table) {
  width: 100%;
  border-collapse: collapse;
  margin: 12px 0;
  font-size: 13.5px;
}

.nd-content :deep(th),
.nd-content :deep(td) {
  border: 1px solid var(--lf-border);
  padding: 8px 12px;
  text-align: left;
}

.nd-content :deep(th) {
  background: var(--lf-bg-soft);
  color: var(--lf-text);
  font-weight: 600;
}

.nd-content :deep(code) {
  background: var(--lf-bg-soft);
  border: 1px solid var(--lf-border-light);
  border-radius: 4px;
  padding: 1px 6px;
  font-size: 13px;
}

.nd-content :deep(pre) {
  background: var(--lf-bg-soft);
  border: 1px solid var(--lf-border-light);
  border-radius: 8px;
  padding: 12px 14px;
  overflow-x: auto;
  margin: 12px 0;
}

.nd-content :deep(pre code) {
  background: transparent;
  border: none;
  padding: 0;
}

/* 相关公告 */
.nd-more {
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: #fff;
  padding: 16px 20px;
}

.nd-more__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--lf-border-light);
}

.nd-more__title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
}

.nd-more__all {
  font-size: 12.5px;
  color: var(--lf-text-muted);
  text-decoration: none;
  transition: color var(--lf-transition);
}

.nd-more__all:hover {
  color: var(--lf-primary);
}

.nd-more__list {
  list-style: none;
}

.nd-more__list li + li {
  border-top: 1px solid var(--lf-border-light);
}

.nd-more__link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 0;
  text-decoration: none;
}

.nd-more__name {
  font-size: 13.5px;
  color: var(--lf-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transition: color var(--lf-transition);
}

.nd-more__link:hover .nd-more__name {
  color: var(--lf-primary);
}

.nd-more__link span:last-child {
  font-size: 12px;
  flex-shrink: 0;
}

.nd-more__empty {
  font-size: 12.5px;
  padding-top: 12px;
}

@media (max-width: 768px) {
  .nd-article {
    padding: 22px 18px 26px;
  }

  .nd-title {
    font-size: 19px;
  }

  .nd-content {
    font-size: 14px;
  }
}
</style>
