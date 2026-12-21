<template>
  <div v-loading="loading" class="audit-detail">
    <div v-if="!detail && !loading" class="detail-empty">
      <el-icon class="detail-empty__icon"><DocumentChecked /></el-icon>
      <p class="text-muted">从左侧队列选择一条待审信息，这里将展示完整内容用于审核判断</p>
    </div>

    <template v-if="detail">
      <header class="detail-head">
        <div class="detail-head__main">
          <div class="detail-title-line">
            <span class="chip" :class="isFound ? 'chip-primary' : ''">{{ isFound ? '拾获招领' : '寻物启事' }}</span>
            <h3 class="detail-title">{{ detail.title }}</h3>
            <span class="lf-status" :class="'tone-' + statusMeta.tone">{{ detail.statusLabel || statusMeta.label }}</span>
          </div>
          <div class="detail-chips">
            <span v-if="detail.sensitive" class="chip">证件卡类 · 原文可见</span>
            <span v-if="detail.source === 'staff'" class="chip">招领处入库</span>
            <span v-if="detail.depotNo" class="chip">台账 {{ detail.depotNo }}</span>
            <span class="text-muted detail-chips__time">
              提交于 {{ shortTime(detail.createTime) }} · {{ detail.viewCount || 0 }} 次浏览
            </span>
          </div>
        </div>
      </header>

      <div v-if="detail.sensitiveHits?.length" class="detail-warning">
        <el-icon><WarningFilled /></el-icon>
        <span class="detail-warning__text">命中 {{ detail.sensitiveHits.length }} 个违禁词：</span>
        <span v-for="word in detail.sensitiveHits" :key="word" class="detail-warning__word">{{ word }}</span>
      </div>

      <div class="detail-grid">
        <section class="detail-block">
          <h4 class="detail-block__title">登记信息</h4>
          <dl class="detail-fields">
            <div class="detail-field">
              <dt>物品分类</dt>
              <dd>{{ detail.categoryName || '未分类' }}</dd>
            </div>
            <div class="detail-field">
              <dt>{{ isFound ? '拾获时间' : '丢失时间' }}</dt>
              <dd>{{ detail.itemTime || '—' }}</dd>
            </div>
            <div class="detail-field">
              <dt>{{ isFound ? '拾获地点' : '最后出现地点' }}</dt>
              <dd>
                {{ detail.locationName || '未填写' }}
                <span v-if="detail.locationDetail" class="text-muted">（{{ detail.locationDetail }}）</span>
              </dd>
            </div>
            <div class="detail-field">
              <dt>发布者</dt>
              <dd class="detail-publisher">
                <el-avatar :size="22" :src="formatAvatarUrl(detail.publisher?.avatar)">
                  <el-icon :size="12"><User /></el-icon>
                </el-avatar>
                <span>{{ detail.publisher?.nickname || '未知用户' }}</span>
                <span v-if="detail.publisher?.role === 'staff'" class="chip">招领处</span>
                <span v-else-if="detail.publisher?.role === 'admin'" class="chip">管理员</span>
              </dd>
            </div>
          </dl>
        </section>

        <section class="detail-block">
          <h4 class="detail-block__title">AI 识别特征</h4>
          <template v-if="hasAiFeatures">
            <div class="detail-ai__chips">
              <span v-if="ai.color" class="chip">颜色 · {{ ai.color }}</span>
              <span v-if="ai.brand" class="chip">品牌 · {{ ai.brand }}</span>
              <span v-if="ai.model" class="chip">型号 · {{ ai.model }}</span>
              <span v-if="ai.valueRange" class="chip">价值 · {{ ai.valueRange }}</span>
              <span v-for="feature in ai.styleFeatures || []" :key="'s-' + feature" class="chip">{{ feature }}</span>
              <span v-for="feature in ai.distinctFeatures || []" :key="'d-' + feature" class="chip chip-primary">{{ feature }}</span>
            </div>
            <p v-if="ai.summary" class="detail-ai__summary text-muted">{{ ai.summary }}</p>
          </template>
          <p v-else class="text-muted detail-ai__empty">
            <span class="chip">手动登记</span>
            发布时未使用 AI 识别，依据描述与图片人工判断
          </p>
        </section>
      </div>

      <section v-if="detail.images?.length" class="detail-block">
        <h4 class="detail-block__title">物品照片（{{ detail.images.length }}）</h4>
        <div class="detail-images">
          <el-image
            v-for="(image, index) in detail.images"
            :key="image"
            :src="formatImageUrl(image)"
            fit="cover"
            class="detail-image"
            :preview-src-list="previewList"
            :initial-index="index"
            preview-teleported
            hide-on-click-modal
          >
            <template #error>
              <div class="detail-image detail-image--fallback"><el-icon><Picture /></el-icon></div>
            </template>
          </el-image>
        </div>
      </section>

      <section class="detail-block">
        <h4 class="detail-block__title">详细描述</h4>
        <div class="detail-description">
          <SensitiveHighlight :text="detail.description || '（无描述）'" :words="detail.sensitiveHits || []" />
        </div>
      </section>

      <footer v-if="detail.auditUserName || detail.rejectReason || detail.closeReason" class="detail-audit-trail">
        <template v-if="detail.auditUserName">
          <span class="text-muted">审核人 {{ detail.auditUserName }} · {{ shortTime(detail.auditTime) }}</span>
        </template>
        <span v-if="detail.rejectReason" class="detail-audit-trail__reason">驳回理由：{{ detail.rejectReason }}</span>
        <span v-if="detail.closeReason" class="detail-audit-trail__reason">关闭原因：{{ detail.closeReason }}</span>
      </footer>

      <footer v-if="showActions && actions.length" class="detail-actions" :class="{ 'is-sticky': stickyActions }">
        <p class="detail-actions__hint text-muted">
          <el-icon><InfoFilled /></el-icon>
          审核通过后信息立即进入{{ isFound ? '招领' : '寻物' }}大厅，并自动触发 AI 智能匹配
        </p>
        <div class="detail-actions__buttons">
          <template v-for="action in actions" :key="action.key">
            <el-button
              v-if="action.key === 'pass'"
              type="primary"
              :loading="busy"
              @click="emit('action', 'pass')"
            >
              通过审核
            </el-button>
            <el-button
              v-else
              :type="action.type"
              :plain="action.plain"
              :disabled="busy"
              @click="emit('action', action.key)"
            >
              {{ action.label }}
            </el-button>
          </template>
        </div>
      </footer>
    </template>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import {
  DocumentChecked, WarningFilled, User, Picture, InfoFilled
} from '@element-plus/icons-vue'
import { formatImageUrl, formatAvatarUrl } from '@/utils/url'
import { foundStatusMeta, lostStatusMeta } from '@/utils/itemStatus'
import SensitiveHighlight from '@/components/common/SensitiveHighlight.vue'

