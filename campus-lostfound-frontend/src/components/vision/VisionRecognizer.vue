<template>
  <div class="vision-recognizer">
    <div class="vr-header">
      <div class="vr-title">
        <el-icon class="vr-title-icon"><MagicStick /></el-icon>
        <div>
          <div class="vr-title-text">{{ title }}</div>
          <div class="vr-title-sub">上传物品照片，AI 自动识别分类、颜色与特征</div>
        </div>
      </div>
      <span class="vr-state-chip" :class="'vr-state-' + status">{{ STATE_TEXT[status] }}</span>
    </div>

    <!-- 状态机步骤指示：上传照片 → AI 分析 → 识别完成 -->
    <div class="vr-steps">
      <div
        v-for="(step, index) in STEPS"
        :key="step"
        class="vr-step"
        :class="{ 'is-active': stepIndex === index, 'is-done': stepIndex > index, 'is-error': status === 'error' && index === 2 }"
      >
        <span class="vr-step-dot" />
        <span class="vr-step-label">{{ step }}</span>
        <span v-if="index < STEPS.length - 1" class="vr-step-line" />
      </div>
    </div>

    <div class="vr-body">
      <!-- idle：上传入口 -->
      <div
        v-if="status === 'idle'"
        class="vr-upload-zone"
        :class="{ 'is-dragover': dragover }"
        @click="pickFile"
        @dragover.prevent="dragover = true"
        @dragleave.prevent="dragover = false"
        @drop.prevent="onDrop"
      >
        <el-icon class="vr-upload-icon"><Picture /></el-icon>
        <div class="vr-upload-main">点击上传或拖拽物品照片</div>
        <div class="vr-upload-sub text-muted">支持 jpg / png / webp，单张不超过 10MB</div>
      </div>

      <!-- uploading / recognizing：过程面板 -->
      <div v-else-if="status === 'uploading' || status === 'recognizing'" class="vr-progress-panel">
        <el-image :src="previewUrl" fit="cover" class="vr-thumb" hide-on-click-modal :preview-src-list="[]" @click.stop>
          <template #error>
            <div class="vr-thumb vr-thumb-fallback"><el-icon><Picture /></el-icon></div>
          </template>
        </el-image>
        <div class="vr-progress-info">
          <div class="vr-stage-text">{{ stageText }}</div>
          <div class="vr-stage-meta text-muted">{{ stageMeta }}</div>
          <div class="vr-progress-track"><div class="vr-progress-bar" /></div>
        </div>
      </div>

      <!-- error：错误态 -->
      <div v-else-if="status === 'error'" class="vr-error-panel">
        <div class="vr-error-main">
          <el-image :src="previewUrl" fit="cover" class="vr-error-thumb" hide-on-click-modal :preview-src-list="[]" @click.stop>
            <template #error>
              <div class="vr-error-thumb vr-thumb-fallback"><el-icon><Picture /></el-icon></div>
            </template>
          </el-image>
          <el-icon class="vr-error-icon"><WarningFilled /></el-icon>
          <div class="vr-error-text">
            <div class="vr-error-title">本次识别未成功</div>
            <div class="vr-error-msg">{{ errorMessage }}</div>
          </div>
        </div>
        <div class="vr-error-actions">
          <el-button size="small" :disabled="!imageUrl" @click="recognize(imageUrl)">
            <el-icon><RefreshRight /></el-icon>重试识别
          </el-button>
          <el-button size="small" text @click="pickFile">重新选择照片</el-button>
          <el-button size="small" text type="primary" @click="emit('manual')">手动填写信息</el-button>
        </div>
      </div>

      <!-- done：结果面板 -->
      <template v-else-if="status === 'done' && recognition">
        <div class="vr-notice">
          <el-image :src="previewUrl" fit="cover" class="vr-notice-thumb" hide-on-click-modal :preview-src-list="[]" @click.stop>
            <template #error>
              <div class="vr-notice-thumb vr-thumb-fallback"><el-icon><Picture /></el-icon></div>
            </template>
          </el-image>
          <el-icon class="vr-notice-icon"><CircleCheck /></el-icon>
          <span>AI 已识别，请确认以下信息</span>
          <span class="vr-notice-duration text-muted">耗时 {{ (recognition.durationMs / 1000).toFixed(1) }}s</span>
        </div>

        <div class="vr-result-grid">
          <div class="vr-field">
            <span class="vr-field-label">物品分类</span>
            <span class="vr-field-value">
              <span class="chip chip-primary vr-category-chip">{{ recognition.result.categoryName || '未识别' }}</span>
              <span v-if="!recognition.categoryId" class="vr-field-warn">未映射到平台分类，请手动选择</span>
            </span>
          </div>
          <div class="vr-field">
            <span class="vr-field-label">颜色</span>
            <span class="vr-field-value">{{ recognition.result.color || '—' }}</span>
          </div>
          <div class="vr-field">
            <span class="vr-field-label">品牌</span>
            <span class="vr-field-value">{{ recognition.result.brand || '—' }}</span>
          </div>
          <div class="vr-field">
            <span class="vr-field-label">型号</span>
            <span class="vr-field-value">{{ recognition.result.model || '—' }}</span>
          </div>
          <div class="vr-field">
            <span class="vr-field-label">价值区间</span>
            <span class="vr-field-value">{{ recognition.result.valueRange || '—' }}</span>
          </div>
        </div>

        <div v-if="hasFeatures" class="vr-features">
          <div v-if="recognition.result.styleFeatures?.length" class="vr-feature-group">
            <span class="vr-feature-label">外观特征</span>
            <div class="vr-feature-chips">
              <span v-for="item in recognition.result.styleFeatures" :key="'s-' + item" class="chip">{{ item }}</span>
            </div>
          </div>
          <div v-if="recognition.result.distinctFeatures?.length" class="vr-feature-group">
            <span class="vr-feature-label">独有辨识特征</span>
            <div class="vr-feature-chips">
              <span v-for="item in recognition.result.distinctFeatures" :key="'d-' + item" class="chip">{{ item }}</span>
            </div>
          </div>
        </div>

        <div v-if="recognition.result.summary" class="vr-summary">
          <span class="vr-field-label">识别摘要</span>
          <p class="vr-summary-text">{{ recognition.result.summary }}</p>
        </div>

        <div class="vr-done-actions">
          <el-button size="small" @click="recognize(imageUrl)">
            <el-icon><RefreshRight /></el-icon>重新识别
          </el-button>
          <el-button size="small" text @click="pickFile">更换图片</el-button>
          <el-button size="small" text type="primary" @click="emit('manual')">手动修正信息</el-button>
        </div>
      </template>
    </div>

    <input ref="fileRef" type="file" accept="image/jpeg,image/png,image/gif,image/webp,image/bmp" class="vr-file-input" @change="onFileChange" />
  </div>
