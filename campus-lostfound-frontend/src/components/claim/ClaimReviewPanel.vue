<template>
  <div class="crp">
    <!-- 头部：单号 / 状态 / 竞争提示 -->
    <header class="crp-head">
      <div class="crp-head-main">
        <span class="lf-status" :class="'tone-' + statusMeta.tone">
          <span class="dot" />{{ claim.statusLabel }}
        </span>
        <span class="crp-no text-muted">单号 {{ claim.claimNo }}</span>
        <span v-if="claim.foundItem?.sensitive" class="chip">证件卡类</span>
        <span v-if="claim.dispute === 1" class="chip">争议处理中</span>
      </div>
      <span class="crp-head-time text-muted">提交于 {{ fullTime(claim.createTime) }}</span>
    </header>
    <div v-if="pendingRivals > 0" class="crp-race">
      <el-icon><InfoFilled /></el-icon>
      该物品同时有 <b>{{ pendingRivals }}</b> 条待验证申请，先通过者生效，其余自动关闭并通知申请人
    </div>

    <!-- 三栏对照：申请人描述 / 物品登记 / AI 识别特征 -->
    <div class="crp-columns">
      <section class="crp-col">
        <h3 class="crp-col-title"><i class="crp-col-index">1</i>申请人描述</h3>
        <div class="crp-applicant">
          <el-avatar :size="30" :src="avatarUrl(claim.applicant?.avatar)">
            <el-icon><User /></el-icon>
          </el-avatar>
          <div class="crp-applicant-main">
            <span class="crp-applicant-name">{{ claim.applicant?.nickname || '用户' }}</span>
            <span class="crp-applicant-meta text-muted">
              {{ roleLabel }}<template v-if="claim.applicant?.department"> · {{ claim.applicant.department }}</template>
            </span>
          </div>
        </div>
        <p v-if="isStaffMode && claim.applicant?.studentNo" class="crp-student-no text-muted">
          档案学号/工号：<b>{{ claim.applicant.studentNo }}</b>（证件核验时人工比对，勿直接替代核验）
        </p>
        <blockquote class="crp-quote">{{ claim.featureDesc }}</blockquote>
        <div v-if="claim.lostItem" class="crp-lost">
          <div class="crp-lost-head">
            <el-icon><Search /></el-icon>关联寻物启事
            <span class="text-muted">· 提高描述可信度</span>
          </div>
          <p class="crp-lost-title">{{ claim.lostItem.title }}</p>
          <p class="crp-lost-meta text-muted">
            {{ shortTime(claim.lostItem.lostTime) }} 丢失<template v-if="claim.lostItem.locationName"> · {{ claim.lostItem.locationName }}</template>
          </p>
          <p v-if="claim.lostItem.description" class="crp-lost-desc text-muted">{{ claim.lostItem.description }}</p>
        </div>
      </section>

      <section class="crp-col">
        <h3 class="crp-col-title"><i class="crp-col-index">2</i>物品登记</h3>
        <div v-if="images.length" class="crp-gallery">
          <el-image
            v-for="(img, index) in images"
            :key="index"
            :src="img"
            :preview-src-list="images"
            :initial-index="index"
            fit="cover"
            class="crp-img"
            preview-teleported
            hide-on-click-modal
          >
            <template #error>
              <div class="crp-img crp-img-fallback"><el-icon><Picture /></el-icon></div>
            </template>
          </el-image>
        </div>
        <p class="crp-found-title">{{ claim.foundItem?.title }}</p>
        <div class="crp-found-facts">
          <span v-if="claim.foundItem?.categoryName" class="chip">{{ claim.foundItem.categoryName }}</span>
          <span class="crp-fact text-muted">
            <el-icon><Clock /></el-icon>{{ shortTime(claim.foundItem?.pickupTime) }} 拾获
          </span>
          <span class="crp-fact text-muted is-ellipsis">
            <el-icon><Location /></el-icon>{{ claim.foundItem?.locationName || '地点未填写' }}
          </span>
        </div>
        <p class="crp-found-desc">{{ claim.foundItem?.description || '登记时未填写补充描述。' }}</p>
        <p v-if="claim.foundItem?.keeperHint" class="crp-keeper">
          <el-icon><OfficeBuilding /></el-icon>{{ claim.foundItem.keeperHint }}
        </p>
      </section>

      <section class="crp-col">
        <h3 class="crp-col-title"><i class="crp-col-index">3</i>AI 识别特征</h3>
        <FeatureCard :features="claim.foundItem?.aiFeatures" />
      </section>
    </div>

    <!-- AI 辅助比对建议：弱提示条，仅供参考 -->
    <div class="crp-advice" :class="{ 'is-unavailable': advice && advice.available === false }">
      <div class="crp-advice-head">
        <span class="crp-advice-title">
          <el-icon><MagicStick /></el-icon>AI 比对建议
          <span class="crp-advice-note">仅供参考，请人工判断</span>
        </span>
        <el-button
          v-if="!advice"
          text type="primary" size="small"
          :loading="aiLoading"
          @click="generateAdvice"
        >
          {{ aiLoading ? '模型比对中' : '生成建议' }}
        </el-button>
        <el-button
          v-else-if="advice.available === false"
          text type="primary" size="small"
          :loading="aiLoading"
          @click="generateAdvice"
        >
          重试
        </el-button>
      </div>
      <template v-if="advice && advice.available !== false">
        <div class="crp-advice-body">
          <span class="crp-advice-tag" :class="adviceTone(advice.advice)">{{ advice.advice }}</span>
          <span class="crp-advice-confidence text-muted">把握度 {{ advice.confidence ?? '—' }}</span>
          <span v-if="advice.model" class="crp-advice-model text-muted">{{ advice.model }}</span>
        </div>
        <p class="crp-advice-reason">{{ advice.reason }}</p>
      </template>
      <p v-else-if="advice && advice.available === false" class="crp-advice-reason text-muted">
        {{ advice.message || 'AI 比对暂不可用' }}，不阻塞人工审核，可直接依据三栏对照判断
      </p>
      <p v-else-if="!aiLoading" class="crp-advice-reason text-muted">
        可让对话模型比对申请人描述与登记特征后给出倾向性建议，最终结论以人工审核为准
      </p>
    </div>

    <!-- 已审记录与证件核验留痕 -->
    <div v-if="auditRecord" class="crp-record">
      <h3 class="crp-sub-title"><el-icon><DocumentChecked /></el-icon>核验记录</h3>
      <div class="crp-record-grid">
        <span class="crp-record-item"><label>核验人</label>{{ auditRecord.verifierName || '—' }}</span>
        <span class="crp-record-item"><label>核验时间</label>{{ fullTime(auditRecord.verifyTime) || '—' }}</span>
        <span class="crp-record-item"><label>核验方式</label>{{ auditRecord.verifyTypeLabel || '—' }}</span>
        <span class="crp-record-item is-wide"><label>核验意见</label>{{ auditRecord.auditReason || '—' }}</span>
      </div>
      <div v-if="credentialCheck" class="crp-credential">
        <div class="crp-credential-head">
          <el-icon><Postcard /></el-icon>证件核验留痕
        </div>
        <div class="crp-record-grid">
          <span class="crp-record-item"><label>报称学号/工号</label>{{ credentialCheck.studentNo || '—' }}</span>
          <span class="crp-record-item"><label>报称姓名</label>{{ credentialCheck.name || '—' }}</span>
          <span class="crp-record-item">
            <label>卡面一致性</label>
            <b :class="credentialCheck.consistent ? 'is-ok' : 'is-bad'">
              {{ credentialCheck.consistent ? '一致' : '不一致' }}
            </b>
          </span>
          <span class="crp-record-item"><label>核验人</label>{{ credentialCheck.verifierName || '—' }}</span>
          <span class="crp-record-item"><label>核验时间</label>{{ credentialCheck.checkTime || '—' }}</span>
          <span v-if="credentialCheck.conclusion" class="crp-record-item is-wide">
            <label>补充说明</label>{{ credentialCheck.conclusion }}
          </span>
        </div>
      </div>
    </div>

    <!-- 约定归还联系信息（验证通过后申请人档案可见：领取地址/脱敏电话/院系） -->
    <div v-if="handoverContact" class="crp-record">
      <h3 class="crp-sub-title"><el-icon><Position /></el-icon>约定归还联系信息</h3>
      <div class="crp-record-grid">
        <span class="crp-record-item is-wide"><label>领取地址</label>{{ handoverContact.address || '申请人档案未填写，请站内信协商归还地点' }}</span>
        <span class="crp-record-item"><label>联系电话</label>{{ handoverContact.contactPhone || '—' }}</span>
        <span class="crp-record-item"><label>院系/部门</label>{{ handoverContact.department || '—' }}</span>
      </div>
    </div>

    <!-- 不可审原因（证件类归招领处 / 代管 / 已审完） -->
    <div v-if="deniedReason" class="crp-denied">
      <el-icon><Lock /></el-icon>{{ deniedReason }}
    </div>

    <!-- 审核表单 -->
    <div v-if="canAudit" class="crp-form">
      <h3 class="crp-sub-title"><el-icon><Stamp /></el-icon>审核结论</h3>
      <el-alert
        v-if="credentialRequired"
        class="crp-credential-alert"
        type="warning"
        :closable="false"
        show-icon
        title="证件卡类认领"
        description="提交时需填写证件核验留痕（申请人报称学号/工号 + 姓名 + 与卡面一致性结论）；报称信息与卡面不一致时不可通过。"
      />
      <div class="crp-form-row">
        <el-segmented v-model="action" :options="ACTION_OPTIONS" />
        <span v-if="pendingRivals > 0" class="crp-form-hint text-muted">通过后其余待验证申请将自动关闭</span>
      </div>
      <div class="crp-presets">
        <button
          v-for="preset in activePresets"
          :key="preset"
          type="button"
          class="crp-preset"
          :class="{ 'is-active': reason === preset, 'is-danger': action === 'reject' }"
          @click="reason = preset"
        >
          {{ preset }}
        </button>
      </div>
      <el-input
        v-model="reason"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        resize="none"
        :placeholder="action === 'pass' ? '填写核验意见，如吻合的独有细节（2-200 字）' : '填写拒绝理由，申请人可见（2-200 字）'"
      />
      <div class="crp-form-actions">
        <el-button
          :type="action === 'pass' ? 'primary' : 'danger'"
          :loading="submitting"
          :disabled="reason.trim().length < 2"
          @click="submitAudit()"
        >
          {{ credentialRequired ? '填写核验留痕并提交' : action === 'pass' ? '通过验证' : '拒绝申请' }}
        </el-button>
      </div>
    </div>

    <!-- 归还双确认（验证通过后：交还确认 + 完成后感谢入口；拾获者/staff 视角） -->
    <ReturnConfirmSteps
      v-if="claim.status === 1 || claim.status === 3"
      :claim="claim"
      mode="review"
      @changed="emit('audited')"
    />

    <!-- 证件核验留痕表单（证件卡类 pass/reject 均必填） -->
    <CredentialMarkDialog
      v-model:visible="credentialVisible"
      :applicant="claim.applicant"
      :action="action"
      :loading="submitting"
      @confirm="submitAudit"
    />
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Clock, DocumentChecked, InfoFilled, Location, Lock, MagicStick,
  OfficeBuilding, Picture, Position, Postcard, Search, Stamp, User
} from '@element-plus/icons-vue'
import FeatureCard from '@/components/item/FeatureCard.vue'
import CredentialMarkDialog from '@/components/claim/CredentialMarkDialog.vue'
import ReturnConfirmSteps from '@/components/claim/ReturnConfirmSteps.vue'
import { auditClaimApi, requestClaimAiAdviceApi } from '@/api/claim'
import { claimStatusMeta } from '@/utils/claimStatus'
import { formatAvatarUrl, formatImageUrl } from '@/utils/url'