/**
 * 审核详情预览面板（工作台右侧 / 生命周期抽屉复用）
 * 仅展示与事件抛出，动作执行（API/理由弹窗）由父组件完成
 */
const props = defineProps({
  detail: { type: Object, default: null },
  loading: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
  showActions: { type: Boolean, default: true },
  stickyActions: { type: Boolean, default: false }
})

const emit = defineEmits(['action'])

const isFound = computed(() => props.detail?.type === 'found')
const statusMeta = computed(() =>
  isFound.value ? foundStatusMeta(props.detail?.status) : lostStatusMeta(props.detail?.status)
)
const ai = computed(() => props.detail?.aiFeatures || {})

const hasAiFeatures = computed(() => {
  const features = ai.value
  return Boolean(
    features.categoryName || features.color || features.brand || features.model
      || features.valueRange || features.summary
      || features.styleFeatures?.length || features.distinctFeatures?.length
  )
})

const previewList = computed(() => (props.detail?.images || []).map((image) => formatImageUrl(image)))

// 按当前状态给出可用动作：0 待审核（通过/驳回）；招领 1/2、寻物 1（违规下架）
const actions = computed(() => {
  if (!props.detail) return []
  const status = props.detail.status
  if (status === 0) {
    return [
      { key: 'pass', label: '通过审核' },
      { key: 'reject', label: '驳回', type: 'danger', plain: true }
    ]
  }
  const takedownStates = isFound.value ? [1, 2] : [1]
  if (takedownStates.includes(status)) {
    return [{ key: 'takedown', label: '违规下架', type: 'danger', plain: true }]
  }
  return []
})

