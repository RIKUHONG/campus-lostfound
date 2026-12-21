<template>
  <div class="message-center">
    <header class="mc-header">
      <div class="mc-header-main">
        <div class="mc-title-row">
          <el-icon class="mc-title-icon"><Bell /></el-icon>
          <h1 class="mc-title">消息中心</h1>
          <span class="mc-live" :class="'is-' + mode">
            <span class="mc-live-dot" />
            {{ modeText }}
          </span>
        </div>
        <p class="mc-subtitle text-muted">
          审核结果、匹配命中、认领与归还动态统一推送，点击消息直达对应业务
        </p>
      </div>

      <div class="mc-header-actions">
        <el-button :icon="Refresh" text @click="reload">刷新</el-button>
        <el-button
          type="primary"
          :icon="Finished"
          :disabled="!unreadTotal"
          :loading="markingAll"
          @click="markAllRead"
        >
          全部已读{{ unreadTotal ? `（${unreadTotal}）` : '' }}
        </el-button>
      </div>
    </header>

    <div class="mc-grid">
      <aside class="mc-rail">
        <MessageTypeRail
          v-model="activeType"
          v-model:only-unread="onlyUnread"
          :unread-total="unreadTotal"
          :unread-by-type="unreadByType"
        />
      </aside>

      <main class="mc-main">
        <div class="mc-toolbar">
          <span class="mc-summary text-muted">
            共 {{ total }} 条消息<template v-if="unreadTotal">，{{ unreadTotal }} 条未读</template>
          </span>
          <el-checkbox v-model="onlyUnread" size="small" class="mc-unread-check">仅看未读</el-checkbox>
        </div>

        <ListSkeleton v-if="loading" variant="row" :count="6" />

        <EmptyState
          v-else-if="!records.length"
          :icon="Bell"
          title="这里还没有消息"
          :description="emptyText"
        />

        <ul v-else class="mc-list">
          <MessageRow
            v-for="item in records"
            :key="item.id"
            :item="item"
            @open="openNotification"
            @read="markRead"
          />
        </ul>

        <div v-if="total > pageSize" class="mc-pagination">
          <el-pagination
            v-model:current-page="pageNum"
            :page-size="pageSize"
            :total="total"
            layout="prev, pager, next"
            background
            @current-change="load"
          />
        </div>
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell, Refresh, Finished } from '@element-plus/icons-vue'
import MessageTypeRail from '@/components/message/MessageTypeRail.vue'
import MessageRow from '@/components/message/MessageRow.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { useWebSocket } from '@/composables/useWebSocket'
import { notifyMeta } from '@/utils/notifyMeta'
import {
  fetchNotificationPage,
  markNotificationRead,
  markAllNotificationsRead
} from '@/api/notification'

const router = useRouter()
const { mode, unreadTotal, unreadByType, refresh, applyRead, applyAllRead, onNotify, resolveNotifyRoute } =
  useWebSocket()

const activeType = ref('')
const onlyUnread = ref(false)
const pageNum = ref(1)
const pageSize = 15
const total = ref(0)
const records = ref([])
const loading = ref(false)
const markingAll = ref(false)

const modeText = computed(
  () => ({ live: '实时推送', polling: '轮询模式', connecting: '连接建立中' }[mode.value] || '未连接')
)

const emptyText = computed(() => {
  if (onlyUnread.value) return '当前筛选下没有未读消息'
  return activeType.value
    ? `暂无${notifyMeta(activeType.value).label}类消息`
    : '发布信息、发起认领后，相关动态会第一时间推送到这里'
})

let loadSeq = 0

const load = async () => {
  const seq = ++loadSeq
  loading.value = true
  try {
    const res = await fetchNotificationPage({
      type: activeType.value || undefined,
      onlyUnread: onlyUnread.value || undefined,
      pageNum: pageNum.value,
      pageSize
    })
    // 快速切换类型/翻页时丢弃过期响应，避免旧结果覆盖新筛选
    if (seq !== loadSeq) return
    if (res.success) {
      records.value = res.data?.records || []
      total.value = Number(res.data?.total) || 0
    }
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

const reload = () => {
  pageNum.value = 1
  return Promise.all([load(), refresh()])
}

// 实时通道到达的新消息：回看第一页时同步列表，翻页浏览则等未读角标提示
const offNotify = onNotify(() => {
  if (pageNum.value === 1) load()
})

const openNotification = (item) => {
  if (!item.isRead) markRead(item)
  const path = resolveNotifyRoute(item)
  if (path) {
    router.push(path)
  } else if (item.bizType) {
    ElMessage.info('对应功能页面即将上线，消息已标记为已读')
  }
}

const markRead = (item) => {
  if (item.isRead) return
  item.isRead = 1
  applyRead(item.id)
  markNotificationRead(item.id).catch(() => {})
}

const markAllRead = async () => {
  markingAll.value = true
  try {
    const res = await markAllNotificationsRead()
    if (res.success) {
      applyAllRead()
      await load()
      ElMessage.success(res.message || '已全部标记为已读')
    }
  } finally {
    markingAll.value = false
  }
}

watch([activeType, onlyUnread], () => {
  pageNum.value = 1
  load()
})

onMounted(() => {
  load()
  refresh()
})

onUnmounted(() => {
  offNotify()
})
</script>

<style scoped>
.message-center {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.mc-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.mc-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.mc-title-icon {
  font-size: 24px;
  color: var(--lf-primary, #2563eb);
}

.mc-title {
  margin: 0;
  font-size: 22px;
  font-weight: 600;
  color: var(--lf-text, #1f2329);
}

.mc-live {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 0 10px;
  height: 22px;
  border-radius: 999px;
  border: 1px solid var(--lf-border-light, rgba(31, 35, 41, 0.08));
  font-size: 12px;
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
}

.mc-live-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #c0c4cc;
}

.mc-live.is-live .mc-live-dot {
  background: #2f7d51;
}

.mc-live.is-polling .mc-live-dot {
  background: #b45309;
}

.mc-subtitle {
  margin: 6px 0 0 34px;
  font-size: 13.5px;
}

.mc-header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.mc-grid {
  display: grid;
  grid-template-columns: 216px 1fr;
  gap: 24px;
  align-items: start;
}

.mc-main {
  min-width: 0;
}

.mc-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 12px 10px;
}

.mc-summary {
  font-size: 13px;
}

.mc-unread-check {
  display: none;
}

.mc-list {
  list-style: none;
  margin: 0;
  padding: 0;
  background: #fff;
  border: 1px solid var(--lf-border-light, rgba(31, 35, 41, 0.08));
  border-radius: var(--lf-radius-lg, 10px);
  overflow: hidden;
}

.mc-list > :last-child {
  border-bottom: none;
}

.mc-pagination {
  display: flex;
  justify-content: center;
  padding: 18px 0 4px;
}

@media (max-width: 768px) {
  .mc-grid {
    grid-template-columns: 1fr;
    gap: 14px;
  }

  .mc-header {
    flex-direction: column;
  }

  .mc-header-actions {
    align-self: stretch;
    justify-content: flex-end;
  }

  .mc-subtitle {
    margin-left: 34px;
  }

  .mc-unread-check {
    display: inline-flex;
  }

  .mc-toolbar {
    padding: 0 4px 8px;
  }
}
</style>
