<template>
  <div class="image-uploader">
    <div class="iu-grid">
      <div v-for="(url, index) in images" :key="url" class="iu-tile">
        <el-image
          :src="formatImageUrl(url)"
          fit="cover"
          class="iu-image"
          :preview-src-list="previewList"
          :initial-index="index"
          hide-on-click-modal
        >
          <template #error>
            <div class="iu-image iu-image-fallback"><el-icon><Picture /></el-icon></div>
          </template>
        </el-image>

        <span v-if="index === 0" class="iu-cover-tag">封面</span>
        <span v-if="recognizedUrls.includes(url)" class="iu-ai-badge">
          <el-icon><MagicStick /></el-icon>已识别
        </span>

        <!-- AI 识别进行中遮罩 -->
        <div v-if="recognizingUrl === url" class="iu-recognizing">
          <el-icon class="is-loading"><Loading /></el-icon>
          <span>AI 识别中</span>
        </div>

        <!-- hover 操作条：识别 / 设为封面 / 删除 -->
        <div class="iu-actions" @click.stop>
          <el-tooltip content="AI 识别该照片" placement="top" :show-after="300">
            <el-icon class="iu-action" @click.stop="emit('recognize', url)"><MagicStick /></el-icon>
          </el-tooltip>
          <el-tooltip v-if="index > 0" content="设为封面" placement="top" :show-after="300">
            <el-icon class="iu-action" @click.stop="setCover(index)"><Picture /></el-icon>
          </el-tooltip>
          <el-tooltip content="删除照片" placement="top" :show-after="300">
            <el-icon class="iu-action" @click.stop="removeAt(index)"><Delete /></el-icon>
          </el-tooltip>
        </div>
      </div>

      <!-- 上传入口 -->
      <div
        v-if="images.length < max"
        class="iu-add"
        :class="{ 'is-loading': uploading }"
        @click="pickFiles"
        @dragover.prevent
        @drop.prevent="onDrop"
      >
        <el-icon class="is-loading" v-if="uploading"><Loading /></el-icon>
        <el-icon v-else><Plus /></el-icon>
        <span class="iu-add-text">{{ uploading ? '上传中' : '上传照片' }}</span>
        <span class="iu-add-count">{{ images.length }}/{{ max }}</span>
      </div>
    </div>

    <div class="iu-hint text-muted">
      支持 jpg / png / webp，单张不超过 10MB；第一张为封面，悬停照片可触发 AI 识别
    </div>

    <input
      ref="fileRef"
      type="file"
      class="iu-file-input"
      accept="image/jpeg,image/png,image/gif,image/webp,image/bmp"
      multiple
      @change="onFileChange"
    />
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { Picture, MagicStick, Delete, Plus, Loading } from '@element-plus/icons-vue'
import { uploadFileApi } from '@/api/file'
import { formatImageUrl } from '@/utils/url'

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  max: { type: Number, default: 9 },
  recognizingUrl: { type: String, default: '' },
  recognizedUrls: { type: Array, default: () => [] }
})

const emit = defineEmits(['update:modelValue', 'recognize'])

const fileRef = ref(null)
const uploading = ref(false)

const images = computed(() => (Array.isArray(props.modelValue) ? props.modelValue.filter(Boolean) : []))
const previewList = computed(() => images.value.map(formatImageUrl))

const pickFiles = () => {
  if (!uploading.value) {
    fileRef.value?.click()
  }
}

const onDrop = (event) => {
  const files = Array.from(event.dataTransfer?.files || [])
  handleFiles(files)
}

const onFileChange = (event) => {
  const files = Array.from(event.target.files || [])
  event.target.value = ''
  handleFiles(files)
}

const validateFile = (file) => {
  if (!/^image\/(jpeg|png|gif|webp|bmp)$/.test(file.type)) {
    ElMessage.error(`「${file.name}」不是支持的图片格式`)
    return false
  }
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.error(`「${file.name}」超过 10MB 大小限制`)
    return false
  }
  return true
}

