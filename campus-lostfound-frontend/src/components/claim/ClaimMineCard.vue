<template>
  <article class="cmc">
    <div class="cmc-main">
      <!-- 物品行 -->
      <div class="cmc-item">
        <div class="cmc-cover" @click="goFound">
          <el-image :src="coverUrl" fit="cover" class="cmc-img">
            <template #error>
              <div class="cmc-img cmc-fallback"><el-icon><Picture /></el-icon></div>
            </template>
          </el-image>
        </div>
        <div class="cmc-item-info">
          <div class="cmc-item-titleline">
            <span class="cmc-title" @click="goFound">{{ found?.title || '物品信息已失效' }}</span>
            <span class="lf-status" :class="'tone-' + statusMeta.tone">
              <span class="dot" />{{ claim.statusLabel }}
            </span>
            <span v-if="found?.sensitive" class="chip">证件卡类</span>
          </div>
          <div class="cmc-meta text-muted">
            <span class="cmc-no">{{ claim.claimNo }}</span>
            <span v-if="found?.categoryName" class="cmc-meta-item">{{ found.categoryName }}</span>
            <span class="cmc-meta-item">
              <el-icon><Clock /></el-icon>{{ shortTime(found?.pickupTime) }} 拾获
            </span>
            <span class="cmc-meta-item is-ellipsis">
              <el-icon><Location /></el-icon>{{ found?.locationName || '地点未填写' }}
            </span>
            <span class="cmc-meta-item">提交于 {{ shortTime(claim.createTime) }}</span>
          </div>
        </div>
        <div class="cmc-item-side">
          <span v-if="claim.lostItem" class="chip cmc-lost-chip" @click="goLost">
            <el-icon><Link /></el-icon>关联寻物
          </span>
        </div>
      </div>

      <!-- 状态时间线（两视角共用组件） -->
      <ClaimTimeline :claim="claim" />

      <!-- 我提交的独有特征描述（可展开回看） -->
      <div class="cmc-desc" :class="{ 'is-open': descOpen }">
        <button type="button" class="cmc-desc-toggle" @click="descOpen = !descOpen">
          <el-icon class="cmc-desc-icon" :class="{ 'is-open': descOpen }"><ArrowDown /></el-icon>
          我提交的特征描述
        </button>
        <p v-show="descOpen" class="cmc-desc-text">{{ claim.featureDesc }}</p>
      </div>

      <!-- 结果区：拒绝理由 / 核验意见 / 归还进展 -->
      <div v-if="claim.status === 2" class="cmc-result is-reject">
        <span class="cmc-result-label">
          <el-icon><CircleClose /></el-icon>拒绝理由
        </span>
        <span class="cmc-result-text">{{ claim.auditReason || '—' }}</span>
        <span class="cmc-result-actions">
          <el-button
            v-if="claim.dispute !== 1"
            text type="danger" size="small"
            :icon="ChatLineSquare"
            @click="disputeVisible = true"
          >
            发起争议
          </el-button>
          <span v-else class="cmc-disputed text-muted">
            <el-icon><Warning /></el-icon>争议处理中，等待平台仲裁
          </span>
        </span>
      </div>
      <div v-else-if="claim.status === 4" class="cmc-result is-closed">
        <span class="cmc-result-label">
          <el-icon><CircleClose /></el-icon>关闭原因
        </span>
        <span class="cmc-result-text">{{ claim.auditReason || '已被他人认领' }}</span>
      </div>
      <template v-else-if="claim.status === 1">
        <div class="cmc-result is-pass">
          <span class="cmc-result-label">
            <el-icon><CircleCheck /></el-icon>{{ claim.verifyTypeLabel || '核验意见' }}
          </span>
          <span class="cmc-result-text">{{ claim.auditReason || '已通过验证' }}</span>
        </div>
        <!-- 归还双确认：两步确认 + 完成后感谢入口 -->
        <ReturnConfirmSteps :claim="claim" mode="applicant" @changed="emit('changed')" />
      </template>
      <ReturnConfirmSteps
        v-else-if="claim.status === 3"
        :claim="claim"
        mode="applicant"
        @changed="emit('changed')"
      />
      <div v-else class="cmc-pending text-muted">
        <el-icon><Clock /></el-icon>已通知拾获方核验<template v-if="claim.pendingCount > 1">，该物品共 {{ claim.pendingCount }} 条申请在验证中</template>
      </div>
    </div>

    <!-- 发起争议确认 -->
    <el-dialog
      v-model="disputeVisible"
      title="发起争议"
      width="440px"
      append-to-body
    >
      <p class="cmc-dispute-tip text-muted">
        争议提交后平台仲裁将介入，审核方与你的完整描述、AI 比对记录都会作为证据留痕。
        请确认你对拒绝结果有充分理由。
      </p>
      <template #footer>
        <el-button @click="disputeVisible = false">取消</el-button>
        <el-button type="danger" :loading="disputing" @click="submitDispute">确认发起争议</el-button>
      </template>
    </el-dialog>
  </article>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowDown, ChatLineSquare, CircleCheck, CircleClose, Clock,
  Link, Location, Picture, Warning
} from '@element-plus/icons-vue'
import ClaimTimeline from '@/components/claim/ClaimTimeline.vue'
import ReturnConfirmSteps from '@/components/claim/ReturnConfirmSteps.vue'
import { disputeClaimApi } from '@/api/claim'
import { claimStatusMeta } from '@/utils/claimStatus'
import { formatImageUrl } from '@/utils/url'
import { getCategoryFallbackImage } from '@/utils/categoryImages'

