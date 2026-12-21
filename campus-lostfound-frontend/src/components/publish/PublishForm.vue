<template>
  <div class="publish-form" v-loading="loadingDetail">
    <!-- AI 已识别提示条 -->
    <div v-if="aiApplied" class="pf-notice">
      <el-icon><MagicStick /></el-icon>
      <span class="pf-notice-text">
        AI 已识别并回填特征，请核对修正，被修正过的字段将带
        <i class="pf-dot pf-dot-inline" /> 标记
      </span>
      <span class="pf-notice-extra text-muted">{{ aiSource }}</span>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="pf-form" @submit.prevent>
      <!-- 01 物品照片 -->
      <section class="pf-section">
        <header class="pf-section-head">
          <div class="pf-section-title"><span class="pf-no">01</span>物品照片</div>
          <div class="pf-section-sub text-muted">{{ texts.photoHint }}</div>
        </header>
        <ImageUploader
          v-model="form.images"
          :recognizing-url="recognizingUrl"
          :recognized-urls="recognizedUrls"
          @recognize="(url) => emit('recognize', url)"
        />
      </section>

      <!-- 02 基本信息 -->
      <section class="pf-section">
        <header class="pf-section-head">
          <div class="pf-section-title"><span class="pf-no">02</span>基本信息</div>
          <div class="pf-section-sub text-muted">清晰的标题与准确的分类能显著提高匹配成功率</div>
        </header>

        <el-form-item prop="title">
          <template #label>信息标题</template>
          <el-input
            v-model="form.title"
            maxlength="50"
            show-word-limit
            :placeholder="titlePlaceholder"
            @input="markTouched('title')"
          />
        </el-form-item>

        <el-form-item prop="categoryId">
          <template #label>物品分类<span v-if="aiTouched('categoryId')" class="pf-dot" /></template>
          <el-cascader
            v-model="form.categoryId"
            :options="cascaderOptions"
            :props="categoryProps"
            placeholder="选择物品分类"
            clearable
            filterable
            class="pf-control"
            @change="markTouched('categoryId')"
          />
          <div v-if="isSensitiveCategory" class="pf-sensitive">
            <el-icon><WarningFilled /></el-icon>
            <span>证件信息将脱敏展示，请失主到失物招领处核验认领</span>
          </div>
        </el-form-item>
      </section>

      <!-- 03 特征信息 -->
      <section class="pf-section">
        <header class="pf-section-head">
          <div class="pf-section-title"><span class="pf-no">03</span>特征信息</div>
          <div class="pf-section-sub text-muted">AI 识别后自动回填，可修正补充；特征越具体越容易比对认领</div>
        </header>

        <div class="pf-grid-4">
          <el-form-item>
            <template #label>颜色<span v-if="aiTouched('color')" class="pf-dot" /></template>
            <el-input v-model="form.color" maxlength="20" placeholder="如 白色" @input="markTouched('color')" />
          </el-form-item>
          <el-form-item>
            <template #label>品牌<span v-if="aiTouched('brand')" class="pf-dot" /></template>
            <el-input v-model="form.brand" maxlength="30" placeholder="如 Apple" @input="markTouched('brand')" />
          </el-form-item>
          <el-form-item>
            <template #label>型号<span v-if="aiTouched('model')" class="pf-dot" /></template>
            <el-input v-model="form.model" maxlength="40" placeholder="如 AirPods Pro 2" @input="markTouched('model')" />
          </el-form-item>
          <el-form-item>
            <template #label>价值区间<span v-if="aiTouched('valueRange')" class="pf-dot" /></template>
            <el-input v-model="form.valueRange" maxlength="20" placeholder="如 100-300 元" @input="markTouched('valueRange')" />
          </el-form-item>
        </div>

        <div class="pf-field">
          <span class="pf-field-label">外观特征<span v-if="aiTouched('styleFeatures')" class="pf-dot" /></span>
          <FeatureChips
            v-model="form.styleFeatures"
            placeholder="如 白色 / 无线 / 入耳式，回车添加"
            @update:model-value="markTouched('styleFeatures')"
          />
        </div>
        <div class="pf-field">
          <span class="pf-field-label">独有辨识特征<span v-if="aiTouched('distinctFeatures')" class="pf-dot" /></span>
          <FeatureChips
            v-model="form.distinctFeatures"
            placeholder="如 右耳磨损 / 贴纸 / 小熊挂件，回车添加"
            @update:model-value="markTouched('distinctFeatures')"
          />
        </div>
      </section>

      <!-- 04 时间与地点 -->
      <section class="pf-section">
        <header class="pf-section-head">
          <div class="pf-section-title"><span class="pf-no">04</span>{{ texts.timeNoun }}时间与地点</div>
          <div class="pf-section-sub text-muted">{{ texts.timeLabel }}最早可回溯 30 天；地点用于智能匹配与线下认领</div>
        </header>

        <div class="pf-grid-2">
          <el-form-item prop="time">
            <template #label>{{ texts.timeLabel }}</template>
            <el-date-picker
              v-model="form.time"
              type="datetime"
              :format="'YYYY-MM-DD HH:mm'"
              :value-format="'YYYY-MM-DD HH:mm:ss'"
              :placeholder="texts.timePlaceholder"
              :disabled-date="disableDate"
              :shortcuts="timeShortcuts"
              :clearable="false"
              class="pf-control"
            />
          </el-form-item>

          <el-form-item prop="locationId">
            <template #label>{{ texts.locationLabel }}</template>
            <LocationPicker
              v-model:id="form.locationId"
              v-model:detail="form.locationDetail"
              :options="locationOptions"
            />
          </el-form-item>
        </div>
      </section>

      <!-- 05 详细描述 -->
      <section class="pf-section pf-section-last">
        <header class="pf-section-head pf-section-head-row">
          <div>
            <div class="pf-section-title"><span class="pf-no">05</span>详细描述<span v-if="aiTouched('description')" class="pf-dot" /></div>
            <div class="pf-section-sub text-muted">描述{{ isLost ? '丢失经过' : '拾获经过' }}、物品现状与可辨识细节，不要填写个人联系方式</div>
          </div>
          <div class="pf-desc-tools">
            <AiWritingButton :type="type" @applied="applyAiWriting" />
            <SpeechInput @segment="applySpeechSegment" @interim="(text) => (speechInterim = text)" />
          </div>
        </header>

        <el-form-item prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="6"
            maxlength="2000"
            show-word-limit
            resize="vertical"
            :placeholder="descriptionPlaceholder"
            @input="markTouched('description')"
          />
        </el-form-item>

        <div v-if="speechInterim && speechActive" class="pf-interim text-muted">
          <el-icon class="is-loading"><Loading /></el-icon>
          正在识别：{{ speechInterim }}
        </div>

        <div v-if="sensitiveHit" class="pf-sensitive-hit">
          <el-icon><WarningFilled /></el-icon>
          <span>内容包含违禁词「{{ sensitiveHit }}」，无法提交，请修改标题或描述</span>
        </div>
      </section>
    </el-form>

    <!-- 提交栏 -->
    <footer class="pf-footer">
      <div class="pf-footer-hint text-muted">
        提交后进入平台审核，审核通过后将在{{ texts.hallText }}展示
      </div>
      <div class="pf-footer-actions">
        <el-button :disabled="submitting" @click="resetForm">重置</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">
          {{ isEdit ? texts.resubmitText : texts.submitText }}
        </el-button>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { MagicStick, WarningFilled, Loading } from '@element-plus/icons-vue'