const handleFiles = async (files) => {
  const valid = files.filter(validateFile)
  if (!valid.length) return
  const remain = props.max - images.value.length
  if (remain <= 0) {
    ElMessage.warning(`最多上传 ${props.max} 张照片`)
    return
  }
  const pending = valid.slice(0, remain)
  if (valid.length > remain) {
    ElMessage.warning(`最多上传 ${props.max} 张照片，超出部分已忽略`)
  }

  uploading.value = true
  const uploaded = []
  for (const file of pending) {
    try {
      const res = await uploadFileApi(file)
      if (res.success && res.data?.fileUrl) {
        uploaded.push(res.data.fileUrl)
      } else {
        ElMessage.error(res.message || `「${file.name}」上传失败`)
      }
    } catch (error) {
      ElMessage.error(`「${file.name}」上传失败，请重试`)
    }
  }
  uploading.value = false
  if (uploaded.length) {
    emit('update:modelValue', [...images.value, ...uploaded])
  }
}

const removeAt = (index) => {
  const next = [...images.value]
  next.splice(index, 1)
  emit('update:modelValue', next)
}

const setCover = (index) => {
  const next = [...images.value]
  const [picked] = next.splice(index, 1)
  next.unshift(picked)
  emit('update:modelValue', next)
}
</script>

<style scoped>
.iu-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(104px, 1fr));
  gap: 10px;
}

.iu-tile {
  position: relative;
  aspect-ratio: 1 / 1;
  border-radius: var(--lf-radius);
  overflow: hidden;
  border: 1px solid var(--lf-border-light);
  background: var(--lf-bg-soft);
}

.iu-image {
  width: 100%;
  height: 100%;
  display: block;
  cursor: zoom-in;
}

.iu-image-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
  font-size: 22px;
  cursor: default;
}

.iu-cover-tag {
  position: absolute;
  top: 6px;
  right: 6px;
  font-size: 11px;
  line-height: 1.5;
  color: #fff;
  background: rgba(31, 35, 41, 0.55);
  padding: 0 7px;
  border-radius: 999px;
  pointer-events: none;
}

.iu-ai-badge {
  position: absolute;
  top: 6px;
  left: 6px;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 11px;
  line-height: 1.5;
  color: var(--lf-primary);
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(37, 99, 235, 0.3);
  padding: 0 6px;
  border-radius: 999px;
  pointer-events: none;
}

.iu-ai-badge .el-icon {
  font-size: 11px;
}

.iu-recognizing {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 5px;
  background: rgba(255, 255, 255, 0.78);
  color: var(--lf-primary);
  font-size: 12px;
}

.iu-recognizing .el-icon {
  font-size: 20px;
}

.iu-actions {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  justify-content: center;
  gap: 14px;
  padding: 8px 0 7px;
  background: linear-gradient(transparent, rgba(15, 23, 32, 0.58));
  opacity: 0;
  transition: opacity var(--lf-transition);
  pointer-events: none;
}

.iu-tile:hover .iu-actions {
  opacity: 1;
  pointer-events: auto;
}

.iu-action {
  color: #fff;
  font-size: 15px;
  cursor: pointer;
  transition: transform var(--lf-transition);
}

.iu-action:hover {
  transform: translateY(-1px);
  color: var(--lf-primary-light);
}

.iu-add {
  aspect-ratio: 1 / 1;
  border: 1px dashed var(--lf-border);
  border-radius: var(--lf-radius);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  cursor: pointer;
  color: var(--lf-text-muted);
  transition: border-color var(--lf-transition), background-color var(--lf-transition), color var(--lf-transition);
}

.iu-add .el-icon {
  font-size: 22px;
}

.iu-add:hover,
.iu-add.is-loading {
  border-color: rgba(37, 99, 235, 0.45);
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
}

.iu-add.is-loading {
  cursor: default;
}

.iu-add-text {
  font-size: 12px;
}

.iu-add-count {
  font-size: 11px;
  opacity: 0.7;
}

.iu-hint {
  font-size: 12px;
  margin-top: 10px;
}

.iu-file-input {
  display: none;
}

@media (max-width: 768px) {
  .iu-grid {
    grid-template-columns: repeat(auto-fill, minmax(88px, 1fr));
    gap: 8px;
  }

  .iu-actions {
    gap: 10px;
  }
}
</style>