</template>

<script setup>
import { ref, computed, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { uploadFileApi } from '@/api/file'
import { recognizeImageApi } from '@/api/vision'
import { formatImageUrl } from '@/utils/url'

const props = defineProps({
  modelValue: { type: Object, default: null },
  bizType: { type: String, default: 'found' },
  title: { type: String, default: '物品照片 AI 识别' },
  autoRecognize: { type: Boolean, default: true }
})

const emit = defineEmits(['update:modelValue', 'success', 'error', 'manual', 'uploaded'])

const STEPS = ['上传照片', 'AI 分析', '识别完成']
const STATE_TEXT = {
  idle: '待上传',
  uploading: '上传中',
  recognizing: '分析中',
  done: '已完成',
  error: '识别失败'
}
const RECOGNIZE_STAGES = [
  '正在调用视觉模型…',
  '模型分析照片中…',
  '提取颜色与外观特征…',
  '比对分类字典…',
  '生成结构化描述…'
]

const status = ref('idle')
const imageUrl = ref('')
const localPreview = ref('')
const errorMessage = ref('')
const uploadPercent = ref(0)
const recognition = ref(null)
const elapsedMs = ref(0)
const dragover = ref(false)
const fileRef = ref(null)
let stageTimer = null

const stepIndex = computed(() => {
  switch (status.value) {
    case 'idle':
      return 0
    case 'uploading':
      return 0
    case 'recognizing':
      return 1
    case 'done':
      return 2
    default:
      return 2
  }
})

const previewUrl = computed(() => localPreview.value || formatImageUrl(imageUrl.value))
const stageIndex = computed(() => Math.min(Math.floor(elapsedMs.value / 4000), RECOGNIZE_STAGES.length - 1))
const stageText = computed(() => {
  if (status.value === 'uploading') {
    return uploadPercent.value > 0 ? `正在上传照片… ${uploadPercent.value}%` : '正在上传照片…'
  }
  return RECOGNIZE_STAGES[stageIndex.value]
})
const stageMeta = computed(() => {
  if (status.value === 'uploading') {
    return '图片经 MD5 去重后存储，识别在服务端完成'
  }
  const seconds = (elapsedMs.value / 1000).toFixed(0)
  return `视觉模型真实推理通常 5~20 秒 · 已用时 ${seconds}s`
})
const hasFeatures = computed(() =>
  recognition.value && ((recognition.value.result.styleFeatures?.length ?? 0) > 0 || (recognition.value.result.distinctFeatures?.length ?? 0) > 0)
)

const pickFile = () => fileRef.value?.click()

const onDrop = (event) => {
  dragover.value = false
  const file = event.dataTransfer?.files?.[0]
  if (file) {
    handleFile(file)
  }
}

const onFileChange = (event) => {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (file) {
    handleFile(file)
  }
}

const validateFile = (file) => {
  if (!/^image\/(jpeg|png|gif|webp|bmp)$/.test(file.type)) {
    ElMessage.error('仅支持 jpg / png / gif / webp / bmp 格式图片')
    return false
  }
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.error('图片大小不能超过 10MB')
    return false
  }
  return true
}

