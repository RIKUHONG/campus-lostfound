<template>
  <el-popover
    placement="bottom-end"
    :width="360"
    trigger="click"
    popper-class="notify-bell-popper"
    @show="loadLatest"
  >
    <template #reference>
      <button type="button" class="bell-trigger" title="站内消息">
        <el-icon :size="18"><Bell /></el-icon>
        <span v-if="unreadTotal > 0" class="bell-badge">{{ unreadTotal > 99 ? '99+' : unreadTotal }}</span>
      </button>
    </template>

    <div class="bell-panel">
      <div class="bell-head">
        <div class="bell-head-left">
          <span class="bell-title">站内消息</span>
          <span class="bell-live" :class="'is-' + mode">
            <span class="bell-live-dot" />
            {{ mode === 'live' ? '实时' : mode === 'polling' ? '轮询' : '连接中' }}
          </span>
        </div>
        <el-button
          v-if="unreadTotal > 0"
          text
          size="small"
          class="bell-read-all"
          :loading="markingAll"
          @click="markAllRead"
        >
          全部已读
        </el-button>
      </div>

      <div v-if="!latest.slice(0, 5).length" class="bell-empty">
        <el-icon :size="30"><Bell /></el-icon>
        <p>暂无消息，审核与匹配动态会第一时间推送到这里</p>
      </div>

      <ul v-else class="bell-list">
        <li
          v-for="item in latest.slice(0, 5)"
          :key="item.id"
          class="bell-item"
          :class="{ 'is-unread': !item.isRead }"
          @click="openNotification(item)"
        >
          <el-icon class="bell-item-icon" :size="16">
            <component :is="notifyMeta(item.type).icon" />
          </el-icon>
          <div class="bell-item-main">
            <div class="bell-item-title-line">
              <span class="bell-item-title">{{ item.title }}</span>
              <span v-if="!item.isRead" class="bell-dot" />
            </div>
            <p class="bell-item-content">{{ item.content }}</p>
          </div>
          <span class="bell-item-time">{{ relativeTime(item.createTime) }}</span>
        </li>
      </ul>

      <button type="button" class="bell-footer" @click="goCenter">
        查看全部消息
        <el-icon :size="12"><ArrowRight /></el-icon>
      </button>
    </div>
  </el-popover>
</template>

<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElNotification } from 'element-plus'
import { Bell, ArrowRight } from '@element-plus/icons-vue'
import { useWebSocket } from '@/composables/useWebSocket'
import { notifyMeta, relativeTime } from '@/utils/notifyMeta'
import { markNotificationRead, markAllNotificationsRead } from '@/api/notification'

const router = useRouter()
const { mode, unreadTotal, latest, refresh, applyRead, applyAllRead, onNotify, resolveNotifyRoute } =
  useWebSocket()

const markingAll = ref(false)
let loadedOnce = false

// 新消息到达：右上角轻提示，点击直达业务详情
const offNotify = onNotify((payload) => {
  ElNotification({
    title: payload.title || '新消息',
    message: payload.content || '',
    duration: 4500,
    onClick: () => {
      jump(payload)
    }
  })
})

const loadLatest = () => {
  if (!loadedOnce) {
    loadedOnce = true
    refresh()
  }
}

const jump = (item) => {
  const path = resolveNotifyRoute(item)
  if (path) router.push(path)
}

const openNotification = (item) => {
  if (!item.isRead) {
    applyRead(item.id)
    markNotificationRead(item.id).catch(() => {})
  }
  jump(item)
}

const markAllRead = async () => {
  markingAll.value = true
  try {
    const res = await markAllNotificationsRead()
    if (res.success) {
      applyAllRead()
      ElMessage.success(res.message || '已全部标记为已读')
    }
  } finally {
    markingAll.value = false
  }
}

const goCenter = () => {
  router.push('/message')
}

onMounted(() => {
  if (!latest.value.length) refresh()
})

onUnmounted(() => {
  offNotify()
})
</script>

<style scoped>
.bell-trigger {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--lf-text-secondary, #606266);
  cursor: pointer;
  transition: background-color var(--lf-transition, 180ms ease-out);
}

.bell-trigger:hover {
  background: var(--lf-primary-bg, rgba(37, 99, 235, 0.06));
  color: var(--lf-primary, #2563eb);
}

.bell-badge {
  position: absolute;
  top: -2px;
  right: -4px;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: #d9483b;
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  line-height: 18px;
  text-align: center;
  box-sizing: border-box;
}

.bell-panel {
  display: flex;
  flex-direction: column;
}

.bell-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 14px 10px;
  border-bottom: 1px solid var(--lf-border-light, rgba(31, 35, 41, 0.08));
}

.bell-head-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.bell-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--lf-text, #1f2329);
}

.bell-live {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
}

.bell-live-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #c0c4cc;
}

.bell-live.is-live .bell-live-dot {
  background: #2f7d51;
}

.bell-live.is-polling .bell-live-dot {
  background: #b45309;
}

.bell-read-all {
  padding: 2px 6px;
  font-size: 12.5px;
}

.bell-list {
  list-style: none;
  margin: 0;
  padding: 4px 0;
  max-height: 340px;
  overflow-y: auto;
}

.bell-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 14px;
  cursor: pointer;
  transition: background-color var(--lf-transition, 180ms ease-out);
}

.bell-item:hover {
  background: var(--lf-primary-bg, rgba(37, 99, 235, 0.06));
}

.bell-item-icon {
  margin-top: 2px;
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
}

.bell-item.is-unread .bell-item-icon {
  color: var(--lf-primary, #2563eb);
}

.bell-item-main {
  flex: 1;
  min-width: 0;
}

.bell-item-title-line {
  display: flex;
  align-items: center;
  gap: 6px;
}

.bell-item-title {
  font-size: 13.5px;
  color: var(--lf-text, #1f2329);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.bell-item.is-unread .bell-item-title {
  font-weight: 600;
}

.bell-dot {
  width: 6px;
  height: 6px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--lf-primary, #2563eb);
}

.bell-item-content {
  margin: 2px 0 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.bell-item-time {
  flex-shrink: 0;
  margin-top: 2px;
  font-size: 12px;
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
}

.bell-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 34px 20px;
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
}

.bell-empty p {
  margin: 0;
  font-size: 12.5px;
  text-align: center;
}

.bell-footer {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 10px;
  border: none;
  border-top: 1px solid var(--lf-border-light, rgba(31, 35, 41, 0.08));
  background: transparent;
  color: var(--lf-primary, #2563eb);
  font-size: 13px;
  cursor: pointer;
  transition: background-color var(--lf-transition, 180ms ease-out);
}

.bell-footer:hover {
  background: var(--lf-primary-bg, rgba(37, 99, 235, 0.06));
}
</style>
