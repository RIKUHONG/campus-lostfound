<template>
  <li class="msg-row" :class="{ 'is-unread': !item.isRead }">
    <span class="msg-icon-wrap">
      <el-icon :size="16"><component :is="meta.icon" /></el-icon>
    </span>

    <button type="button" class="msg-main" :title="item.content" @click="emit('open', item)">
      <span class="msg-title-line">
        <span class="msg-type">{{ meta.label }}</span>
        <span class="msg-title">{{ item.title }}</span>
        <span v-if="!item.isRead" class="msg-dot" />
      </span>
      <span class="msg-content">{{ item.content }}</span>
    </button>

    <div class="msg-side">
      <span class="msg-time" :title="item.createTime">{{ relativeTime(item.createTime) }}</span>
      <el-button
        v-if="!item.isRead"
        text
        size="small"
        class="msg-read-btn"
        @click.stop="emit('read', item)"
      >
        标为已读
      </el-button>
    </div>
  </li>
</template>

<script setup>
import { computed } from 'vue'
import { notifyMeta, relativeTime } from '@/utils/notifyMeta'

const props = defineProps({
  item: { type: Object, required: true }
})

const emit = defineEmits(['open', 'read'])

const meta = computed(() => notifyMeta(props.item.type))
</script>

<style scoped>
/* 反卡片行式：无边框无阴影，直接长在底色上，hover 仅极弱底色 */
.msg-row {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 14px 16px 14px 12px;
  border-bottom: 1px solid var(--lf-border-light, rgba(31, 35, 41, 0.08));
  transition: background-color var(--lf-transition, 180ms ease-out);
}

.msg-row:hover {
  background: var(--lf-primary-bg, rgba(37, 99, 235, 0.06));
}

.msg-icon-wrap {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 50%;
  background: rgba(31, 35, 41, 0.04);
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
  margin-top: 1px;
}

.msg-row.is-unread .msg-icon-wrap {
  background: var(--lf-primary-bg, rgba(37, 99, 235, 0.08));
  color: var(--lf-primary, #2563eb);
}

.msg-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
  border: none;
  background: transparent;
  padding: 0;
  text-align: left;
  cursor: pointer;
}

.msg-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.msg-type {
  flex-shrink: 0;
  font-size: 12px;
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
}

.msg-title {
  font-size: 14px;
  color: var(--lf-text-secondary, #4e5561);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.msg-row.is-unread .msg-title {
  font-weight: 600;
  color: var(--lf-text, #1f2329);
}

.msg-dot {
  width: 6px;
  height: 6px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--lf-primary, #2563eb);
}

.msg-content {
  font-size: 13px;
  line-height: 1.65;
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.msg-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  flex-shrink: 0;
}

.msg-time {
  font-size: 12.5px;
  color: var(--lf-text-muted, rgba(31, 35, 41, 0.62));
}

.msg-read-btn {
  opacity: 0;
  padding: 2px 6px;
  font-size: 12px;
  transition: opacity var(--lf-transition, 180ms ease-out);
}

.msg-row:hover .msg-read-btn {
  opacity: 1;
}

@media (max-width: 768px) {
  .msg-row {
    padding: 12px 8px;
    gap: 10px;
  }

  .msg-icon-wrap {
    display: none;
  }

  .msg-read-btn {
    opacity: 1;
  }
}
</style>