/**
 * 三栏对照审核面板（防冒领核心）：申请人描述 / 物品登记描述+图片 / AI 识别特征，
 * 叠加 AI 建议弱提示条（仅供参考）与通过/拒绝表单；owner（拾获者）与 staff（招领处）双视角复用
 */
const props = defineProps({
  // 后端 ClaimReviewDTO（含 audit 审核上下文）
  claim: { type: Object, required: true },
  // owner=拾获者本人 / staff=失物招领处
  mode: { type: String, default: 'owner' }
})

const emit = defineEmits(['audited'])

const ACTION_OPTIONS = [
  { label: '通过验证', value: 'pass' },
  { label: '拒绝申请', value: 'reject' }
]

const PASS_PRESETS = ['独有特征描述与登记信息吻合', '细节准确，确认为失主本人', '特征与识别结果一致，同意认领']
const REJECT_PRESETS = ['描述与物品特征明显不符', '无法提供仅失主知晓的细节', '描述信息模糊，难以核实', '证件信息与卡面不一致']

const action = ref('pass')
const reason = ref('')
const aiLoading = ref(false)
const submitting = ref(false)
const credentialVisible = ref(false)
const localAdvice = ref(null)

const isStaffMode = computed(() => props.mode === 'staff')
const statusMeta = computed(() => claimStatusMeta(props.claim.status))
const audit = computed(() => props.claim.audit || {})
const canAudit = computed(() => !!audit.value.canAudit)
const credentialRequired = computed(() => !!audit.value.credentialRequired)
const credentialCheck = computed(() => audit.value.credentialCheck)
// 验证通过后后端返回的申请人归还联系信息（领取地址/脱敏电话/院系），待验证/拒绝时为 null
const handoverContact = computed(() =>
  props.claim.handoverContact && (props.claim.handoverContact.address
    || props.claim.handoverContact.contactPhone
    || props.claim.handoverContact.department)
    ? props.claim.handoverContact
    : null
)
const advice = computed(() => props.claim.aiAdvice || localAdvice.value)
const images = computed(() =>
  (props.claim.foundItem?.images || []).map((img) => formatImageUrl(img)).slice(0, 6)
)
// 其余待验证竞争数（不含本条）
const pendingRivals = computed(() =>
  props.claim.status === 0 ? Math.max((audit.value.pendingCount || 1) - 1, 0) : 0
)

