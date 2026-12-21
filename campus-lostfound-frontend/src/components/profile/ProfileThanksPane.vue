<template>
  <div class="pt-pane">
    <header class="pane-head">
      <div class="pane-head__main">
        <h2 class="pane-head__title">我的感谢</h2>
        <p class="pane-head__sub text-muted">归还完成后的双向致谢记录，优质感谢有机会登上感谢墙精选</p>
      </div>
      <div class="pt-brief text-muted">
        <span>发出 {{ totalOf('sent') }} 条</span>
        <span class="pt-brief__dot"></span>
        <span>收到 {{ totalOf('received') }} 条</span>
        <span v-if="featuredCount" class="pt-brief__dot"></span>
        <span v-if="featuredCount">精选 {{ featuredCount }} 条</span>
      </div>
    </header>

    <div class="pt-card">
    <div class="pt-toolbar">
      <el-segmented v-model="direction" :options="DIRECTION_OPTIONS" @change="switchDirection" />
    </div>

    <div v-loading="active.loading" class="pt-list">
      <div v-if="!active.loading && !active.rows.length" class="pt-empty">
        <el-icon class="pt-empty-icon"><Present /></el-icon>
        <div class="pt-empty-text text-muted">
          {{ direction === 'sent'
            ? '还没有送出过感谢，归还完成后可在认领中心对拾获方致谢'
            : '暂未收到感谢，帮助他人找回物品后会收到对方的致谢' }}
        </div>
        <el-button v-if="direction === 'sent'" type="primary" text @click="goClaimCenter">去认领中心</el-button>
      </div>

      <article v-for="row in active.rows" :key="row.id" class="pt-row">
        <el-avatar :size="36" :src="avatarUrlOf(row)">
          <el-icon><User /></el-icon>
        </el-avatar>

        <div class="pt-main">
          <div class="pt-line">
            <span class="pt-name">{{ counterpartName(row) }}</span>
            <span class="chip">{{ row.directionLabel }}</span>
            <span v-if="row.featured" class="chip chip-primary">精选</span>
          </div>
          <p class="pt-content">{{ row.content }}</p>
          <div class="pt-meta text-muted">
            <template v-if="row.claim">
              <router-link :to="`/found/${row.claim.foundItemId}`" class="pt-claim-link">
                {{ row.claim.foundTitle || '关联招领信息' }}
              </router-link>
              <span class="pt-meta__sep"></span>
              <span>认领单 {{ row.claim.claimNo }}</span>
            </template>
            <span v-else class="pt-meta__sep"></span>
            <span>{{ formatTime(row.createTime) }}</span>
          </div>
        </div>

        <el-rate :model-value="row.rating" disabled size="small" class="pt-rate" />
      </article>
    </div>

    <div v-if="active.total > PAGE_SIZE" class="pt-pagination">
      <el-pagination
        v-model:current-page="active.pageNum"
        :page-size="PAGE_SIZE"
        :total="active.total"
        layout="prev, pager, next"
        background
        @current-change="(page) => load(direction, page)"
      />
    </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Present, User } from '@element-plus/icons-vue'
import { getThanksMineApi } from '@/api/thanks'
import { formatAvatarUrl } from '@/utils/url'

/**
 * 个人中心 - 我的感谢：发出/收到双向列表
 * 数据指标（发出/收到/精选计数）以纯文本行呈现，不占卡片空间
 */
const PAGE_SIZE = 8
const DIRECTION_OPTIONS = [
  { label: '我发出的', value: 'sent' },
  { label: '我收到的', value: 'received' }
]

const router = useRouter()
const direction = ref('sent')

const buckets = reactive({
  sent: { rows: [], total: 0, pageNum: 1, loading: false },
  received: { rows: [], total: 0, pageNum: 1, loading: false }
})

const active = computed(() => buckets[direction.value])
const totalOf = (key) => Number(buckets[key].total || 0)
const featuredCount = computed(() =>
  buckets.sent.rows.filter((row) => row.featured).length + buckets.received.rows.filter((row) => row.featured).length
)

const counterpart = (row) => (direction.value === 'sent' ? row.toUser : row.fromUser)
const counterpartName = (row) => {
  const user = counterpart(row)
  return user?.role === 'staff' ? '失物招领处' : user?.nickname || '平台用户'
}
const avatarUrlOf = (row) => formatAvatarUrl(counterpart(row)?.avatar)
const formatTime = (value) => (value ? String(value).replace('T', ' ').slice(0, 19) : '')

const load = async (key = direction.value, page = 1) => {
  const bucket = buckets[key]
  bucket.loading = true
  try {
    const res = await getThanksMineApi({ direction: key, pageNum: page, pageSize: PAGE_SIZE })
    if (res.success) {
      bucket.rows = res.data?.records || []
      bucket.total = Number(res.data?.total || 0)
      bucket.pageNum = page
    }
  } finally {
    bucket.loading = false
  }
}

const switchDirection = (value) => {
  if (!buckets[value].rows.length && !buckets[value].loading) load(value)
}

const goClaimCenter = () => router.push('/claim')

onMounted(() => {
  load('sent')
  load('received')
})
</script>

<style scoped>
.pt-pane {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.pt-card {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 6px 22px 20px;
}

.pane-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.pane-head__title {
  font-size: 18px;
  font-weight: 600;
  color: var(--lf-text);
}

.pane-head__sub {
  margin-top: 4px;
  font-size: 12.5px;
  max-width: 520px;
}

.pt-brief {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  flex-shrink: 0;
}

.pt-brief__dot {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: var(--lf-border);
}

.pt-toolbar {
  padding: 14px 0 4px;
}

.pt-list {
  min-height: 220px;
}

.pt-row {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 16px 2px;
  border-bottom: 1px solid var(--lf-border-light);
}

.pt-row:last-child {
  border-bottom: none;
}

.pt-main {
  flex: 1;
  min-width: 0;
}

.pt-line {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.pt-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--lf-text);
}

.pt-content {
  margin-top: 6px;
  font-size: 13.5px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.pt-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-top: 7px;
  font-size: 12px;
}

.pt-meta__sep {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: var(--lf-border);
}

.pt-claim-link {
  color: var(--lf-primary);
  text-decoration: none;
  max-width: 320px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pt-claim-link:hover {
  text-decoration: underline;
}

.pt-rate {
  flex-shrink: 0;
  margin-top: 4px;
}

.pt-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 56px 20px;
}

.pt-empty-icon {
  font-size: 44px;
  color: rgba(37, 99, 235, 0.35);
}

.pt-empty-text {
  font-size: 13px;
  max-width: 360px;
  text-align: center;
}

.pt-pagination {
  display: flex;
  justify-content: center;
  padding-top: 18px;
}

@media (max-width: 768px) {
  .pt-card {
    padding: 4px 14px 16px;
  }

  .pane-head {
    flex-direction: column;
    align-items: stretch;
  }

  .pt-row {
    flex-wrap: wrap;
  }

  .pt-rate {
    width: 100%;
    margin-top: 0;
  }
}
</style>