import ImageUploader from './ImageUploader.vue'
import LocationPicker from './LocationPicker.vue'
import SpeechInput from './SpeechInput.vue'
import AiWritingButton from './AiWritingButton.vue'
import FeatureChips from '@/components/common/FeatureChips.vue'
import { publishTexts } from './publishTexts'
import { findSensitiveWord } from '@/utils/sensitiveWords'
import { useSpeechRecognition } from '@/composables/useSpeechRecognition'

const props = defineProps({
  type: { type: String, default: 'found' },
  categoryOptions: { type: Array, default: () => [] },
  locationOptions: { type: Array, default: () => [] },
  initialData: { type: Object, default: null },
  submitting: { type: Boolean, default: false },
  loadingDetail: { type: Boolean, default: false },
  recognizingUrl: { type: String, default: '' },
  recognizedUrls: { type: Array, default: () => [] }
})

const emit = defineEmits(['submit', 'recognize'])

const texts = computed(() => publishTexts(props.type))
const isLost = computed(() => props.type === 'lost')
const isEdit = computed(() => !!props.initialData)

const formRef = ref(null)
const speechInterim = ref('')
const speechActive = ref(false)
const aiApplied = ref(false)
const aiCategoryName = ref('')
const aiSummary = ref('')
const aiRecognizedAt = ref('')
// 用户修正过 AI 回填值的字段集合（淡蓝小圆点标记）
const aiTouchedFields = reactive(new Set())

