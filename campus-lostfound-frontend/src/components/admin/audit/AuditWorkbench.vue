<template>
  <div class="audit-workbench" :class="{ 'is-mobile': isMobile }">
    <aside class="workbench-queue">
      <AuditQueueList ref="queueRef" :counts="counts" @select="handleSelect" />
    </aside>

    <section class="workbench-main">
      <AuditDetailPanel
        :detail="detail"
        :loading="detailLoading"
        :busy="busy"
        sticky-actions
        @action="handleAction"
      />
    </section>

    <AuditReasonDialog
      v-model:visible="rejectVisible"
      title="驳回信息"
      :tip="`驳回后「${detail?.title || ''}」将被关闭，发布者会收到含驳回理由的站内信，可修改后重新提交。`"
      placeholder="请填写驳回理由（2-200 字）"
      confirm-text="确认驳回"
      type="danger"
      :presets="REJECT_PRESETS"
      :loading="busy"
      @confirm="submitReason('reject', $event)"
    />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import AuditQueueList from './AuditQueueList.vue'
import AuditDetailPanel from './AuditDetailPanel.vue'
import AuditReasonDialog from './AuditReasonDialog.vue'
import { getAuditDetailApi } from '@/api/audit'
import { useAuditAction } from '@/composables/useAuditAction'
import { useIsMobile } from '@/composables/useResponsive'

/**
 * 审核工作台：左侧待审队列 + 右侧详情预览与审核操作（三段式）
 */
defineProps({
  counts: { type: Object, default: () => ({ found: {}, lost: {} }) }
})

const emit = defineEmits(['changed'])

const REJECT_PRESETS = ['描述与物品明显不符', '疑似违规内容', '信息不完整，无法核实', '图片与物品不一致']

const isMobile = useIsMobile()
const queueRef = ref(null)
const detail = ref(null)
const detailLoading = ref(false)
const rejectVisible = ref(false)
const { busy, runAudit } = useAuditAction()

const handleSelect = async (item) => {
  detail.value = item
  if (!item) return
  detailLoading.value = true
  try {
    const res = await getAuditDetailApi(item.type, item.id)
    if (res.success) {
      detail.value = res.data
    }
  } finally {
    detailLoading.value = false
  }
}

const handleAction = (action) => {
  if (action === 'reject') {
    rejectVisible.value = true
    return
  }
  execute(action)
}

const submitReason = (action, reason) => {
  rejectVisible.value = false
  execute(action, reason)
}

const execute = async (action, reason) => {
  const ok = await runAudit(detail.value, action, reason)
  if (ok) {
    emit('changed')
    queueRef.value?.reload()
  }
}
</script>

<style scoped>
.audit-workbench {
  display: grid;
  grid-template-columns: 344px minmax(0, 1fr);
  gap: 16px;
  align-items: stretch;
  height: calc(100vh - 302px);
  min-height: 460px;
}

.workbench-queue {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  overflow: hidden;
  min-height: 0;
}

.workbench-main {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 20px 22px;
  overflow-y: auto;
  min-height: 0;
}

@media (max-width: 992px) {
  .audit-workbench {
    grid-template-columns: 1fr;
    height: auto;
  }

  .workbench-queue {
    max-height: 340px;
  }

  .workbench-main {
    overflow: visible;
    min-height: 420px;
  }
}

@media (max-width: 768px) {
  .workbench-queue {
    max-height: 300px;
  }

  .workbench-main {
    padding: 16px 14px;
  }
}
</style>
