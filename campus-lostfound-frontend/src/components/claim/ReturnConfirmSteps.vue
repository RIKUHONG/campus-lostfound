<template>
  <div v-if="verifying || returned" class="rcs" :class="{ 'is-done': returned }">
    <div class="rcs-head">
      <span class="rcs-title">
        <el-icon><Box /></el-icon>归还双确认
      </span>
      <span class="rcs-hint text-muted">
        {{ returned ? '双方已确认，流程结束' : '双方各自确认后归还完成，防止单方误操作' }}
      </span>
    </div>

    <!-- 双确认进行中：两步状态 + 当前视角可执行的操作 -->
    <div v-if="verifying" class="rcs-body">
      <div class="rcs-steps">
        <div class="rcs-step" :class="stepState(handoverTime, canHandover)">
          <span class="rcs-dot" />
          <div class="rcs-step-main">
            <span class="rcs-step-label">拾获方 · 确认交还</span>
            <span class="rcs-step-time">{{ shortTime(handoverTime) || (canHandover ? '待你确认' : '等待对方确认') }}</span>
          </div>
        </div>
        <span class="rcs-link" :class="{ 'is-done': handoverTime }" />
        <div class="rcs-step" :class="stepState(receiveTime, canReceive)">
          <span class="rcs-dot" />
          <div class="rcs-step-main">
            <span class="rcs-step-label">认领方 · 确认收到</span>
            <span class="rcs-step-time">{{ shortTime(receiveTime) || (canReceive ? '待你确认' : '等待对方确认') }}</span>
          </div>
        </div>
      </div>
      <div class="rcs-actions">
        <el-button v-if="canHandover" type="primary" :loading="acting" @click="confirmHandover">
          确认已交还物品
        </el-button>
        <el-button v-else-if="canReceive" type="primary" :loading="acting" @click="confirmReceive">
          确认已收到物品
        </el-button>
        <span v-else class="rcs-waiting text-muted">
          <el-icon><Clock /></el-icon>对方确认后此处可继续操作
        </span>
      </div>
    </div>

    <!-- 双确认完成：完成态 + 感谢入口 -->
    <div v-else class="rcs-body">
      <div class="rcs-final">
        <span class="rcs-final-main">
          <el-icon class="rcs-final-icon"><CircleCheck /></el-icon>
          归还流程已完成
        </span>
        <span class="rcs-final-time text-muted">
          {{ shortTime(handoverTime) }} 交还 · {{ shortTime(receiveTime) }} 确认收到
        </span>
      </div>
      <div class="rcs-actions">
        <el-button
          v-if="!thankedByMe"
          text
          type="primary"
          :icon="Present"
          @click="thanksVisible = true"
        >
          写感谢评价
        </el-button>
        <span v-else class="chip">
          <el-icon><Present /></el-icon>已送出感谢
        </span>
      </div>
    </div>

    <ThanksDialog
      v-model:visible="thanksVisible"
      :claim="claim"
      @submitted="onThanksSubmitted"
    />
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Box, CircleCheck, Clock, Present } from '@element-plus/icons-vue'
import ThanksDialog from '@/components/thanks/ThanksDialog.vue'
import { handoverClaimApi, receiveClaimApi } from '@/api/claim'

/**
 * 归还双确认条：两步状态（拾获方交还 / 认领方收到）+ 当前视角可执行动作；
 * applicant 视角（我发起的）只可"确认收到"，review 视角（拾获者/staff 面板）只可"确认交还"；
 * 双确认完成自动弹感谢评价
 */
const props = defineProps({
  // ClaimDTO 行（mine 列表）或 ClaimReviewDTO（审核面板，双确认字段在 audit 上下文）
  claim: { type: Object, required: true },
  mode: { type: String, default: 'applicant' }
})

const emit = defineEmits(['changed'])

const acting = ref(false)
const thanksVisible = ref(false)

const auditCtx = computed(() => props.claim?.audit || {})
const status = computed(() => props.claim?.status)
const handoverTime = computed(() => props.claim?.handoverTime ?? auditCtx.value.handoverTime)
const receiveTime = computed(() => props.claim?.receiveTime ?? auditCtx.value.receiveTime)
const thankedByMe = computed(() =>
  props.mode === 'applicant' ? !!props.claim?.thankedByMe : !!auditCtx.value.thankedByMe
)
const verifying = computed(() => status.value === 1)
const returned = computed(() => status.value === 3)
// 认领方视角：待验证通过且尚未确认收到时可操作；审核面板视角以后端判定为准
const canReceive = computed(() =>
  props.mode === 'applicant'
    ? verifying.value && !receiveTime.value
    : !!auditCtx.value.canReceive
)
const canHandover = computed(() =>
  props.mode === 'applicant' ? false : !!auditCtx.value.canHandover
)