const buildDefaults = () => ({
  title: '',
  categoryId: null,
  images: [],
  color: '',
  brand: '',
  model: '',
  valueRange: '',
  styleFeatures: [],
  distinctFeatures: [],
  description: '',
  time: formatNow(),
  locationId: null,
  locationDetail: ''
})

const form = reactive(buildDefaults())

const speech = useSpeechRecognition()
watch(
  () => speech.status.value,
  (status) => {
    speechActive.value = status === 'recording'
    if (status !== 'recording') {
      speechInterim.value = ''
    }
  }
)

/* ---------- 文案 ---------- */

const titlePlaceholder = computed(() =>
  isLost.value ? '如：白色蓝牙耳机丢失（图书馆三楼）' : '如：拾获白色蓝牙耳机一副（图书馆三楼）'
)

const descriptionPlaceholder = computed(() =>
  isLost.value
    ? '描述物品外观、丢失时间地点、包内物品等独有细节，便于拾获者确认是你本人所有'
    : '描述物品外观、拾获经过、物品现状等细节；证件卡类信息将自动脱敏展示'
)

const aiSource = computed(() => {
  if (!aiRecognizedAt.value) return ''
  return `识别于 ${aiRecognizedAt.value}`
})

/* ---------- 分类索引与证件卡类 ---------- */

const categoryProps = { value: 'id', label: 'name', children: 'children', emitPath: false }

const cascaderOptions = computed(() => normalizeTree(props.categoryOptions))

const categoryIndex = computed(() => {
  const map = new Map()
  const walk = (nodes, sensitiveParent) => {
    for (const node of nodes) {
      const sensitive = sensitiveParent || node.sensitive === 1
      map.set(node.id, sensitive)
      if (node.children?.length) {
        walk(node.children, sensitive)
      }
    }
  }
  walk(props.categoryOptions, false)
  return map
})

const isSensitiveCategory = computed(
  () => !!form.categoryId && categoryIndex.value.get(form.categoryId) === true
)

/* ---------- 校验规则 ---------- */

const validateTime = (rule, value, callback) => {
  if (!value) {
    callback(new Error(texts.value.timeRequired))
    return
  }
  const time = new Date(String(value).replace(' ', 'T')).getTime()
  if (Number.isNaN(time)) {
    callback(new Error('时间格式不正确'))
    return
  }
  if (time > Date.now() + 5 * 60 * 1000) {
    callback(new Error(`${texts.value.timeLabel}不能晚于当前时间`))
    return
  }
  if (time < Date.now() - 30 * 24 * 3600 * 1000) {
    callback(new Error(`${texts.value.timeLabel}最早仅可回溯 30 天`))
    return
  }
  callback()
}

const rules = computed(() => ({
  title: [
    { required: true, message: '请填写信息标题', trigger: 'blur' },
    { max: 50, message: '标题不能超过 50 字', trigger: 'blur' }
  ],
  categoryId: [{ required: true, message: '请选择物品分类', trigger: 'change' }],
  time: [
    { required: true, message: texts.value.timeRequired, trigger: 'change' },
    { validator: validateTime, trigger: 'change' }
  ],
  locationId: [{ required: true, message: `请选择${texts.value.locationLabel}`, trigger: 'change' }],
  description: [
    { required: true, message: '请填写详细描述', trigger: 'blur' },
    { max: 2000, message: '描述不能超过 2000 字', trigger: 'blur' }
  ]
}))

const disableDate = (date) => {
  const startOfToday = new Date()
  startOfToday.setHours(0, 0, 0, 0)
  const earliest = new Date(startOfToday.getTime() - 29 * 24 * 3600 * 1000)
  return date > startOfToday || date < earliest
}

const at = (hoursAgo) => new Date(Date.now() - hoursAgo * 3600 * 1000)

const timeShortcuts = [
  { text: '此刻', value: () => new Date() },
  { text: '1小时前', value: () => at(1) },
  { text: '3小时前', value: () => at(3) },
  { text: '昨天', value: () => at(24) },
  { text: '3天前', value: () => at(72) }
]

/* ---------- 敏感词预检（后端仍为最终拦截） ---------- */

const sensitiveHit = computed(() => findSensitiveWord(form.title, form.description))

/* ---------- AI 回填 / 修正标记 ---------- */

const aiTouched = (key) => aiApplied.value && aiTouchedFields.has(key)

const markTouched = (key) => {
  if (!aiApplied.value) return
  aiTouchedFields.add(key)
}