// 已审（非待验证）或已有留痕时展示核验记录
const auditRecord = computed(() =>
  props.claim.status !== 0 || audit.value.verifyTime ? audit.value : null
)

const deniedReason = computed(() => {
  if (canAudit.value) return ''
  if (audit.value.deniedReason) return audit.value.deniedReason
  return ''
})

const activePresets = computed(() => (action.value === 'pass' ? PASS_PRESETS : REJECT_PRESETS))

const roleLabel = computed(() => {
  const role = props.claim.applicant?.role
  if (role === 'staff') return '招领处'
  if (role === 'admin') return '平台管理员'
  return '在校学生'
})

const avatarUrl = (url) => formatAvatarUrl(url)
const shortTime = (value) => (value ? String(value).replace('T', ' ').slice(5, 16) : '—')
const fullTime = (value) => (value ? String(value).replace('T', ' ').slice(0, 19) : '')

const adviceTone = (text) => {
  if (text === '倾向通过') return 'is-pass'
  if (text === '倾向拒绝') return 'is-reject'
  return 'is-manual'
}

const generateAdvice = async () => {
  aiLoading.value = true
  try {
    const res = await requestClaimAiAdviceApi(props.claim.id)
    if (res.success && res.data) {
      localAdvice.value = res.data
      if (res.data.available === false) {
        ElMessage.warning(res.data.message || 'AI 比对暂不可用，可直接人工审核')
      }
    }
  } catch (e) {
    // 拦截器已提示；建议条保持"可重试"状态
  } finally {
    aiLoading.value = false
  }
}