const handleFile = async (file) => {
  if (!validateFile(file)) return
  errorMessage.value = ''
  recognition.value = null
  emit('update:modelValue', null)
  status.value = 'uploading'
  uploadPercent.value = 0
  releaseLocalPreview()
  localPreview.value = URL.createObjectURL(file)
  try {
    const res = await uploadFileApi(file, (event) => {
      uploadPercent.value = Math.round((event.loaded / event.total) * 100) || 0
    })
    if (!res.success || !res.data?.fileUrl) {
      throw new Error(res.message || '图片上传失败')
    }
    imageUrl.value = res.data.fileUrl
    emit('uploaded', imageUrl.value)
    if (props.autoRecognize) {
      await recognize(imageUrl.value)
    } else {
      status.value = 'idle'
    }
  } catch (error) {
    status.value = 'error'
    errorMessage.value = error?.response?.data?.message || error?.message || '图片上传失败，请重试'
  }
}

/**
 * 调用识别接口（上传后自动触发；重试 / 外部传入图片直链时复用）
 * 独立超时 90s（识别真实推理 5~20s，见 api/vision.js）
 */
const recognize = async (url) => {
  if (!url) {
    ElMessage.warning('请先上传照片')
    return
  }
  clearStageTimer()
  // 外部传入图片（如发布页图片网格上的“AI 识别”）时同步预览图
  if (url !== imageUrl.value) {
    imageUrl.value = url
    releaseLocalPreview()
  }
  status.value = 'recognizing'
  errorMessage.value = ''
  elapsedMs.value = 0
  const start = Date.now()
  stageTimer = setInterval(() => {
    elapsedMs.value = Date.now() - start
  }, 200)
  try {
    const res = await recognizeImageApi({ fileUrl: url, bizType: props.bizType })
    if (!res.success || !res.data?.result) {
      throw new Error(res.message || '识别失败，请重试或手动填写')
    }
    recognition.value = {
      imageUrl: url,
      categoryId: res.data.categoryId ?? null,
      result: res.data.result,
      durationMs: res.data.durationMs ?? Date.now() - start
    }
    status.value = 'done'
    emit('update:modelValue', recognition.value)
    emit('success', recognition.value)
  } catch (error) {
    status.value = 'error'
    errorMessage.value = error?.response?.data?.message || error?.message || '识别服务异常，请稍后重试'
    emit('error', errorMessage.value)
  } finally {
    clearStageTimer()
  }
}