const shortTime = (value) => (value ? String(value).slice(5, 16) : '—')
</script>

<style scoped>
.audit-detail {
  min-height: 320px;
  display: flex;
  flex-direction: column;
}

.detail-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 80px 20px;
  text-align: center;
}

.detail-empty__icon {
  font-size: 46px;
  color: rgba(37, 99, 235, 0.32);
}

.detail-empty p {
  font-size: 13px;
  max-width: 300px;
  line-height: 1.7;
}

.detail-head {
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.detail-title-line {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.detail-title {
  font-size: 17px;
  font-weight: 600;
  color: var(--lf-text);
  line-height: 1.45;
  word-break: break-all;
}

.detail-chips {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 9px;
}

.detail-chips__time {
  font-size: 12px;
  margin-left: auto;
}

.detail-warning {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 14px;
  padding: 8px 12px;
  border: 1px solid rgba(220, 38, 38, 0.22);
  border-radius: var(--lf-radius);
  background: rgba(220, 38, 38, 0.05);
  font-size: 12.5px;
  color: #b91c1c;
}

.detail-warning .el-icon {
  font-size: 14px;
  flex-shrink: 0;
}

.detail-warning__word {
  font-weight: 600;
  padding: 0 6px;
  border-radius: 999px;
  background: rgba(220, 38, 38, 0.1);
}

.detail-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 0 28px;
}

.detail-block {
  padding: 16px 0 4px;
}

.detail-block__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
  margin-bottom: 10px;
}

.detail-fields {
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.detail-field {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr);
  gap: 10px;
  font-size: 13px;
  line-height: 1.6;
}

.detail-field dt {
  color: var(--lf-text-muted);
}

.detail-field dd {
  color: var(--lf-text);
  word-break: break-all;
}

.detail-publisher {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.detail-ai__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.detail-ai__summary {
  font-size: 12.5px;
  line-height: 1.7;
  margin-top: 8px;
}

.detail-ai__empty {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  line-height: 1.7;
}

.detail-images {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.detail-image {
  width: 84px;
  height: 84px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  cursor: zoom-in;
}

.detail-image--fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
  background: var(--lf-bg-soft);
  cursor: default;
}

.detail-description {
  font-size: 13.5px;
  line-height: 1.75;
  color: var(--lf-text);
  background: var(--lf-bg-soft);
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  padding: 12px 14px;
}

.detail-audit-trail {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--lf-border-light);
  font-size: 12.5px;
}

.detail-audit-trail__reason {
  color: #b45309;
}

.detail-actions {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--lf-border-light);
}

.detail-actions.is-sticky {
  position: sticky;
  bottom: 0;
  background: #fff;
}

.detail-actions__hint {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  margin-bottom: 10px;
}

.detail-actions__hint .el-icon {
  font-size: 13px;
  opacity: 0.7;
}

.detail-actions__buttons {
  display: flex;
  gap: 10px;
}

@media (max-width: 768px) {
  .detail-grid {
    grid-template-columns: 1fr;
  }

  .detail-chips__time {
    margin-left: 0;
    width: 100%;
  }

  .detail-actions__buttons .el-button {
    flex: 1;
  }
}
</style>
