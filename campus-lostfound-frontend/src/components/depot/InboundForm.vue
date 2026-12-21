<template>
  <div class="inbound-form">
    <!-- AI 已识别提示条 -->
    <div v-if="aiApplied" class="if-notice">
      <el-icon><MagicStick /></el-icon>
      <span class="if-notice-text">
        AI 已识别并回填特征，请核对修正，被修正过的字段将带
        <i class="if-dot if-dot-inline" /> 标记
      </span>
      <span class="if-notice-extra text-muted">{{ aiSource }}</span>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="if-form" @submit.prevent>
      <!-- 照片与识别 -->
      <section class="if-section" data-section="photo">
        <header class="if-section-head">
          <div class="if-section-title">物品照片</div>
          <div class="if-section-sub text-muted">第一张为封面；悬停照片可对单张发起 AI 识别</div>
        </header>
        <ImageUploader
          v-model="form.images"
          :recognizing-url="recognizingUrl"
          :recognized-urls="recognizedUrls"
          @recognize="(url) => emit('recognize', url)"
        />
      </section>

      <!-- 物品信息 -->
      <section class="if-section" data-section="info">
        <header class="if-section-head">
          <div class="if-section-title">物品信息</div>
          <div class="if-section-sub text-muted">物品名称与分类将同步生成招领标题，供大厅展示与智能匹配</div>
        </header>

        <div class="if-grid-2">
          <el-form-item prop="itemName">
            <template #label>物品名称<span v-if="aiTouched('itemName')" class="if-dot" /></template>
            <el-input
              v-model="form.itemName"
              maxlength="100"
              show-word-limit
              placeholder="如 白色蓝牙耳机 / 校园卡"
              @input="markTouched('itemName')"
            />
          </el-form-item>

          <el-form-item prop="categoryId">
            <template #label>物品分类<span v-if="aiTouched('categoryId')" class="if-dot" /></template>
            <el-cascader
              v-model="form.categoryId"
              :options="cascaderOptions"
              :props="categoryProps"
              placeholder="选择物品分类"
              clearable
              filterable
              class="if-control"
              @change="markTouched('categoryId')"
            />
          </el-form-item>
        </div>

        <el-form-item>
          <template #label>招领标题<span class="if-optional">选填</span></template>
          <el-input v-model="form.title" maxlength="50" show-word-limit placeholder="默认与物品名称一致，可补充地点等信息" />
        </el-form-item>

        <div v-if="isSensitiveCategory" class="if-sensitive">
          <el-icon><WarningFilled /></el-icon>
          <span>证件卡类：招领信息将脱敏展示，认领须由失物招领处现场核验并留痕</span>
        </div>

        <div class="if-grid-4">
          <el-form-item>
            <template #label>颜色<span v-if="aiTouched('color')" class="if-dot" /></template>
            <el-input v-model="form.color" maxlength="20" placeholder="如 白色" @input="markTouched('color')" />
          </el-form-item>
          <el-form-item>
            <template #label>品牌<span v-if="aiTouched('brand')" class="if-dot" /></template>
            <el-input v-model="form.brand" maxlength="30" placeholder="如 Apple" @input="markTouched('brand')" />
          </el-form-item>
          <el-form-item>
            <template #label>型号<span v-if="aiTouched('model')" class="if-dot" /></template>
            <el-input v-model="form.model" maxlength="40" placeholder="如 AirPods Pro 2" @input="markTouched('model')" />
          </el-form-item>
          <el-form-item>
            <template #label>价值区间<span v-if="aiTouched('valueRange')" class="if-dot" /></template>
            <el-input v-model="form.valueRange" maxlength="20" placeholder="如 100-300 元" @input="markTouched('valueRange')" />
          </el-form-item>
        </div>

        <div class="if-field">
          <span class="if-field-label">外观特征<span v-if="aiTouched('styleFeatures')" class="if-dot" /></span>
          <FeatureChips
            v-model="form.styleFeatures"
            placeholder="如 白色 / 无线 / 入耳式，回车添加"
            @update:model-value="markTouched('styleFeatures')"
          />
        </div>
        <div class="if-field">
          <span class="if-field-label">独有辨识特征<span v-if="aiTouched('distinctFeatures')" class="if-dot" /></span>
          <FeatureChips
            v-model="form.distinctFeatures"
            placeholder="如 右耳磨损 / 贴纸 / 小熊挂件，回车添加"
            @update:model-value="markTouched('distinctFeatures')"
          />
        </div>
      </section>

      <!-- 保管位置 -->
      <section class="if-section" data-section="storage">
        <header class="if-section-head">
          <div class="if-section-title">保管位置</div>
          <div class="if-section-sub text-muted">入库后请将实物放入对应柜格，领出登记时按此位置取件</div>
        </header>

        <el-form-item prop="storageLocation">
          <template #label>柜格位置</template>
          <StorageLocationPicker v-model="form.storageLocation" class="if-control" />
        </el-form-item>

        <el-form-item>
          <template #label>备注<span class="if-optional">选填</span></template>
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="500"
            show-word-limit
            resize="none"
            placeholder="如 袋内有学生证一张、耳机仓电量耗尽等交接说明"
          />
        </el-form-item>
      </section>

      <!-- 拾获情况 -->
      <section class="if-section" data-section="pickup">
        <header class="if-section-head">
          <div class="if-section-title">拾获情况</div>
          <div class="if-section-sub text-muted">拾获时间最早可回溯 30 天；地点用于招领大厅展示与匹配初筛</div>
        </header>

        <div class="if-grid-2">
          <el-form-item prop="pickupTime">
            <template #label>拾获时间</template>
            <el-date-picker
              v-model="form.pickupTime"
              type="datetime"
              format="YYYY-MM-DD HH:mm"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="选择拾获时间"
              :disabled-date="disableDate"
              :shortcuts="timeShortcuts"
              :clearable="false"
              class="if-control"
            />
          </el-form-item>

          <el-form-item prop="locationId">
            <template #label>拾获地点</template>
            <LocationPicker v-model:id="form.locationId" v-model:detail="form.locationDetail" :options="locationOptions" />
          </el-form-item>
        </div>
      </section>

      <!-- 详细描述 -->
      <section class="if-section if-section-last" data-section="desc">
        <header class="if-section-head">
          <div class="if-section-title">详细描述<span v-if="aiTouched('description')" class="if-dot" /></div>
          <div class="if-section-sub text-muted">描述拾获经过与物品现状；证件卡类信息将自动脱敏展示</div>
        </header>

        <el-form-item prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="6"
            maxlength="2000"
            show-word-limit
            resize="vertical"
            placeholder="描述拾获经过、物品外观现状、可辨识细节等，便于失主确认"
            @input="markTouched('description')"
          />
        </el-form-item>

        <div v-if="sensitiveHit" class="if-sensitive-hit">
          <el-icon><WarningFilled /></el-icon>
          <span>内容包含违禁词「{{ sensitiveHit }}」，无法提交，请修改</span>
        </div>
      </section>
    </el-form>

    <!-- 提交栏 -->
    <footer class="if-footer">
      <div class="if-footer-hint text-muted">
        提交后台账即时在库，招领信息自动生成并进入平台审核
      </div>
      <div class="if-footer-actions">
        <el-button :disabled="submitting" @click="resetForm">重置</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">确认入库</el-button>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick, WarningFilled } from '@element-plus/icons-vue'