const submitAudit = async (credential = null) => {
  const value = reason.value.trim()
  if (value.length < 2) {
    ElMessage.warning('请填写审核理由（2-200 字）')
    return
  }
  // 证件卡类必须携带核验留痕（pass/reject 均要），由弹窗收集后回传
  if (credentialRequired.value && isStaffMode.value && !credential) {
    credentialVisible.value = true
    return
  }
  credentialVisible.value = false
  submitting.value = true
  try {
    const res = await auditClaimApi(props.claim.id, {
      action: action.value,
      reason: value,
      credential
    })
    if (res.success) {
      ElMessage.success(res.message || '审核完成')
      emit('audited')
    }
  } catch (e) {
    // 拦截器已提示（该申请已被处理 / 无权审核等），表单保留可重试
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.crp {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

/* ---------- 头部 ---------- */

.crp-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.crp-head-main {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  min-width: 0;
}

.crp-head .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.85;
}

.crp-no {
  font-size: 12.5px;
  font-family: 'SF Mono', Consolas, monospace;
  letter-spacing: 0.3px;
}

.crp-head-time {
  font-size: 12px;
}

.crp-race {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  background: var(--lf-bg-soft);
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  padding: 7px 12px;
}

.crp-race .el-icon {
  font-size: 14px;
  color: #b45309;
  flex-shrink: 0;
}

/* ---------- 三栏对照 ---------- */

.crp-columns {
  display: grid;
  grid-template-columns: 1fr 1.18fr 0.95fr;
  gap: 0;
}

.crp-col {
  min-width: 0;
  padding: 0 18px;
  border-left: 1px solid var(--lf-border-light);
}

.crp-col:first-child {
  padding-left: 0;
  border-left: none;
}

.crp-col:last-child {
  padding-right: 0;
}

.crp-col-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 0 12px;
}

.crp-col-index {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 17px;
  height: 17px;
  border-radius: 50%;
  border: 1px solid rgba(37, 99, 235, 0.35);
  color: var(--lf-primary);
  font-size: 11px;
  font-style: normal;
  font-weight: 600;
  flex-shrink: 0;
}

/* 栏一：申请人 */

.crp-applicant {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-bottom: 12px;
}

.crp-applicant-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.crp-applicant-name {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
}

.crp-applicant-meta {
  font-size: 12px;
}

.crp-student-no {
  font-size: 12px;
  margin: 0 0 10px;
}

.crp-quote {
  font-size: 13.5px;
  line-height: 1.8;
  color: var(--lf-text);
  white-space: pre-wrap;
  word-break: break-word;
  margin: 0;
  padding: 10px 13px;
  border-left: 2px solid rgba(37, 99, 235, 0.4);
  background: var(--lf-primary-bg);
  border-radius: 0 8px 8px 0;
}

.crp-lost {
  margin-top: 12px;
  padding: 10px 13px;
  border: 1px dashed var(--lf-border);
  border-radius: var(--lf-radius);
}

.crp-lost-head {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 600;
  color: var(--lf-text-secondary);
  margin-bottom: 6px;
}

.crp-lost-head .el-icon {
  font-size: 13px;
  color: var(--lf-primary);
  opacity: 0.8;
}

.crp-lost-head .text-muted {
  font-weight: 400;
}

.crp-lost-title {
  font-size: 13px;
  font-weight: 500;
  color: var(--lf-text);
  margin: 0 0 2px;
}

.crp-lost-meta {
  font-size: 12px;
  margin: 0;
}

.crp-lost-desc {
  font-size: 12px;
  line-height: 1.7;
  margin: 6px 0 0;
}

/* 栏二：物品登记 */

.crp-gallery {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 6px;
  margin-bottom: 12px;
}

.crp-img {
  width: 100%;
  aspect-ratio: 1;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  cursor: zoom-in;
}

.crp-img-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--lf-bg-soft);
  color: var(--lf-text-muted);
  cursor: default;
}

