<template>
  <div class="notice-list">
    <header class="nl-header">
      <div class="nl-header-main">
        <div class="nl-title-row">
          <el-icon class="nl-title-icon"><Notification /></el-icon>
          <h1 class="nl-title">公告与通知</h1>
        </div>
        <p class="nl-subtitle text-muted">
          平台公告与失物招领处通知汇聚于此，置顶内容优先展示，点击查看完整公告
        </p>
      </div>
      <el-segmented v-model="type" :options="typeOptions" @change="switchType" />
    </header>

    <div class="nl-grid">
      <main class="nl-main">
        <ListSkeleton v-if="loading && !rows.length" variant="row" :count="5" />

        <EmptyState
          v-else-if="!rows.length"
          :icon="Notification"
          title="暂无公告"
          :description="
            type === 'staff'
              ? '招领处还没有发布通知，服务调整与证件集中招领信息会第一时间出现在这里'
              : '平台暂无公告，发布规则调整与集中招领通知会第一时间出现在这里'
          "
        />

        <template v-else>
          <ul class="nl-rows">
            <li v-for="item in rows" :key="item.id">
              <router-link :to="`/notice/${item.id}`" class="nl-row">
                <div class="nl-row__head">
                  <span class="chip" :class="item.type === 'platform' ? 'chip-primary' : ''">
                    {{ item.typeLabel }}
                  </span>
                  <el-icon v-if="item.top" class="nl-row__top" title="置顶"><Top /></el-icon>
                  <h3 class="nl-row__title">{{ item.title }}</h3>
                </div>
                <p class="nl-row__summary">{{ item.summary }}</p>
                <div class="nl-row__meta text-muted">
                  <span class="nl-row__publisher">
                    <el-avatar :size="18" :src="formatAvatarUrl(item.publisher?.avatar)">
                      <el-icon><User /></el-icon>
                    </el-avatar>
                    {{ item.publisher?.nickname || '平台' }}
                  </span>
                  <span>{{ relativeTime(item.publishTime) }}</span>
                </div>
              </router-link>
            </li>
          </ul>

          <div v-if="rows.length < total" class="nl-more">
            <el-button text :loading="loading" @click="load(true)">
              加载更多（{{ rows.length }}/{{ total }}）
            </el-button>
          </div>
        </template>
      </main>

      <aside class="nl-aside">
        <section class="nl-panel">
          <h3 class="nl-panel__title">公告速览</h3>
          <ul v-if="digest.length" class="nl-digest">
            <li v-for="item in digest" :key="item.id">
              <router-link :to="`/notice/${item.id}`" class="nl-digest__link">
                <span class="nl-digest__title">{{ item.title }}</span>
                <span class="text-muted">{{ shortDate(item.publishTime) }}</span>
              </router-link>
            </li>
          </ul>
          <p v-else class="text-muted nl-panel__foot">暂无上线公告</p>
        </section>

        <section class="nl-panel">
          <h3 class="nl-panel__title">如何收到公告</h3>
          <ul class="nl-tips">
            <li>公告上线后向全体师生推送站内消息，在线时通过实时通道即刻送达</li>
            <li>招领处通知聚焦线下服务：停办调整、证件集中招领与逾期实物处理</li>
            <li>公告下线后即刻从各页面移除，历史消息可在消息中心回溯查看</li>
          </ul>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { Notification, Top, User } from '@element-plus/icons-vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { fetchPublicNoticePage } from '@/api/notice'
import { relativeTime } from '@/utils/notifyMeta'
import { formatAvatarUrl } from '@/utils/url'

/**
 * 前台公告列表（公开）：类型分段筛选 + 行式时间列表 + 侧栏速览，加载更多分页
 */
const PAGE_SIZE = 10

const typeOptions = [
  { label: '全部', value: '' },
  { label: '平台公告', value: 'platform' },
  { label: '招领处通知', value: 'staff' }
]

const type = ref('')
const rows = ref([])
const total = ref(0)
const pageNum = ref(1)
const loading = ref(false)
const digest = ref([])

