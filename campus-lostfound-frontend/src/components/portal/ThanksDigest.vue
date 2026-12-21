<template>
  <PortalSection
    title="感谢墙精选"
    hint="来自真实归还后的双向评价"
    more-to="/thanks-wall"
    more-text="进感谢墙"
    plain
    class="b-thanks"
  >
    <ListSkeleton v-if="loading" variant="row" :count="3" />
    <EmptyState
      v-else-if="!items.length"
      title="暂无感谢评价"
      description="物品归还后，双方可以互相写下感谢"
    />
    <ul v-else class="td-list">
      <li v-for="item in items" :key="item.id" class="td-row" @click="goWall(item)">
        <el-avatar :size="34" :src="avatarUrl(item.fromUser)" class="td-avatar">
          <span class="td-avatar-text">{{ shortName(item.fromUser?.nickname) }}</span>
        </el-avatar>
        <div class="td-main">
          <div class="td-line">
            <span class="td-names">
              {{ item.fromUser?.nickname || '匿名用户' }}
              <el-icon class="td-arrow-icon"><Right /></el-icon>
              {{ item.toUser?.nickname || '失物招领处' }}
            </span>
            <span class="td-stars" :title="`${item.rating} 星好评`">
              <el-icon v-for="n in item.rating || 0" :key="n"><StarFilled /></el-icon>
            </span>
          </div>
          <p class="td-content">{{ item.content }}</p>
        </div>
      </li>
    </ul>
  </PortalSection>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { Right, StarFilled } from '@element-plus/icons-vue'
import PortalSection from './PortalSection.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { formatAvatarUrl } from '@/utils/url'

/**
 * 感谢墙精选（最多 3 条）：精选标记优先，行式弱化展示避免与主栏争视觉
 */
defineProps({
  items: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const router = useRouter()

const avatarUrl = (user) => formatAvatarUrl(user?.avatar)

const shortName = (name) => (name ? name.slice(-2) : '')

const goWall = (item) => {
  router.push({ path: '/thanks-wall', query: { thanksId: item.id } })
}
</script>

<style scoped>
.td-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.td-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 8px;
  border-radius: var(--lf-radius);
  cursor: pointer;
  transition: background-color var(--lf-transition);
}

.td-row:hover {
  background: #fff;
  box-shadow: inset 0 0 0 1px var(--lf-border-light);
}

.td-avatar {
  flex-shrink: 0;
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
  font-size: 12px;
}

.td-main {
  flex: 1;
  min-width: 0;
}

.td-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.td-names {
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  display: inline-flex;
  align-items: center;
  gap: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.td-arrow-icon {
  font-size: 11px;
  color: var(--lf-text-muted);
}

.td-stars {
  display: inline-flex;
  gap: 1px;
  color: #d97706;
  font-size: 11px;
  flex-shrink: 0;
}

.td-content {
  font-size: 12.5px;
  color: var(--lf-text-muted);
  line-height: 1.6;
  margin-top: 3px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
</style>