.crp-found-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 0 8px;
  word-break: break-word;
}

.crp-found-facts {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.crp-fact {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  min-width: 0;
}

.crp-fact .el-icon {
  font-size: 12.5px;
  opacity: 0.7;
}

.crp-fact.is-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.crp-found-desc {
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--lf-text-secondary);
  white-space: pre-wrap;
  word-break: break-word;
  margin: 0;
  display: -webkit-box;
  -webkit-line-clamp: 6;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.crp-keeper {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  font-size: 12px;
  color: var(--lf-text-muted);
  margin: 10px 0 0;
  line-height: 1.6;
}

.crp-keeper .el-icon {
  font-size: 13px;
  margin-top: 2px;
  flex-shrink: 0;
}

/* ---------- AI 建议弱提示条 ---------- */

.crp-advice {
  border: 1px solid rgba(37, 99, 235, 0.18);
  background: rgba(37, 99, 235, 0.035);
  border-radius: var(--lf-radius);
  padding: 11px 14px;
}

.crp-advice.is-unavailable {
  border-color: var(--lf-border-light);
  background: var(--lf-bg-soft);
}

.crp-advice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.crp-advice-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.crp-advice-title .el-icon {
  font-size: 15px;
  color: var(--lf-primary);
}

.crp-advice-note {
  font-size: 11.5px;
  font-weight: 400;
  color: var(--lf-text-muted);
  border-left: 1px solid var(--lf-border-light);
  padding-left: 8px;
}

.crp-advice-body {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 9px;
}

.crp-advice-tag {
  display: inline-flex;
  align-items: center;
  padding: 0 10px;
  line-height: 21px;
  border-radius: 999px;
  font-size: 12px;
  border: 1px solid;
}

.crp-advice-tag.is-pass {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.crp-advice-tag.is-reject {
  color: #c0402f;
  border-color: rgba(192, 64, 47, 0.3);
}

.crp-advice-tag.is-manual {
  color: #b45309;
  border-color: rgba(180, 83, 9, 0.3);
}

.crp-advice-confidence {
  font-size: 12px;
}

.crp-advice-model {
  font-size: 11.5px;
  opacity: 0.75;
}

.crp-advice-reason {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
  margin: 8px 0 0;
}

/* ---------- 核验记录与留痕 ---------- */

.crp-record {
  border-top: 1px solid var(--lf-border-light);
  padding-top: 14px;
}

.crp-sub-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 0 10px;
}

.crp-sub-title .el-icon {
  font-size: 15px;
  color: var(--lf-primary);
  opacity: 0.85;
}

.crp-record-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px 20px;
}

