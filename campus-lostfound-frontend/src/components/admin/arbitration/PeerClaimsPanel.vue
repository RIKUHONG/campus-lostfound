<template>
  <section class="peers">
    <header class="peers__head">
      <h4 class="peers__title">同物品认领申请</h4>
      <span class="text-muted">{{ peers.length }} 条 · 按提交时间排序{{ selectable ? '，点选判定归属对象' : '' }}</span>
    </header>

    <div
      v-for="peer in peers"
      :key="peer.id"
      class="peer"
      :class="{
        'is-current': peer.current,
        'is-selected': selectable && peer.id === modelValue,
        'is-picked': peer.status === 1
      }"
      @click="pick(peer)"
    >
      <span v-if="selectable" class="peer__radio" :class="{ 'is-on': peer.id === modelValue }">
        <el-icon v-if="peer.id === modelValue" :size="10"><Check /></el-icon>
      </span>

      <div class="peer__main">
        <div class="peer__line">
          <span class="peer__no">{{ peer.claimNo }}</span>
          <span class="peer__name">{{ peer.applicant?.nickname || '未知用户' }}</span>
          <span v-if="peer.applicant?.studentNo" class="text-muted">{{ peer.applicant.studentNo }}</span>
          <span v-if="peer.applicant?.department" class="text-muted">{{ peer.applicant.department }}</span>
          <span v-if="peer.current" class="chip chip-primary">当前争议单</span>
        </div>
        <p class="peer__desc">{{ peer.featureDesc || '—' }}</p>
        <div class="peer__meta text-muted">
          <span>提交 {{ timeText(peer.createTime) }}</span>
          <span v-if="peer.verifyTime">审核 {{ timeText(peer.verifyTime) }}</span>
        </div>
      </div>

      <div class="peer__side">
        <span class="lf-status" :class="'tone-' + statusMeta(peer.status).tone">{{ peer.statusLabel }}</span>
        <span v-if="peer.dispute === 1" class="lf-status tone-auditing">争议中</span>
        <span v-else-if="peer.dispute === 2" class="lf-status tone-closed">已仲裁</span>
        <el-tooltip
          v-if="selectable && !peer.awardable"
          :content="peer.status === 1 ? '该申请已是验证通过状态' : '该申请已完成归还，无法改判'"
          placement="top"
        >
          <span class="text-muted peers-unable">不可判定</span>
        </el-tooltip>
      </div>
    </div>
  </section>
</template>

<script setup>
import { Check } from '@element-plus/icons-vue'
import { claimStatusMeta, formatClaimTime } from '@/utils/claimStatus'

/**
 * 同物品认领申请列表：还原竞争现场，判定归属时点选目标申请人
 */
const props = defineProps({
  peers: { type: Array, default: () => [] },
  selectable: { type: Boolean, default: false },
  modelValue: { type: Number, default: null }
})

const emit = defineEmits(['update:modelValue'])

const statusMeta = (status) => claimStatusMeta(status)
const timeText = (value) => (value ? formatClaimTime(value) : '—')

const pick = (peer) => {
  if (!props.selectable || !peer.awardable) return
  emit('update:modelValue', peer.id)
}
</script>

<style scoped>
.peers {
  display: flex;
  flex-direction: column;
}

.peers__head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 4px;
}

.peers__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.peers__head span {
  font-size: 12px;
}

.peer {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 12px 10px;
  border-radius: var(--lf-radius);
  border: 1px solid transparent;
  cursor: default;
  transition: background-color var(--lf-transition), border-color var(--lf-transition);
}

.peer + .peer {
  border-top: 1px solid var(--lf-border-light);
  border-radius: 0 0 var(--lf-radius) var(--lf-radius);
}

.peer:hover {
  background: var(--lf-primary-bg);
}

.peer.is-selected {
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
}

.peer__radio {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
  margin-top: 3px;
  border: 1px solid var(--lf-border);
  border-radius: 50%;
  color: #fff;
  flex-shrink: 0;
  transition: all var(--lf-transition);
}

.peer__radio.is-on {
  border-color: var(--lf-primary);
  background: var(--lf-primary);
}

.peer__main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.peer__line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.peer__no {
  font-size: 12px;
  color: var(--lf-text-muted);
  font-variant-numeric: tabular-nums;
}

.peer__name {
  font-size: 13px;
  font-weight: 500;
  color: var(--lf-text);
}

.peer__line .text-muted {
  font-size: 12px;
}

.peer__desc {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.peer__meta {
  display: flex;
  gap: 12px;
  font-size: 12px;
}

.peer__side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  flex-shrink: 0;
}

.peers-unable {
  font-size: 12px;
}

@media (max-width: 768px) {
  .peer {
    flex-direction: column;
  }

  .peer__side {
    flex-direction: row;
    align-items: center;
  }
}
</style>