const load = async (append = false) => {
  loading.value = true
  try {
    const next = append ? pageNum.value + 1 : 1
    const res = await fetchPublicNoticePage({
      type: type.value || undefined,
      pageNum: next,
      pageSize: PAGE_SIZE
    })
    if (res.success) {
      const records = res.data?.records || []
      rows.value = append ? [...rows.value, ...records] : records
      total.value = Number(res.data?.total || 0)
      pageNum.value = next
    }
  } catch {
    // 网络异常已由拦截器统一提示
  } finally {
    loading.value = false
  }
}

const switchType = () => {
  rows.value = []
  total.value = 0
  load()
}

const loadDigest = async () => {
  try {
    const res = await fetchPublicNoticePage({ pageSize: 5 })
    if (res.success) digest.value = res.data?.records || []
  } catch {
    // 速览加载失败不影响主列表
  }
}

const shortDate = (time) => (time ? String(time).slice(0, 10) : '')

onMounted(() => {
  load()
  loadDigest()
})
</script>

<style scoped>
.notice-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.nl-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.nl-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.nl-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
  opacity: 0.85;
}

.nl-title {
  font-size: 21px;
  font-weight: 600;
  color: var(--lf-text);
}

.nl-subtitle {
  margin-top: 5px;
  font-size: 13px;
  max-width: 560px;
}

/* 双栏：列表 + 侧栏速览 */
.nl-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 288px;
  gap: 24px;
  align-items: start;
}

.nl-rows {
  list-style: none;
}

.nl-rows li + li {
  border-top: 1px solid var(--lf-border-light);
}

.nl-row {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 16px 6px;
  text-decoration: none;
  border-radius: var(--lf-radius);
  transition: background-color var(--lf-transition);
}

.nl-row:hover {
  background: var(--lf-bg-soft);
}

.nl-row__head {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.nl-row__head .chip {
  flex-shrink: 0;
}

.nl-row__top {
  color: #b45309;
  font-size: 14px;
  flex-shrink: 0;
  transform: translateY(1px);
}

.nl-row__title {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  min-width: 0;
  transition: color var(--lf-transition);
}

.nl-row:hover .nl-row__title {
  color: var(--lf-primary);
}

.nl-row__summary {
  font-size: 13px;
  line-height: 1.65;
  color: var(--lf-text-muted);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.nl-row__meta {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12px;
}

.nl-row__publisher {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.nl-more {
  display: flex;
  justify-content: center;
  padding-top: 8px;
}

/* 侧栏 */
.nl-aside {
  display: flex;
  flex-direction: column;
  gap: 16px;
  position: sticky;
  top: 12px;
}

.nl-panel {
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: #fff;
  padding: 16px 18px;
}

.nl-panel__title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
  margin-bottom: 10px;
}

.nl-panel__foot {
  font-size: 12.5px;
}

.nl-digest {
  list-style: none;
}

.nl-digest li + li {
  border-top: 1px solid var(--lf-border-light);
}

.nl-digest__link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 0;
  text-decoration: none;
}

.nl-digest__title {
  font-size: 13px;
  color: var(--lf-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transition: color var(--lf-transition);
}

.nl-digest__link:hover .nl-digest__title {
  color: var(--lf-primary);
}

.nl-digest__link span:last-child {
  font-size: 12px;
  flex-shrink: 0;
}

.nl-tips {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.nl-tips li {
  position: relative;
  padding-left: 14px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--lf-text-muted);
}

.nl-tips li::before {
  content: '';
  position: absolute;
  left: 2px;
  top: 8px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--lf-primary-light);
  opacity: 0.55;
}

@media (max-width: 992px) {
  .nl-grid {
    grid-template-columns: 1fr;
  }

  .nl-aside {
    position: static;
    flex-direction: row;
    flex-wrap: wrap;
  }

  .nl-panel {
    flex: 1 1 240px;
  }
}

@media (max-width: 768px) {
  .nl-header {
    flex-direction: column;
    align-items: stretch;
    gap: 12px;
  }

  .nl-aside {
    flex-direction: column;
  }

  .nl-row__summary {
    -webkit-line-clamp: 1;
  }
}
</style>
