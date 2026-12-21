<template>
  <article class="notice-row" :class="{ 'is-offline': notice.status !== 1 }">
    <div class="nr-main">
      <div class="nr-title-line">
        <el-tooltip v-if="notice.top" content="置顶公告" placement="top">
          <el-icon class="nr-top-icon"><Top /></el-icon>
        </el-tooltip>
        <span v-if="showType" class="chip" :class="notice.type === 'staff' ? '' : 'chip-primary'">
          {{ notice.typeLabel }}
        </span>
        <button type="button" class="nr-title" :title="notice.title" @click="emit('edit', notice)">
          {{ notice.title }}
        </button>
      </div>

      <p class="nr-summary">{{ notice.summary || '（无正文摘要）' }}</p>

      <div class="nr-meta text-muted">
        <span class="nr-publisher">
          <el-avatar :size="18" :src="formatAvatarUrl(notice.publisher?.avatar)">
            <el-icon><User /></el-icon>
          </el-avatar>
          {{ notice.publisher?.nickname || '未知发布人' }}
        </span>
        <span v-if="notice.publishTime">发布于 {{ notice.publishTime }}</span>
        <span v-else>尚未上线</span>
        <span v-if="notice.updateTime && notice.updateTime !== notice.publishTime">更新 {{ notice.updateTime }}</span>
      </div>
    </div>

    <div class="nr-side">
      <span class="lf-status" :class="notice.status === 1 ? 'tone-open' : 'tone-closed'">
        {{ notice.status === 1 ? '已上线' : '已下线' }}
      </span>
      <div class="nr-actions">
        <el-button link type="primary" size="small" @click="emit('edit', notice)">编辑</el-button>
        <el-button link size="small" @click="emit('top', notice)">
          {{ notice.top ? '取消置顶' : '置顶' }}
        </el-button>
        <el-button link :type="notice.status === 1 ? 'info' : 'primary'" size="small" @click="emit('online', notice)">
          {{ notice.status === 1 ? '下线' : '上线' }}
        </el-button>
        <router-link
          v-if="notice.status === 1"
          :to="`/notice/${notice.id}`"
          target="_blank"
          class="nr-preview"
        >
          前台预览
        </router-link>
        <el-button link type="danger" size="small" @click="emit('remove', notice)">删除</el-button>
      </div>
    </div>
  </article>
</template>

<script setup>
import { Top, User } from '@element-plus/icons-vue'
import { formatAvatarUrl } from '@/utils/url'

/**
 * 公告/通知管理列表行（管理端与招领处工作台共用，反卡片行式布局）
 */
defineProps({
  notice: { type: Object, required: true },
  showType: { type: Boolean, default: true }
})

const emit = defineEmits(['edit', 'top', 'online', 'remove'])
</script>

<style scoped>
.notice-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
  padding: 16px 4px;
  border-bottom: 1px solid var(--lf-border-light);
  transition: background-color var(--lf-transition);
}

.notice-row:last-child {
  border-bottom: none;
}

.notice-row:hover {
  background: var(--lf-bg-soft);
}

.nr-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.nr-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.nr-top-icon {
  color: #b45309;
  font-size: 14px;
  flex-shrink: 0;
  transform: translateY(1px);
}

.nr-title-line .chip {
  flex-shrink: 0;
}

.nr-title {
  border: none;
  background: transparent;
  padding: 0;
  font-size: 14.5px;
  font-weight: 600;
  color: var(--lf-text);
  text-align: left;
  cursor: pointer;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  min-width: 0;
  transition: color var(--lf-transition);
}

.nr-title:hover {
  color: var(--lf-primary);
}

.nr-summary {
  font-size: 13px;
  line-height: 1.65;
  color: var(--lf-text-muted);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.nr-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 14px;
  font-size: 12px;
}

.nr-publisher {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.nr-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 10px;
  flex-shrink: 0;
}

.nr-actions {
  display: flex;
  align-items: center;
  gap: 2px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.nr-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.nr-preview {
  font-size: 12px;
  color: var(--lf-text-muted);
  text-decoration: none;
  padding: 0 8px;
  transition: color var(--lf-transition);
}

.nr-preview:hover {
  color: var(--lf-primary);
}

.notice-row.is-offline .nr-title {
  color: var(--lf-text-muted);
}

@media (max-width: 768px) {
  .notice-row {
    flex-direction: column;
    gap: 10px;
  }

  .nr-side {
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
    width: 100%;
  }

  .nr-summary {
    -webkit-line-clamp: 1;
  }
}
</style>