const hasAiContent = (ai) =>
  !!ai &&
  !!(ai.categoryName || ai.color || ai.brand || ai.model || ai.valueRange || ai.summary ||
    ai.styleFeatures?.length || ai.distinctFeatures?.length)

const applyRecognition = (recognition) => {
  if (!recognition?.result) return
  const { result, categoryId } = recognition
  if (categoryId) {
    form.categoryId = categoryId
  }
  form.color = result.color || form.color
  form.brand = result.brand || form.brand
  form.model = result.model || form.model
  form.valueRange = result.valueRange || form.valueRange
  // 与 FeatureChips 的 max 上限保持一致，避免模型返回过长列表
  form.styleFeatures = [...(result.styleFeatures || [])].slice(0, 12)
  form.distinctFeatures = [...(result.distinctFeatures || [])].slice(0, 12)
  if (result.summary) {
    const segment = `【AI 识别摘要】${result.summary}`
    form.description = form.description ? `${form.description}\n${segment}` : segment
  }
  aiApplied.value = true
  aiCategoryName.value = result.categoryName || aiCategoryName.value
  aiSummary.value = result.summary || aiSummary.value
  const now = new Date()
  aiRecognizedAt.value = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`
}

/* ---------- 编辑回填 ---------- */

const applyDetail = (detail) => {
  form.title = detail.title || ''
  form.categoryId = detail.categoryId ?? null
  form.images = [...(detail.images || [])]
  form.description = detail.description || ''
  form.time = detail[texts.value.timeKey] || formatNow()
  form.locationId = detail.locationId ?? null
  form.locationDetail = detail.locationDetail || ''

  const ai = detail.aiFeatures
  if (hasAiContent(ai)) {
    aiApplied.value = true
    aiCategoryName.value = ai.categoryName || ''
    aiSummary.value = ai.summary || ''
    form.color = ai.color || ''
    form.brand = ai.brand || ''
    form.model = ai.model || ''
    form.valueRange = ai.valueRange || ''
    form.styleFeatures = [...(ai.styleFeatures || [])]
    form.distinctFeatures = [...(ai.distinctFeatures || [])]
  }
  aiTouchedFields.clear()
  nextTick(() => formRef.value?.clearValidate())
}

watch(
  () => props.initialData,
  (detail) => {
    if (detail) {
      applyDetail(detail)
    }
  }
)

/* ---------- 描述工具：AI 帮写 / 语音转写 ---------- */

const applyAiWriting = async (description) => {
  if (form.description.trim()) {
    try {
      await ElMessageBox.confirm('描述框已有内容，AI 扩写内容将替换现有描述，是否继续？', 'AI 帮写', {
        type: 'warning',
        confirmButtonText: '替换',
        cancelButtonText: '取消'
      })
    } catch {
      return
    }
  }
  form.description = description
}

const applySpeechSegment = (text) => {
  form.description = form.description ? form.description + text : text
  markTouched('description')
}

/* ---------- 提交 ---------- */

const buildPayload = () => {
  const aiFeatures = {
    categoryName: aiCategoryName.value || null,
    color: form.color.trim() || null,
    brand: form.brand.trim() || null,
    model: form.model.trim() || null,
    styleFeatures: form.styleFeatures.length ? form.styleFeatures : null,
    distinctFeatures: form.distinctFeatures.length ? form.distinctFeatures : null,
    valueRange: form.valueRange.trim() || null,
    summary: aiSummary.value || null
  }
  const hasFeatures = Object.values(aiFeatures).some(Boolean)
  return {
    title: form.title.trim(),
    categoryId: form.categoryId,
    images: form.images,
    aiFeatures: hasFeatures ? aiFeatures : null,
    description: form.description.trim(),
    [texts.value.timeKey]: form.time,
    locationId: form.locationId,
    locationDetail: form.locationDetail.trim() || null
  }
}

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
  } catch {
    ElMessage.warning('请先完善表单必填信息')
    return
  }
  if (sensitiveHit.value) {
    ElMessage.error(`内容包含违禁词「${sensitiveHit.value}」，请修改后提交`)
    return
  }
  emit('submit', buildPayload())
}

const validateAndBuild = async () => {
  try {
    await formRef.value.validate()
  } catch {
    return null
  }
  if (sensitiveHit.value) {
    return null
  }
  return buildPayload()
}

const resetForm = () => {
  if (props.initialData) {
    applyDetail(props.initialData)
    ElMessage.info('已恢复为已保存的内容')
    return
  }
  Object.assign(form, buildDefaults())
  aiApplied.value = false
  aiCategoryName.value = ''
  aiSummary.value = ''
  aiRecognizedAt.value = ''
  aiTouchedFields.clear()
  nextTick(() => formRef.value?.clearValidate())
}

const addImage = (url) => {
  if (!url || form.images.includes(url) || form.images.length >= 9) return
  form.images = [...form.images, url]
}

function formatNow() {
  const date = new Date()
  const pad = (value) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function normalizeTree(nodes) {
  return (nodes || []).map((node) => ({
    ...node,
    children: node.children?.length ? normalizeTree(node.children) : undefined
  }))
}

defineExpose({
  applyRecognition,
  applyDetail,
  validateAndBuild,
  resetForm,
  addImage
})
</script>

<style scoped>
.publish-form {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 20px 22px 16px;
}

/* AI 提示条 */
.pf-notice {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
  border-radius: var(--lf-radius);
  padding: 8px 12px;
  margin-bottom: 18px;
}

.pf-notice .el-icon {
  font-size: 15px;
  flex-shrink: 0;
}

.pf-notice-text {
  min-width: 0;
}

.pf-notice-extra {
  margin-left: auto;
  font-size: 12px;
  flex-shrink: 0;
}

/* 分区 */
.pf-section + .pf-section {
  margin-top: 22px;
  padding-top: 20px;
  border-top: 1px solid var(--lf-border-light);
}

.pf-section-head {
  margin-bottom: 14px;
}

.pf-section-head-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.pf-section-title {
  font-size: 15px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
}

.pf-no {
  font-size: 11px;
  font-weight: 600;
  color: rgba(37, 99, 235, 0.55);
  letter-spacing: 0.5px;
}

.pf-section-sub {
  font-size: 12px;
  margin-top: 3px;
}

/* 淡蓝小圆点：用户修正过 AI 回填的字段 */
.pf-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: rgba(37, 99, 235, 0.55);
  display: inline-block;
  margin-left: 6px;
  flex-shrink: 0;
}

.pf-dot-inline {
  margin: 0 2px;
  vertical-align: middle;
}

/* 栅格 */
.pf-grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 18px;
}

.pf-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0 18px;
}

.pf-control {
  width: 100%;
}

/* 证件卡类提示 */
.pf-sensitive {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: #b45309;
  background: rgba(180, 83, 9, 0.06);
  border: 1px solid rgba(180, 83, 9, 0.18);
  border-radius: var(--lf-radius);
  padding: 7px 11px;
  line-height: 1.6;
  width: 100%;
  margin-top: 2px;
  box-sizing: border-box;
}

.pf-sensitive .el-icon {
  font-size: 14px;
  flex-shrink: 0;
}

/* 特征 chips 字段 */
.pf-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 14px;
}

.pf-field-label {
  font-size: 13px;
  color: var(--lf-text-secondary);
  font-weight: 500;
  display: inline-flex;
  align-items: center;
}

/* 描述区工具 */
.pf-desc-tools {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
  padding-top: 2px;
}

.pf-interim {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  margin-top: -8px;
  margin-bottom: 10px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pf-interim .el-icon {
  font-size: 13px;
  flex-shrink: 0;
}

.pf-sensitive-hit {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: #b45309;
  margin-top: -4px;
  margin-bottom: 6px;
}

.pf-sensitive-hit .el-icon {
  font-size: 14px;
  flex-shrink: 0;
}

/* 提交栏 */
.pf-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--lf-border-light);
}

.pf-footer-hint {
  font-size: 12px;
}

.pf-footer-actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

/* 表单微调 */
.pf-form :deep(.el-form-item__label) {
  padding-bottom: 4px;
  font-size: 13px;
  line-height: 1.6;
}

.pf-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.pf-form section:last-of-type :deep(.el-form-item:last-child) {
  margin-bottom: 0;
}

@media (max-width: 1024px) {
  .pf-grid-4 {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .publish-form {
    padding: 15px 15px 12px;
  }

  .pf-grid-2,
  .pf-grid-4 {
    grid-template-columns: 1fr;
  }

  .pf-section-head-row {
    flex-direction: column;
  }

  .pf-desc-tools {
    padding-top: 0;
  }

  .pf-footer {
    flex-direction: column-reverse;
    align-items: stretch;
  }

  .pf-footer-hint {
    text-align: center;
  }

  .pf-footer-actions {
    justify-content: stretch;
  }

  .pf-footer-actions .el-button {
    flex: 1;
  }
}
</style>