import ImageUploader from '@/components/publish/ImageUploader.vue'
import LocationPicker from '@/components/publish/LocationPicker.vue'
import FeatureChips from '@/components/common/FeatureChips.vue'
import StorageLocationPicker from './StorageLocationPicker.vue'
import { findSensitiveWord } from '@/utils/sensitiveWords'

const props = defineProps({
  categoryOptions: { type: Array, default: () => [] },
  locationOptions: { type: Array, default: () => [] },
  submitting: { type: Boolean, default: false },
  recognizingUrl: { type: String, default: '' },
  recognizedUrls: { type: Array, default: () => [] }
})

const emit = defineEmits(['submit', 'recognize'])

const formRef = ref(null)
const aiApplied = ref(false)
const aiCategoryName = ref('')
const aiSummary = ref('')
const aiRecognizedAt = ref('')
const aiTouchedFields = reactive(new Set())

const buildDefaults = () => ({
  itemName: '',
  categoryId: null,
  title: '',
  images: [],
  color: '',
  brand: '',
  model: '',
  valueRange: '',
  styleFeatures: [],
  distinctFeatures: [],
  storageLocation: '',
  remark: '',
  pickupTime: formatNow(),
  locationId: null,
  locationDetail: '',
  description: ''
})

const form = reactive(buildDefaults())

/* ---------- 分类与证件卡类 ---------- */

const categoryProps = { value: 'id', label: 'name', children: 'children', emitPath: false }

const cascaderOptions = computed(() => normalizeTree(props.categoryOptions))

const categoryIndex = computed(() => {
  const map = new Map()
  const walk = (nodes, sensitiveParent) => {
    for (const node of nodes) {
      const sensitive = sensitiveParent || node.sensitive === 1
      map.set(node.id, sensitive)
      if (node.children?.length) walk(node.children, sensitive)
    }
  }
  walk(props.categoryOptions, false)
  return map
})

const isSensitiveCategory = computed(
  () => !!form.categoryId && categoryIndex.value.get(form.categoryId) === true
)

/* ---------- 校验 ---------- */

const validatePickupTime = (rule, value, callback) => {
  if (!value) {
    callback(new Error('请选择拾获时间'))
    return
  }
  const time = new Date(String(value).replace(' ', 'T')).getTime()
  if (Number.isNaN(time)) {
    callback(new Error('时间格式不正确'))
    return
  }
  if (time > Date.now() + 5 * 60 * 1000) {
    callback(new Error('拾获时间不能晚于当前时间'))
    return
  }
  if (time < Date.now() - 30 * 24 * 3600 * 1000) {
    callback(new Error('拾获时间最早仅可回溯 30 天'))
    return
  }
  callback()
}