const stepState = (time, actionable) => (time ? 'is-done' : actionable ? 'is-active' : '')
const shortTime = (value) => (value ? String(value).replace('T', ' ').slice(5, 16) : '')

const confirmHandover = async () => {
  try {
    await ElMessageBox.confirm(
      '请确认已按约定将物品交还给认领人，确认后等待对方确认收到即完成归还。',
      '确认交还',
      { confirmButtonText: '确认交还', cancelButtonText: '再等等', type: 'info' }
    )
  } catch (e) {
    return
  }
  acting.value = true
  try {
    const res = await handoverClaimApi(props.claim.id)
    if (res.success) {
      ElMessage.success(res.message || '已确认交还')
      afterConfirm(res.data)
    } else {
      ElMessage.error(res.message || '确认交还失败')
    }
  } catch (e) {
    ElMessage.error('网络异常，请稍后重试')
  } finally {
    acting.value = false
  }
}

const confirmReceive = async () => {
  try {
    await ElMessageBox.confirm(
      '请确认已现场收到物品且核验无误，确认后等待拾获方确认交还即完成归还。',
      '确认收到',
      { confirmButtonText: '确认收到', cancelButtonText: '再等等', type: 'info' }
    )
  } catch (e) {
    return
  }
  acting.value = true
  try {
    const res = await receiveClaimApi(props.claim.id)
    if (res.success) {
      ElMessage.success(res.message || '已确认收到')
      afterConfirm(res.data)
    } else {
      ElMessage.error(res.message || '确认收到失败')
    }
  } catch (e) {
    ElMessage.error('网络异常，请稍后重试')
  } finally {
    acting.value = false
  }
}

// 双确认完成时自动引导感谢评价
const afterConfirm = (data) => {
  emit('changed')
  if (data?.returned) {
    setTimeout(() => {
      thanksVisible.value = true
    }, 350)
  }
}

const onThanksSubmitted = () => {
  emit('changed')
}
</script>

<style scoped>
.rcs {
  display: flex;
  flex-direction: column;
  gap: 10px;
  border: 1px solid rgba(14, 116, 144, 0.22);
  background: rgba(14, 116, 144, 0.035);
  border-radius: var(--lf-radius);
  padding: 10px 14px;
}

.rcs.is-done {
  border-color: rgba(47, 125, 81, 0.22);
  background: rgba(47, 125, 81, 0.04);
}

.rcs-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
}

.rcs-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #0e7490;
}

.is-done .rcs-title {
  color: #2f7d51;
}

.rcs-title .el-icon {
  font-size: 14px;
}

.rcs-hint {
  font-size: 11.5px;
}

.rcs-body {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

/* 两步状态 */
.rcs-steps {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  flex-wrap: wrap;
}

.rcs-step {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.rcs-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  border: 2px solid var(--lf-border);
  background: #fff;
  flex-shrink: 0;
}

.rcs-step.is-done .rcs-dot {
  border-color: rgba(14, 116, 144, 0.55);
  background: rgba(14, 116, 144, 0.55);
}

.rcs-step.is-active .rcs-dot {
  border-color: #0e7490;
  background: #0e7490;
  box-shadow: 0 0 0 3px rgba(14, 116, 144, 0.14);
}

.rcs-link {
  width: 26px;
  height: 1px;
  background: var(--lf-border);
  flex-shrink: 0;
}

.rcs-link.is-done {
  background: rgba(14, 116, 144, 0.45);
}

.rcs-step-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.rcs-step-label {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--lf-text-secondary);
  white-space: nowrap;
}

.rcs-step.is-active .rcs-step-label {
  color: #0e7490;
}

.rcs-step-time {
  font-size: 11.5px;
  color: var(--lf-text-muted);
  white-space: nowrap;
}

.rcs-step.is-active .rcs-step-time {
  color: #0e7490;
  opacity: 0.85;
}

.rcs-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.rcs-waiting {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
}

.rcs-waiting .el-icon {
  font-size: 13px;
  opacity: 0.7;
}

/* 完成态 */
.rcs-final {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  min-width: 0;
}

.rcs-final-main {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #2f7d51;
}

.rcs-final-icon {
  font-size: 15px;
}

.rcs-final-time {
  font-size: 12px;
}

.rcs-actions .chip .el-icon {
  font-size: 12px;
}

@media (max-width: 768px) {
  .rcs-body {
    flex-direction: column;
    align-items: stretch;
  }

  .rcs-actions {
    justify-content: flex-start;
  }

  .rcs-steps {
    gap: 8px;
  }

  .rcs-link {
    width: 14px;
  }
}
</style>
