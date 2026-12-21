<template>
  <section class="ev-board">
    <div class="ev-columns">
      <!-- 栏一：申请人提交的独有特征描述 + 关联寻物佐证 -->
      <div class="ev-col">
        <h4 class="ev-col__title"><span class="ev-no">01</span>申请人描述</h4>
        <p class="ev-desc">{{ detail.featureDesc || '—' }}</p>
        <template v-if="detail.lostItem">
          <div class="ev-subhead">关联寻物启事</div>
          <div class="ev-lost">
            <span class="ev-lost__title">{{ detail.lostItem.title }}</span>
            <span class="text-muted">{{ lostLine }}</span>
            <p v-if="detail.lostItem.description" class="ev-lost__desc text-muted">
              {{ detail.lostItem.description }}
            </p>
          </div>
        </template>
        <div v-else class="ev-none text-muted">未关联寻物启事（凭独有特征描述申请）</div>
      </div>

      <!-- 栏二：物品登记描述 + 图片 -->
      <div class="ev-col">
        <h4 class="ev-col__title"><span class="ev-no">02</span>物品登记</h4>
        <div v-if="images.length" class="ev-gallery">
          <el-image
            v-for="(img, index) in images"
            :key="index"
            :src="formatImageUrl(img)"
            fit="cover"
            class="ev-shot"
            :preview-src-list="previewList"
            :initial-index="index"
            preview-teleported
          >
            <template #error>
              <div class="ev-shot ev-shot--fallback"><el-icon><Picture /></el-icon></div>
            </template>
          </el-image>
        </div>
        <p class="ev-desc">{{ detail.foundItem?.description || '—' }}</p>
        <div class="ev-meta">
          <span v-if="found.categoryName" class="chip">{{ found.categoryName }}</span>
          <span v-if="found.sensitive" class="chip chip-primary">证件卡类</span>
          <span v-if="found.source === 'staff'" class="chip">招领处代管</span>
        </div>
        <div class="ev-lines text-muted">
          <span>拾获 {{ timeText(found.pickupTime) }}</span>
          <span>{{ found.locationName || '地点未登记' }}<template v-if="found.locationDetail"> · {{ found.locationDetail }}</template></span>
        </div>
      </div>

      <!-- 栏三：发布时 AI 识别特征 -->
      <div class="ev-col">
        <h4 class="ev-col__title">
          <span class="ev-no">03</span>AI 识别特征
          <span v-if="!hasFeatures" class="chip">手动登记</span>
        </h4>
        <template v-if="hasFeatures">
          <div class="ev-meta">
            <span v-if="features.categoryName" class="chip">{{ features.categoryName }}</span>
            <span v-if="features.color" class="chip">{{ features.color }}</span>
            <span v-if="features.brand" class="chip">{{ features.brand }}</span>
            <span v-if="features.model" class="chip">{{ features.model }}</span>
            <span v-if="features.valueRange" class="chip">{{ features.valueRange }}</span>
          </div>
          <div v-if="featureChips.length" class="ev-meta">
            <span v-for="chip in featureChips" :key="chip" class="chip">{{ chip }}</span>
          </div>
          <p v-if="features.summary" class="ev-summary text-muted">{{ features.summary }}</p>
        </template>
        <div v-else class="ev-none text-muted">该物品未使用 AI 识别登记，特征以发布者手动填写为准</div>
      </div>
    </div>

    <!-- AI 辅助比对建议：弱提示条，仅供参考（与审核面板同口径：不可用时展示真实原因） -->
    <div v-if="advice && advice.available === false" class="ev-advice is-auditing">
      <span class="lf-status tone-auditing">AI 比对不可用</span>
      <div class="ev-advice__body">
        <p class="text-muted">{{ advice.message || 'AI 比对暂不可用' }}，请结合三栏证据人工判断</p>
      </div>
    </div>
    <div v-else-if="advice" class="ev-advice" :class="'is-' + adviceTone">
      <span class="lf-status" :class="'tone-' + adviceTone">{{ advice.advice || '需人工核验' }}</span>
      <div class="ev-advice__body">
        <p>{{ advice.reason || '模型未返回依据，请结合三栏证据人工判断' }}</p>
        <span class="text-muted">
          把握度 {{ advice.confidence ?? '—' }} · {{ advice.model || '对话模型' }}
          <template v-if="advice.generateTime"> · {{ advice.generateTime }}</template>
          · 仅供参考，请人工判断
        </span>
      </div>
    </div>

    <!-- 审核记录 / 核验留痕 / 双确认时间 -->
    <div class="ev-trail">
      <div class="ev-trail__item">
        <span class="ev-trail__label">审核记录</span>
        <span class="ev-trail__value">
          {{ trail.verifyTime ? `${trail.verifierName || '审核人'} · ${timeText(trail.verifyTime, true)}` : '尚未审核' }}
          <template v-if="trail.verifyTypeLabel">（{{ trail.verifyTypeLabel }}）</template>
          <template v-if="trail.auditReason">｜{{ trail.auditReason }}</template>
        </span>
      </div>
      <div v-if="trail.credentialCheck" class="ev-trail__item">
        <span class="ev-trail__label">证件核验留痕</span>
        <span class="ev-trail__value">
          {{ credentialLine }}
        </span>
      </div>
      <div class="ev-trail__item">
        <span class="ev-trail__label">双确认进度</span>
        <span class="ev-trail__value">
          交还 {{ trail.handoverTime ? timeText(trail.handoverTime, true) : '未确认' }} ·
          收到 {{ trail.receiveTime ? timeText(trail.receiveTime, true) : '未确认' }}
        </span>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import { Picture } from '@element-plus/icons-vue'