const clearStageTimer = () => {
  if (stageTimer) {
    clearInterval(stageTimer)
    stageTimer = null
  }
}

const releaseLocalPreview = () => {
  if (localPreview.value) {
    URL.revokeObjectURL(localPreview.value)
    localPreview.value = ''
  }
}

const reset = () => {
  clearStageTimer()
  status.value = 'idle'
  imageUrl.value = ''
  recognition.value = null
  errorMessage.value = ''
  uploadPercent.value = 0
  releaseLocalPreview()
  emit('update:modelValue', null)
}

onBeforeUnmount(() => {
  clearStageTimer()
  releaseLocalPreview()
})

defineExpose({ recognize, reset, handleFile })
</script>

<style scoped>
.vision-recognizer {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 18px 20px 20px;
}

/* 头部 */
.vr-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.vr-title {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.vr-title-icon {
  color: var(--lf-primary);
  font-size: 20px;
  margin-top: 2px;
}

.vr-title-text {
  font-size: 15px;
  font-weight: 600;
}

.vr-title-sub {
  font-size: 12px;
  color: var(--lf-text-muted);
  margin-top: 2px;
}

.vr-state-chip {
  font-size: 12px;
  color: var(--lf-text-muted);
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  padding: 1px 10px;
  white-space: nowrap;
}

.vr-state-chip.vr-state-done {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.vr-state-chip.vr-state-error {
  color: #b45309;
  border-color: rgba(180, 83, 9, 0.3);
}

/* 步骤指示 */
.vr-steps {
  display: flex;
  align-items: center;
  margin: 14px 0 16px;
}

.vr-step {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 1;
  min-width: 0;
}

.vr-step-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  border: 1.5px solid var(--lf-border);
  background: #fff;
  flex-shrink: 0;
  transition: all var(--lf-transition);
}

.vr-step-label {
  font-size: 12px;
  color: var(--lf-text-muted);
  white-space: nowrap;
}

.vr-step-line {
  flex: 1;
  height: 1px;
  background: var(--lf-border-light);
  margin: 0 8px;
}

.vr-step.is-active .vr-step-dot {
  border-color: var(--lf-primary);
  background: var(--lf-primary);
}

.vr-step.is-active .vr-step-label {
  color: var(--lf-primary);
  font-weight: 500;
}

.vr-step.is-done .vr-step-dot {
  border-color: var(--lf-primary);
  background: rgba(37, 99, 235, 0.25);
}

.vr-step.is-done .vr-step-label {
  color: var(--lf-text-secondary);
}

.vr-step.is-error .vr-step-dot {
  border-color: #b45309;
  background: rgba(180, 83, 9, 0.35);
}

.vr-step.is-error .vr-step-label {
  color: #b45309;
}

/* 上传区 */
.vr-upload-zone {
  border: 1px dashed var(--lf-border);
  border-radius: var(--lf-radius);
  padding: 34px 20px;
  text-align: center;
  cursor: pointer;
  transition: border-color var(--lf-transition), background-color var(--lf-transition);
}

.vr-upload-zone:hover,
.vr-upload-zone.is-dragover {
  border-color: rgba(37, 99, 235, 0.45);
  background: var(--lf-primary-bg);
}

.vr-upload-icon {
  font-size: 34px;
  color: rgba(37, 99, 235, 0.55);
  margin-bottom: 8px;
}

.vr-upload-main {
  font-size: 14px;
  color: var(--lf-text-secondary);
}

.vr-upload-sub {
  font-size: 12px;
  margin-top: 4px;
}

/* 过程面板 */
.vr-progress-panel {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 6px 0 2px;
}

.vr-thumb {
  width: 76px;
  height: 76px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
}

.vr-thumb-fallback {
  background: var(--lf-bg-soft);
  font-size: 22px;
}

.vr-progress-info {
  flex: 1;
  min-width: 0;
}

.vr-stage-text {
  font-size: 14px;
  color: var(--lf-text);
  font-weight: 500;
}

.vr-stage-meta {
  font-size: 12px;
  margin-top: 3px;
}

.vr-progress-track {
  height: 3px;
  border-radius: 2px;
  background: var(--lf-primary-bg);
  margin-top: 12px;
  overflow: hidden;
  position: relative;
}

.vr-progress-bar {
  position: absolute;
  top: 0;
  left: -40%;
  width: 40%;
  height: 100%;
  border-radius: 2px;
  background: rgba(37, 99, 235, 0.55);
  animation: vr-slide 1.4s ease-in-out infinite;
}

@keyframes vr-slide {
  0% {
    left: -40%;
  }
  100% {
    left: 100%;
  }
}

/* 错误面板 */
.vr-error-main {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.vr-error-icon {
  font-size: 20px;
  color: #b45309;
  margin-top: 1px;
}

.vr-error-title {
  font-size: 14px;
  font-weight: 500;
  color: #7c4a03;
}

.vr-error-msg {
  font-size: 13px;
  color: var(--lf-text-secondary);
  margin-top: 3px;
  word-break: break-all;
}

.vr-error-actions {
  display: flex;
  gap: 10px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--lf-border-light);
}

/* 结果面板 */
.vr-notice {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
  border-radius: var(--lf-radius);
  padding: 7px 12px;
}

.vr-notice-thumb,
.vr-error-thumb {
  width: 42px;
  height: 42px;
  border-radius: 6px;
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
}

.vr-notice-icon {
  font-size: 15px;
}

.vr-notice-duration {
  margin-left: auto;
  font-size: 12px;
}

.vr-result-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 24px;
  margin-top: 14px;
}

