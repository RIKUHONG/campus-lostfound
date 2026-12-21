<template>
  <section class="arb-act">
    <h4 class="arb-act__title">仲裁处理</h4>

    <p v-if="deniedReason" class="arb-act__denied text-muted">{{ deniedReason }}</p>

    <template v-else>
      <div class="arb-act__segs">
        <button
          type="button"
          class="arb-act__seg"
          :class="{ 'is-active': action === 'award', 'is-disabled': !detail.canAward }"
          :disabled="!detail.canAward"
          @click="switchAction('award')"
        >
          强制判定归属
        </button>
        <button
          type="button"
          class="arb-act__seg"
          :class="{ 'is-active': action === 'close', 'is-disabled': !detail.canClose }"
          :disabled="!detail.canClose"
          @click="switchAction('close')"
        >
          关闭双方
        </button>
      </div>

      <p class="arb-act__hint text-muted">
        {{ action === 'award'
          ? '将物品判定给指定申请人：目标单转验证通过（物品转待认领），其余进行中申请自动关闭，双方收到站内信。'
          : '关闭当前争议及该物品全部进行中的认领申请，物品回到招领中重新开放认领，双方收到站内信。' }}
      </p>

      <div v-if="action === 'award'" class="arb-act__target" :class="{ 'is-missing': missingTarget }">
        <template v-if="targetPeer">
          <span class="text-muted">判定对象</span>
          <span class="arb-act__target-main">
            {{ targetPeer.claimNo }} · {{ targetPeer.applicant?.nickname || '未知用户' }}
          </span>
          <span class="lf-status" :class="'tone-' + statusMeta(targetPeer.status).tone">{{ targetPeer.statusLabel }}</span>
        </template>
        <template v-else>
          <span class="text-muted">{{ missingTarget ? '请选择判定对象' : '在上方申请列表点选判定对象' }}</span>
        </template>
      </div>

      <el-input
        v-model="reason"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        resize="none"
        placeholder="仲裁说明（必填，2-200 字）：写明判定依据或关闭原因，将写入留痕并随站内信通知双方"
      />

      <div class="arb-act__footer">
        <span class="text-muted">动作写入仲裁留痕，争议单置为已仲裁</span>
        <el-button
          type="primary"
          :loading="submitting"
          :disabled="!canSubmit"
          @click="submit"
        >
          {{ action === 'award' ? '确认判定归属' : '确认关闭双方' }}
        </el-button>
      </div>
    </template>
  </section>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { arbitrationActionApi } from '@/api/claim'
import { claimStatusMeta } from '@/utils/claimStatus'

/**
 * 仲裁动作面板：判定归属（指定申请人）/ 关闭双方（说明必填），
 * 提交前二次确认动作摘要，成功后回调整列表与留痕
 */
const props = defineProps({
  detail: { type: Object, required: true },
  targetId: { type: Number, default: null }
})

const emit = defineEmits(['submitted'])

const action = ref(props.detail.canAward ? 'award' : 'close')
const reason = ref('')
const submitting = ref(false)
const missingTarget = ref(false)

const deniedReason = computed(() => {
  if (props.detail.canAward || props.detail.canClose) return ''
  return props.detail.deniedReason || '当前状态不支持仲裁动作'
})

const targetPeer = computed(() =>
  (props.detail.peers || []).find((peer) => peer.id === props.targetId) || null)

const canSubmit = computed(() => {
  if (submitting.value) return false
  if (!reason.value || reason.value.trim().length < 2) return false
  if (action.value === 'award') {
    return Boolean(props.detail.canAward && targetPeer.value?.awardable)
  }
  return Boolean(props.detail.canClose)
})

watch(() => props.detail.id, () => {
  action.value = props.detail.canAward ? 'award' : 'close'
  reason.value = ''
  missingTarget.value = false
})

const switchAction = (next) => {
  if ((next === 'award' && !props.detail.canAward) || (next === 'close' && !props.detail.canClose)) return
  action.value = next
}

const statusMeta = (status) => claimStatusMeta(status)

const submit = async () => {
  if (action.value === 'award' && !targetPeer.value) {
    missingTarget.value = true
    ElMessage.warning('请先在上方申请列表点选判定归属对象')
    return
  }
  const summary = action.value === 'award'
    ? `将物品判定给 ${targetPeer.value.claimNo}（${targetPeer.value.applicant?.nickname || '未知用户'}），目标单转验证通过，其余进行中申请自动关闭`
    : '当前争议及该物品全部进行中的认领申请将被关闭，物品回到招领中重新开放认领'
  try {
    await ElMessageBox.confirm(
      `${summary}。仲裁说明「${reason.value.trim()}」将写入留痕并通知双方，确认执行？`,
      '仲裁确认',
      { confirmButtonText: '确认执行', cancelButtonText: '再想想', type: 'warning' }
    )
  } catch {
    return
  }

  submitting.value = true
  try {
    const res = await arbitrationActionApi(props.detail.id, {
      action: action.value,
      targetClaimId: action.value === 'award' ? props.targetId : undefined,
      reason: reason.value.trim()
    })
    if (res.success) {
      ElMessage.success(res.message || '仲裁动作已执行')
      reason.value = ''
      missingTarget.value = false
      emit('submitted')
    }
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.arb-act {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.arb-act__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.arb-act__denied {
  font-size: 12.5px;
  line-height: 1.7;
}

.arb-act__segs {
  display: flex;
  gap: 4px;
  padding: 4px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: var(--lf-bg-soft);
}

.arb-act__seg {
  flex: 1;
  padding: 7px 10px;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  font-size: 13px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  white-space: nowrap;
  transition: all var(--lf-transition);
}

.arb-act__seg.is-disabled {
  cursor: not-allowed;
  opacity: 0.45;
}

.arb-act__seg.is-active {
  background: #fff;
  color: var(--lf-primary);
  font-weight: 600;
  box-shadow: 0 1px 2px rgba(31, 35, 41, 0.06);
}

.arb-act__hint {
  font-size: 12.5px;
  line-height: 1.7;
}

.arb-act__target {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 9px 12px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  background: var(--lf-bg-soft);
  font-size: 12.5px;
}

.arb-act__target.is-missing {
  border-color: rgba(192, 64, 47, 0.35);
}

.arb-act__target-main {
  font-weight: 500;
  color: var(--lf-text);
}

.arb-act__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.arb-act__footer span {
  font-size: 12px;
}

@media (max-width: 768px) {
  .arb-act__footer {
    flex-direction: column-reverse;
    align-items: stretch;
  }
}
</style>