import { formatImageUrl } from '@/utils/url'
import { formatClaimTime } from '@/utils/claimStatus'

/**
 * 仲裁三栏证据看板：申请人描述 / 物品登记（图片+描述）/ AI 识别特征，
 * 附 AI 比对建议弱提示条与审核·核验·双确认留痕行
 */
const props = defineProps({
  detail: { type: Object, required: true }
})

const found = computed(() => props.detail.foundItem || {})
const features = computed(() => found.value.aiFeatures || {})
const trail = computed(() => props.detail.audit || {})
const advice = computed(() => props.detail.aiAdvice || null)

const images = computed(() => found.value.images || [])
const previewList = computed(() => images.value.map((img) => formatImageUrl(img)))

const hasFeatures = computed(() => {
  const f = features.value
  return Boolean(f.categoryName || f.color || f.brand || f.model || f.valueRange
    || (f.styleFeatures && f.styleFeatures.length) || (f.distinctFeatures && f.distinctFeatures.length))
})

const featureChips = computed(() => [
  ...(features.value.styleFeatures || []),
  ...(features.value.distinctFeatures || [])
].slice(0, 10))

const adviceTone = computed(() => {
  const text = advice.value?.advice || ''
  if (text.includes('通过')) return 'open'
  if (text.includes('拒绝')) return 'danger'
  return 'auditing'
})

const lostLine = computed(() => {
  const lost = props.detail.lostItem
  if (!lost) return ''
  return [lost.lostTime ? `丢失 ${formatClaimTime(lost.lostTime)}` : '', lost.locationName]
    .filter(Boolean).join(' · ')
})

const credentialLine = computed(() => {
  const check = trail.value.credentialCheck
  if (!check) return ''
  return [
    `核验人 ${check.verifierName || '—'}`,
    `报称 ${check.studentNo || '—'} / ${check.name || '—'}`,
    `卡面一致：${check.consistent === true ? '一致' : check.consistent === false ? '不一致' : '—'}`,
    check.conclusion,
    check.checkTime
  ].filter(Boolean).join(' · ')
})

const timeText = (value, full = false) => (value ? formatClaimTime(value, { full }) : '—')
</script>

<style scoped>
.ev-board {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.ev-columns {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}

.ev-col {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
}

.ev-col + .ev-col {
  border-left: 1px solid var(--lf-border-light);
  padding-left: 20px;
}

.ev-col__title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.ev-no {
  font-size: 11px;
  color: var(--lf-primary);
  opacity: 0.75;
  font-variant-numeric: tabular-nums;
}

.ev-desc {
  font-size: 13.5px;
  line-height: 1.75;
  color: var(--lf-text-secondary);
  white-space: pre-wrap;
  word-break: break-word;
}

.ev-subhead {
  font-size: 12px;
  color: var(--lf-text-muted);
}

.ev-lost {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.ev-lost__title {
  font-size: 13px;
  font-weight: 500;
  color: var(--lf-text-secondary);
}

.ev-lost__desc {
  font-size: 12.5px;
  line-height: 1.7;
}

.ev-none {
  font-size: 12.5px;
  line-height: 1.7;
}

.ev-gallery {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.ev-shot {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  background: var(--lf-bg-soft);
}

.ev-shot--fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
}

.ev-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.ev-lines {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 12.5px;
}

.ev-summary {
  font-size: 12.5px;
  line-height: 1.7;
}

.ev-advice {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: var(--lf-bg-soft);
}

.ev-advice__body {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.ev-advice__body p {
  font-size: 13px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
}

.ev-advice__body span {
  font-size: 12px;
}

.ev-trail {
  display: flex;
  flex-direction: column;
}

.ev-trail__item {
  display: flex;
  gap: 14px;
  padding: 9px 2px;
  font-size: 12.5px;
}

.ev-trail__item + .ev-trail__item {
  border-top: 1px solid var(--lf-border-light);
}

.ev-trail__label {
  flex: 0 0 92px;
  color: var(--lf-text-muted);
}

.ev-trail__value {
  color: var(--lf-text-secondary);
  line-height: 1.7;
  min-width: 0;
}

@media (max-width: 768px) {
  .ev-columns {
    grid-template-columns: 1fr;
    gap: 16px;
  }

  .ev-col + .ev-col {
    border-left: none;
    padding-left: 0;
    border-top: 1px solid var(--lf-border-light);
    padding-top: 16px;
  }

  .ev-advice {
    flex-direction: column;
  }

  .ev-trail__item {
    flex-direction: column;
    gap: 4px;
  }
}
</style>
