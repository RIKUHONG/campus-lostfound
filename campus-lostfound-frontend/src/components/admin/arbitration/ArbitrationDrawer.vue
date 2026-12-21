<template>
  <el-drawer
    v-model="visible"
    size="62%"
    class="arb-drawer"
    :with-header="false"
    destroy-on-close
    append-to-body
  >
    <div v-loading="loading" class="arb-detail">
      <template v-if="detail">
        <!-- 单据头：单号/状态/争议标记 + 物品入口 -->
        <header class="arb-detail__head">
          <div class="arb-detail__head-main">
            <div class="arb-detail__badges">
              <span class="arb-detail__no">{{ detail.claimNo }}</span>
              <span class="lf-status" :class="'tone-' + statusMeta(detail.status).tone">{{ detail.statusLabel }}</span>
              <span v-if="detail.dispute === 1" class="lf-status tone-auditing">争议中</span>
              <span v-else-if="detail.dispute === 2" class="lf-status tone-closed">已仲裁</span>
            </div>
            <h3 class="arb-detail__item" @click="openFound">
              {{ detail.foundItem?.title || '物品已删除' }}
              <el-icon><ArrowRight /></el-icon>
            </h3>
            <span class="text-muted">
              {{ detail.foundItem?.categoryName || '未分类' }}
              · 拾获 {{ timeText(detail.foundItem?.pickupTime) }}
              · {{ detail.foundItem?.locationName || '地点未登记' }}
            </span>
          </div>
          <el-button text :icon="CloseIcon" circle @click="close" />
        </header>

        <!-- 当事人 -->
        <div class="arb-parties">
          <div class="arb-party">
            <span class="arb-party__label text-muted">申请人</span>
            <div class="arb-party__body">
              <el-avatar :size="30" :src="formatAvatarUrl(detail.applicant?.avatar)">
                <el-icon :size="14"><User /></el-icon>
              </el-avatar>
              <div class="arb-party__info">
                <span class="arb-party__name">{{ detail.applicant?.nickname || '未知用户' }}</span>
                <span class="text-muted">
                  {{ [detail.applicant?.studentNo, detail.applicant?.department].filter(Boolean).join(' · ') || '身份档案未填写' }}
                </span>
              </div>
            </div>
          </div>
          <div class="arb-party">
            <span class="arb-party__label text-muted">拾获方</span>
            <div class="arb-party__body">
              <el-avatar :size="30" :src="formatAvatarUrl(detail.owner?.avatar)">
                <el-icon :size="14"><User /></el-icon>
              </el-avatar>
              <div class="arb-party__info">
                <span class="arb-party__name">{{ detail.owner?.nickname || '未知用户' }}</span>
                <span class="text-muted">
                  {{ detail.owner?.role === 'staff' ? '失物招领处' : '师生用户' }}
                </span>
              </div>
            </div>
          </div>
        </div>

        <EvidenceBoard :detail="detail" />

        <PeerClaimsPanel
          v-model="targetId"
          :peers="detail.peers || []"
          :selectable="Boolean(detail.canAward)"
        />

        <div class="arb-detail__tail">
          <ArbRecordTimeline :records="detail.arbRecords || []" :editable="Boolean(detail.canAward || detail.canClose)" />
          <ArbActionPanel :detail="detail" :target-id="targetId" @submitted="onSubmitted" />
        </div>
      </template>
    </div>
  </el-drawer>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Close as CloseIcon, User } from '@element-plus/icons-vue'
import { getArbitrationDetailApi } from '@/api/claim'
import { claimStatusMeta, formatClaimTime } from '@/utils/claimStatus'
import { formatAvatarUrl } from '@/utils/url'
import EvidenceBoard from './EvidenceBoard.vue'
import PeerClaimsPanel from './PeerClaimsPanel.vue'
import ArbRecordTimeline from './ArbRecordTimeline.vue'
import ArbActionPanel from './ArbActionPanel.vue'

/**
 * 仲裁工作台抽屉：证据链（三栏 + AI 建议 + 审核核验留痕）/ 同物品申请人 /
 * 仲裁留痕 + 动作面板；动作完成后刷新详情并通知列表页
 */
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  claimId: { type: Number, default: null }
})

const emit = defineEmits(['update:modelValue', 'refresh'])

const router = useRouter()
const detail = ref(null)
const loading = ref(false)
const targetId = ref(null)

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const statusMeta = (status) => claimStatusMeta(status)
const timeText = (value) => (value ? formatClaimTime(value) : '—')

const load = async () => {
  if (!props.claimId) return
  loading.value = true
  try {
    const res = await getArbitrationDetailApi(props.claimId)
    if (res.success) {
      detail.value = res.data
      const awardable = (res.data?.peers || []).find((peer) => peer.current && peer.awardable)
      targetId.value = awardable ? awardable.id : null
    }
  } finally {
    loading.value = false
  }
}

const onSubmitted = () => {
  load()
  emit('refresh')
}

const openFound = () => {
  const id = detail.value?.foundItem?.id
  if (id) window.open(router.resolve(`/found/${id}`).href, '_blank')
}

const close = () => {
  visible.value = false
}

watch(() => props.modelValue, (value) => {
  if (value) {
    detail.value = null
    targetId.value = null
    load()
  }
})
</script>

<style scoped>
.arb-detail {
  display: flex;
  flex-direction: column;
  gap: 20px;
  padding: 4px 2px;
  min-height: 100%;
}

.arb-detail__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.arb-detail__head-main {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.arb-detail__badges {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.arb-detail__no {
  font-size: 13px;
  color: var(--lf-text-muted);
  font-variant-numeric: tabular-nums;
}

.arb-detail__item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 17px;
  font-weight: 600;
  color: var(--lf-text);
  cursor: pointer;
  width: fit-content;
}

.arb-detail__item:hover {
  color: var(--lf-primary);
}

.arb-detail__head-main > span {
  font-size: 12.5px;
}

.arb-parties {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.arb-party {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.arb-party__label {
  font-size: 12px;
}

.arb-party__body {
  display: flex;
  align-items: center;
  gap: 10px;
}

.arb-party__info {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.arb-party__name {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--lf-text);
}

.arb-party__info .text-muted {
  font-size: 12px;
}

.arb-detail__tail {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 20px;
  align-items: start;
  border-top: 1px solid var(--lf-border-light);
  padding-top: 18px;
}

.arb-detail__tail > :last-child {
  border-left: 1px solid var(--lf-border-light);
  padding-left: 20px;
}

@media (max-width: 768px) {
  .arb-parties {
    grid-template-columns: 1fr;
  }

  .arb-detail__tail {
    grid-template-columns: 1fr;
  }

  .arb-detail__tail > :last-child {
    border-left: none;
    padding-left: 0;
    border-top: 1px solid var(--lf-border-light);
    padding-top: 16px;
  }
}
</style>

<style>
/* 抽屉整体（append-to-body，样式需全局）：去默认头部内边距，给自定义头留位 */
.arb-drawer .el-drawer__body {
  padding: 20px 22px;
  overflow-y: auto;
}
</style>