.vr-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.vr-field-label {
  font-size: 12px;
  color: var(--lf-text-muted);
}

.vr-field-value {
  font-size: 14px;
  color: var(--lf-text);
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  min-height: 22px;
}

.vr-category-chip {
  max-width: 100%;
}

.vr-field-warn {
  font-size: 12px;
  color: #b45309;
}

.vr-features {
  margin-top: 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.vr-feature-group {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.vr-feature-label {
  font-size: 12px;
  color: var(--lf-text-muted);
  flex-shrink: 0;
  line-height: 26px;
}

.vr-feature-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.vr-summary {
  margin-top: 14px;
}

.vr-summary-text {
  font-size: 13px;
  color: var(--lf-text-secondary);
  line-height: 1.7;
  margin-top: 4px;
}

.vr-done-actions {
  display: flex;
  gap: 10px;
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px solid var(--lf-border-light);
}

.vr-file-input {
  display: none;
}

/* 移动端 */
@media (max-width: 768px) {
  .vision-recognizer {
    padding: 14px 15px 16px;
  }

  .vr-result-grid {
    grid-template-columns: 1fr;
    gap: 10px;
  }

  .vr-step-label {
    font-size: 11px;
  }

  .vr-feature-group {
    flex-direction: column;
    gap: 4px;
  }

  .vr-feature-label {
    line-height: 1.6;
  }

  .vr-upload-zone {
    padding: 26px 16px;
  }
}
</style>