.crp-record-item {
  display: flex;
  flex-direction: column;
  gap: 1px;
  font-size: 13px;
  color: var(--lf-text);
  min-width: 0;
}

.crp-record-item.is-wide {
  grid-column: 1 / -1;
}

.crp-record-item label {
  font-size: 11.5px;
  color: var(--lf-text-muted);
  font-weight: 400;
}

.crp-record-item .is-ok {
  color: #2f7d51;
  font-weight: 600;
}

.crp-record-item .is-bad {
  color: #c0402f;
  font-weight: 600;
}

.crp-credential {
  margin-top: 12px;
  padding: 11px 14px;
  border: 1px dashed rgba(180, 83, 9, 0.4);
  border-radius: var(--lf-radius);
  background: rgba(180, 83, 9, 0.03);
}

.crp-credential-head {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 600;
  color: #b45309;
  margin-bottom: 9px;
}

.crp-credential-head .el-icon {
  font-size: 14px;
}

.crp-credential .crp-record-grid {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

/* ---------- 不可审提示 / 审核表单 ---------- */

.crp-denied {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  background: var(--lf-bg-soft);
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  padding: 9px 13px;
}

.crp-denied .el-icon {
  font-size: 14px;
  opacity: 0.7;
  flex-shrink: 0;
}

.crp-form {
  border-top: 1px solid var(--lf-border-light);
  padding-top: 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.crp-credential-alert {
  border-radius: var(--lf-radius);
}

.crp-form-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.crp-form-hint {
  font-size: 12px;
}

.crp-presets {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.crp-preset {
  border: 1px solid var(--lf-border);
  background: transparent;
  border-radius: 999px;
  padding: 2px 12px;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.crp-preset:hover {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.crp-preset.is-active {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
}

.crp-preset.is-danger:hover,
.crp-preset.is-danger.is-active {
  color: #c0402f;
  border-color: rgba(192, 64, 47, 0.35);
  background: rgba(192, 64, 47, 0.05);
}

.crp-form-actions {
  display: flex;
  justify-content: flex-end;
}

/* ---------- 响应式 ---------- */

@media (max-width: 1100px) {
  .crp-columns {
    grid-template-columns: 1fr 1fr;
    gap: 16px 0;
  }

  .crp-col {
    padding: 0 16px;
  }

  .crp-col:first-child {
    grid-column: 1 / -1;
    padding: 0;
    border-left: none;
    border-bottom: 1px solid var(--lf-border-light);
    padding-bottom: 14px;
  }

  .crp-col:nth-child(2) {
    padding-left: 0;
    border-left: none;
  }

  .crp-col:last-child {
    padding-right: 0;
  }
}

@media (max-width: 768px) {
  .crp-columns {
    grid-template-columns: 1fr;
  }

  .crp-col {
    padding: 0;
    border-left: none;
    border-bottom: 1px solid var(--lf-border-light);
    padding-bottom: 14px;
    margin-bottom: 14px;
  }

  .crp-col:first-child {
    grid-column: auto;
  }

  .crp-col:last-child {
    border-bottom: none;
    margin-bottom: 0;
    padding-bottom: 0;
  }

  .crp-record-grid,
  .crp-credential .crp-record-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
