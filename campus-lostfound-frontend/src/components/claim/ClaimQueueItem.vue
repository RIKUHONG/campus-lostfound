<template>
  <button type="button" class="cqi" :class="{ 'is-active': active }" @click="emit('select', claim)">
    <el-avatar :size="34" :src="avatarUrl" class="cqi-avatar">
      <el-icon><User /></el-icon>
    </el-avatar>
    <div class="cqi-main">
      <div class="cqi-titleline">
        <span class="cqi-applicant">{{ claim.applicant?.nickname || '用户' }}</span>
        <span class="lf-status" :class="'tone-' + statusMeta.tone">{{ claim.statusLabel }}</span>
      </div>
      <p class="cqi-item-name">
        {{ claim.foundItem?.title || '物品信息已失效' }}
      </p>
      <div class="cqi-meta text-muted">
        <span>{{ shortTime(claim.createTime) }}</span>
        <span v-if="claim.foundItem?.sensitive" class="chip">证件卡类</span>
        <span v-if="rivalCount > 0" class="cqi-race">另 {{ rivalCount }} 条竞争</span>
        <span v-if="claim.status === 1 && !claim.handoverTime" class="cqi-race">待你确认交还</span>
        <span v-else-if="claim.status === 1" class="cqi-race">等对方确认收到</span>
        <span v-if="claim.dispute === 1" class="cqi-dispute">争议中</span>
      </div>
    </div>
  </button>
</template>

<script setup>
import { computed } from 'vue'
import { User } from '@element-plus/icons-vue'
import { claimStatusMeta } from '@/utils/claimStatus'
import { formatAvatarUrl } from '@/utils/url'

/**
 * 认领审核队列行（我收到的 / staff 队列共用）：
 * 申请人 + 物品 + 状态 + 竞争数角标，待验证队列先进先审
 */
const props = defineProps({
  claim: { type: Object, required: true },
  active: { type: Boolean, default: false }
})

const emit = defineEmits(['select'])

const statusMeta = computed(() => claimStatusMeta(props.claim.status))
const avatarUrl = computed(() => formatAvatarUrl(props.claim.applicant?.avatar))
const rivalCount = computed(() =>
  props.claim.status === 0 ? Math.max((props.claim.pendingCount || 1) - 1, 0) : 0
)

const shortTime = (value) => (value ? String(value).replace('T', ' ').slice(5, 16) : '—')
</script>

<style scoped>
.cqi {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 11px 14px;
  border: none;
  border-bottom: 1px solid var(--lf-border-light);
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background-color var(--lf-transition);
}

.cqi:last-child {
  border-bottom: none;
}

.cqi:hover {
  background: var(--lf-primary-bg);
}

.cqi.is-active {
  background: var(--lf-primary-bg);
  box-shadow: inset 2px 0 0 var(--lf-primary);
}

.cqi-avatar {
  flex-shrink: 0;
}

.cqi-main {
  flex: 1;
  min-width: 0;
}

.cqi-titleline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 2px;
}

.cqi-applicant {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cqi-item-name {
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  margin: 0 0 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cqi-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 11.5px;
}

.cqi-meta .chip {
  padding: 0 7px;
  font-size: 11px;
  line-height: 17px;
}

.cqi-race {
  color: #b45309;
}

.cqi-dispute {
  color: #c0402f;
}
</style>