/**
 * 我发起的认领行：物品摘要 + 状态时间线 + 我提交的描述回看 +
 * 拒绝理由可见并可发起争议；已归还显示双确认时间
 */
const props = defineProps({
  claim: { type: Object, required: true }
})

const emit = defineEmits(['changed'])

const router = useRouter()
const found = computed(() => props.claim.foundItem)
const statusMeta = computed(() => claimStatusMeta(props.claim.status))
const descOpen = ref(false)
const disputeVisible = ref(false)
const disputing = ref(false)

const coverUrl = computed(() =>
  found.value?.coverImage
    ? formatImageUrl(found.value.coverImage)
    : getCategoryFallbackImage(found.value?.categoryName)
)

const shortTime = (value) => (value ? String(value).replace('T', ' ').slice(5, 16) : '—')

const goFound = () => {
  if (found.value?.id) router.push(`/found/${found.value.id}`)
}

const goLost = () => {
  if (props.claim.lostItem?.id) router.push(`/lost/${props.claim.lostItem.id}`)
}

const submitDispute = async () => {
  disputing.value = true
  try {
    const res = await disputeClaimApi(props.claim.id)
    if (res.success) {
      ElMessage.success(res.message || '已发起争议，平台仲裁流程将介入')
      disputeVisible.value = false
      emit('changed')
    }
  } catch (e) {
    // 拦截器已提示
  } finally {
    disputing.value = false
  }
}
</script>

<style scoped>
.cmc {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 16px 18px;
  transition: border-color var(--lf-transition);
}

.cmc:hover {
  border-color: rgba(37, 99, 235, 0.26);
}

.cmc-main {
  display: flex;
  flex-direction: column;
  gap: 13px;
}

/* 物品行 */

.cmc-item {
  display: flex;
  align-items: center;
  gap: 12px;
}

.cmc-cover {
  width: 56px;
  height: 56px;
  flex-shrink: 0;
  border-radius: var(--lf-radius);
  overflow: hidden;
  cursor: pointer;
}

.cmc-img {
  width: 100%;
  height: 100%;
}

.cmc-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--lf-bg-soft);
  color: var(--lf-text-muted);
}

.cmc-item-info {
  flex: 1;
  min-width: 0;
}

.cmc-item-titleline {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 4px;
}

.cmc-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--lf-text);
  cursor: pointer;
  max-width: 340px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color var(--lf-transition);
}

.cmc-title:hover {
  color: var(--lf-primary);
}

.cmc .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.85;
}

.cmc-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12px;
}

.cmc-no {
  font-family: 'SF Mono', Consolas, monospace;
  letter-spacing: 0.3px;
}

.cmc-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.cmc-meta-item .el-icon {
  font-size: 12.5px;
  opacity: 0.7;
}

.cmc-meta-item.is-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 200px;
}

.cmc-item-side {
  flex-shrink: 0;
}

.cmc-lost-chip {
  cursor: pointer;
  transition: all var(--lf-transition);
}

.cmc-lost-chip:hover {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.cmc-lost-chip .el-icon {
  font-size: 12px;
}

/* 描述回看 */

.cmc-desc-toggle {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: none;
  background: transparent;
  padding: 0;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: color var(--lf-transition);
}

.cmc-desc-toggle:hover {
  color: var(--lf-primary);
}

.cmc-desc-icon {
  font-size: 12px;
  transition: transform var(--lf-transition);
}

.cmc-desc-icon.is-open {
  transform: rotate(180deg);
}

.cmc-desc-text {
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--lf-text-secondary);
  white-space: pre-wrap;
  word-break: break-word;
  margin: 8px 0 0;
  padding: 9px 12px;
  border-left: 2px solid rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
  border-radius: 0 8px 8px 0;
}

/* 结果区 */

.cmc-result {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 12.5px;
  border-radius: var(--lf-radius);
  padding: 8px 12px;
  border: 1px solid var(--lf-border-light);
}

.cmc-result.is-reject {
  background: rgba(192, 64, 47, 0.04);
  border-color: rgba(192, 64, 47, 0.2);
}

.cmc-result.is-pass {
  background: rgba(47, 125, 81, 0.04);
  border-color: rgba(47, 125, 81, 0.2);
}

.cmc-result.is-closed {
  background: var(--lf-bg-soft);
}

.cmc-result-label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-weight: 600;
  color: var(--lf-text-secondary);
  flex-shrink: 0;
}

.is-reject .cmc-result-label {
  color: #c0402f;
}

.is-pass .cmc-result-label {
  color: #2f7d51;
}

.cmc-result-label .el-icon {
  font-size: 14px;
}

.cmc-result-text {
  color: var(--lf-text-secondary);
  min-width: 0;
  flex: 1;
}

.cmc-result-actions {
  flex-shrink: 0;
}

.cmc-disputed {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
}

.cmc-wait {
  font-size: 12px;
  flex-shrink: 0;
}

.cmc-pending {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
}

.cmc-pending .el-icon {
  font-size: 13px;
  opacity: 0.7;
}

.cmc-dispute-tip {
  font-size: 13px;
  line-height: 1.7;
  margin: 0;
}

@media (max-width: 768px) {
  .cmc {
    padding: 14px;
  }

  .cmc-title {
    max-width: 180px;
  }

  .cmc-item-side {
    display: none;
  }

  .cmc-meta-item.is-ellipsis {
    max-width: 150px;
  }
}
</style>
