<template>
  <article class="twc" :class="{ 'is-featured': thanks.featured }">
    <div class="twc-head">
      <el-avatar :size="26" :src="avatarUrl(thanks.fromUser?.avatar)">
        <el-icon><User /></el-icon>
      </el-avatar>
      <div class="twc-who">
        <span class="twc-name">{{ fromName }}</span>
        <span class="twc-arrow"><el-icon><Right /></el-icon></span>
        <span class="twc-name">{{ toName }}</span>
      </div>
      <span class="chip twc-direction">{{ thanks.directionLabel }}</span>
      <span v-if="thanks.featured" class="twc-featured">
        <el-icon><Star /></el-icon>精选
      </span>
    </div>

    <p class="twc-content">{{ thanks.content }}</p>

    <div class="twc-foot">
      <el-rate
        :model-value="thanks.rating"
        disabled
        size="small"
        void-color="rgba(31, 35, 41, 0.16)"
      />
      <span
        v-if="thanks.claim?.foundTitle"
        class="twc-item"
        :title="thanks.claim.foundTitle"
        @click="goFound"
      >
        <el-icon><Box /></el-icon>{{ thanks.claim.foundTitle }}
      </span>
      <span class="twc-time text-muted">{{ relativeTime(thanks.createTime) }}</span>
    </div>
  </article>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { Box, Right, Star, User } from '@element-plus/icons-vue'
import { formatAvatarUrl } from '@/utils/url'
import { relativeTime } from '@/utils/notifyMeta'

/**
 * 感谢墙卡片：感谢流（from → to）+ 星级 + 关联物品 + 精选标识（淡色小角标，不上大色块）
 */
const props = defineProps({
  thanks: { type: Object, required: true }
})

const router = useRouter()

const displayName = (user, fallback) => {
  if (!user?.nickname) return fallback
  return user.role === 'staff' ? '失物招领处' : user.nickname
}

const fromName = computed(() => displayName(props.thanks.fromUser, '爱心同学'))
const toName = computed(() => displayName(props.thanks.toUser, '拾获人'))
const avatarUrl = (url) => formatAvatarUrl(url)

const goFound = () => {
  const id = props.thanks.claim?.foundItemId
  if (id) router.push(`/found/${id}`)
}
</script>

<style scoped>
.twc {
  break-inside: avoid;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 14px 16px;
  margin-bottom: 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  transition: border-color var(--lf-transition);
}

.twc:hover {
  border-color: rgba(37, 99, 235, 0.26);
}

.twc.is-featured {
  border-color: rgba(180, 83, 9, 0.28);
}

.twc-head {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex-wrap: wrap;
}

.twc-who {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
}

.twc-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 132px;
}

.twc-arrow {
  display: inline-flex;
  color: var(--lf-text-muted);
}

.twc-arrow .el-icon {
  font-size: 12px;
}

.twc-direction {
  font-size: 11px;
  padding: 0 8px;
  line-height: 18px;
  flex-shrink: 0;
}

.twc-featured {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 11px;
  color: #b45309;
  border: 1px solid rgba(180, 83, 9, 0.32);
  border-radius: 999px;
  padding: 0 8px;
  line-height: 18px;
  flex-shrink: 0;
}

.twc-featured .el-icon {
  font-size: 11px;
}

.twc-content {
  font-size: 13.5px;
  line-height: 1.8;
  color: var(--lf-text);
  white-space: pre-wrap;
  word-break: break-word;
  margin: 0;
}

.twc-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.twc-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--lf-primary);
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
}

.twc-item .el-icon {
  font-size: 12px;
  opacity: 0.75;
  flex-shrink: 0;
}

.twc-item:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.twc-time {
  font-size: 11.5px;
  margin-left: auto;
}

@media (max-width: 768px) {
  .twc {
    padding: 12px 13px;
  }

  .twc-time {
    margin-left: 0;
  }
}
</style>