const rules = {
  itemName: [
    { required: true, message: '请填写物品名称', trigger: 'blur' },
    { max: 100, message: '物品名称不能超过 100 字', trigger: 'blur' }
  ],
  categoryId: [{ required: true, message: '请选择物品分类', trigger: 'change' }],
  storageLocation: [
    { required: true, message: '请指定保管位置', trigger: 'change' },
    { max: 50, message: '保管位置不能超过 50 字', trigger: 'blur' }
  ],
  pickupTime: [
    { required: true, message: '请选择拾获时间', trigger: 'change' },
    { validator: validatePickupTime, trigger: 'change' }
  ],
  locationId: [{ required: true, message: '请选择拾获地点', trigger: 'change' }],
  description: [
    { required: true, message: '请填写详细描述', trigger: 'blur' },
    { max: 2000, message: '描述不能超过 2000 字', trigger: 'blur' }
  ]
}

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

const sensitiveHit = computed(() => findSensitiveWord(form.itemName, form.title, form.description))

/* ---------- AI 回填 / 修正标记 ---------- */

const aiTouched = (key) => aiApplied.value && aiTouchedFields.has(key)

const markTouched = (key) => {
  if (!aiApplied.value) return
  aiTouchedFields.add(key)
}

const aiSource = computed(() => (aiRecognizedAt.value ? `识别于 ${aiRecognizedAt.value}` : ''))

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
    itemName: form.itemName.trim(),
    categoryId: form.categoryId,
    images: form.images,
    aiFeatures: hasFeatures ? aiFeatures : null,
    storageLocation: form.storageLocation.trim(),
    pickupTime: form.pickupTime,
    locationId: form.locationId,
    locationDetail: form.locationDetail.trim() || null,
    description: form.description.trim(),
    title: form.title.trim() || null,
    remark: form.remark.trim() || null
  }
}

const handleSubmit = async () => {
  const payload = await validateAndBuild()
  if (payload) emit('submit', payload)
}

const validateAndBuild = async () => {
  try {
    await formRef.value.validate()
  } catch {
    ElMessage.warning('请先完善表单必填信息')
    return null
  }
  if (sensitiveHit.value) {
    ElMessage.error(`内容包含违禁词「${sensitiveHit.value}」，请修改后提交`)
    return null
  }
  return buildPayload()
}

const resetForm = () => {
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

defineExpose({ applyRecognition, validateAndBuild, resetForm, addImage })
</script>

<style scoped>
.inbound-form {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 20px 22px 16px;
}

.if-notice {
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

.if-notice .el-icon {
  font-size: 15px;
  flex-shrink: 0;
}

.if-notice-text {
  min-width: 0;
}

.if-notice-extra {
  margin-left: auto;
  font-size: 12px;
  flex-shrink: 0;
}

.if-section + .if-section {
  margin-top: 22px;
  padding-top: 20px;
  border-top: 1px solid var(--lf-border-light);
}

.if-section-head {
  margin-bottom: 14px;
}

.if-section-title {
  font-size: 15px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
}

.if-section-sub {
  font-size: 12px;
  margin-top: 2px;
}

.if-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: rgba(37, 99, 235, 0.55);
  display: inline-block;
  margin-left: 6px;
  flex-shrink: 0;
}

.if-dot-inline {
  margin: 0 2px;
  vertical-align: middle;
}

.if-optional {
  margin-left: 6px;
  font-size: 11.5px;
  font-weight: 400;
  color: var(--lf-text-muted);
}

.if-grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 18px;
}

.if-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0 18px;
  margin-top: 2px;
}

.if-control {
  width: 100%;
}

.if-sensitive {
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
  box-sizing: border-box;
  margin-bottom: 16px;
}

.if-sensitive .el-icon {
  font-size: 14px;
  flex-shrink: 0;
}

.if-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 14px;
}

.if-field-label {
  font-size: 13px;
  color: var(--lf-text-secondary);
  font-weight: 500;
  display: inline-flex;
  align-items: center;
}

.if-sensitive-hit {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: #b45309;
  margin-top: -6px;
}

.if-sensitive-hit .el-icon {
  font-size: 14px;
  flex-shrink: 0;
}

.if-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--lf-border-light);
}

.if-footer-hint {
  font-size: 12px;
}

.if-footer-actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

.if-form :deep(.el-form-item__label) {
  padding-bottom: 4px;
  font-size: 13px;
  line-height: 1.6;
}

.if-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.if-form section:last-of-type :deep(.el-form-item:last-child) {
  margin-bottom: 0;
}

@media (max-width: 1024px) {
  .if-grid-4 {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .inbound-form {
    padding: 15px 15px 12px;
  }

  .if-grid-2,
  .if-grid-4 {
    grid-template-columns: 1fr;
  }

  .if-footer {
    flex-direction: column-reverse;
    align-items: stretch;
  }

  .if-footer-hint {
    text-align: center;
  }

  .if-footer-actions .el-button {
    flex: 1;
  }
}
</style>
