<template>
  <div class="composer" @dragover.prevent @drop.prevent="onDrop">
    <div class="composer-box" :class="{ 'is-focus': focused }" @click="focus">
      <div v-if="attachments.length" class="composer-attachments" aria-label="待发送图片">
        <div v-for="item in attachments" :key="item.id" class="composer-attachment">
          <img :src="item.preview" :alt="item.file.name || '已粘贴图片'" />
          <span v-if="item.status === 'uploading'" class="attachment-state"><el-icon :size="16" class="is-loading"><Loading /></el-icon></span>
          <button v-if="item.status === 'failed'" type="button" class="attachment-state attachment-retry" :title="item.error" @click.stop="uploadAttachment(item)"><el-icon :size="15"><RefreshRight /></el-icon><span>重试</span></button>
          <button type="button" class="attachment-remove" aria-label="移除图片" @click.stop="removeAttachment(item.id)"><el-icon :size="11"><Close /></el-icon></button>
        </div>
      </div>
      <textarea
        ref="textareaRef" v-model="draft" class="composer-input" rows="1" maxlength="2000"
        :placeholder="busy ? '可以继续输入，等待回复后发送' : '描述物品、上传照片，或问我校园失物招领的问题'"
        aria-label="消息内容" @input="autoGrow" @focus="focused = true" @blur="focused = false"
        @keydown="handleKeydown" @compositionstart="composing = true" @compositionend="composing = false" @paste="onPaste"
      />
      <div class="composer-bar">
        <button type="button" class="composer-attach" :disabled="busy || attachments.length >= 3" :title="attachments.length >= 3 ? '最多 3 张图片' : '上传图片，最多 3 张，单张不超过 10MB'" aria-label="上传图片" @click.stop="fileRef?.click()"><el-icon :size="18"><Picture /></el-icon></button>
        <span class="composer-hint">{{ uploading ? '图片上传中' : hasFailed ? '图片上传失败，请重试或移除' : 'Enter 发送 · Shift + Enter 换行' }}</span>
        <span v-if="draft.length > 1800" class="composer-count" :class="{ 'is-max': draft.length >= 2000 }">{{ draft.length }}/2000</span>
        <button v-if="busy" type="button" class="composer-stop" @click.stop="emit('stop')"><el-icon :size="13"><VideoPause /></el-icon><span>停止</span></button>
        <button v-else type="button" class="composer-send" :disabled="!canSend" title="发送（Enter）" aria-label="发送消息" @click.stop="submit"><el-icon :size="17"><Top /></el-icon></button>
      </div>
    </div>
    <p class="composer-note">支持图片上传、粘贴 · 最多 3 张，单张 10MB</p>
    <input ref="fileRef" class="composer-file-input" type="file" accept="image/jpeg,image/png,image/gif,image/webp,image/bmp" multiple @change="onFileChange" />
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Close, Loading, Picture, RefreshRight, Top, VideoPause } from '@element-plus/icons-vue'
import { uploadFileApi } from '@/api/file'

const props = defineProps({ busy: { type: Boolean, default: false } })
const emit = defineEmits(['send', 'stop'])
const draft = ref('')
const focused = ref(false)
const composing = ref(false)
const textareaRef = ref(null)
const fileRef = ref(null)
const attachments = ref([])
let nextAttachmentId = 0
const uploading = computed(() => attachments.value.some(item => item.status === 'uploading'))
const hasFailed = computed(() => attachments.value.some(item => item.status === 'failed'))
const canSend = computed(() => !props.busy && !uploading.value && !hasFailed.value && (!!draft.value.trim() || attachments.value.some(item => item.url)))
const focus = () => textareaRef.value?.focus()
const autoGrow = async () => {
  await nextTick()
  const input = textareaRef.value
  if (!input) return
  input.style.height = 'auto'
  input.style.height = `${Math.min(input.scrollHeight, 144)}px`
}
const submit = () => {
  if (!canSend.value || composing.value) return
  emit('send', draft.value.trim(), { images: attachments.value.map(item => item.url).filter(Boolean) })
  draft.value = ''
  attachments.value.forEach(item => URL.revokeObjectURL(item.preview))
  attachments.value = []
  autoGrow()
  focus()
}
const handleKeydown = event => {
  if (event.key !== 'Enter' || event.shiftKey || event.isComposing || composing.value || event.keyCode === 229) return
  event.preventDefault()
  submit()
}
const uploadAttachment = async item => {
  if (item.status === 'uploading') return
  item.status = 'uploading'
  item.error = ''
  try {
    const response = await uploadFileApi(item.file)
    if (!response.success || !response.data?.fileUrl) throw new Error(response.message || '上传失败')
    if (!attachments.value.some(current => current.id === item.id)) return
    item.url = response.data.fileUrl
    item.status = 'completed'
  } catch (error) {
    if (!attachments.value.some(current => current.id === item.id)) return
    item.status = 'failed'
    item.error = error?.message || '上传失败，请重试'
  }
}
const addFiles = files => {
  if (props.busy) return
  const valid = []
  for (const file of files) {
    if (!/^image\/(jpeg|png|gif|webp|bmp)$/.test(file.type)) {
      ElMessage.warning('支持 JPG、PNG、GIF、WebP、BMP 图片')
    } else if (file.size > 10 * 1024 * 1024) {
      ElMessage.warning(`「${file.name || '图片'}」超过 10MB`)
    } else valid.push(file)
  }
  const remaining = 3 - attachments.value.length
  if (valid.length > remaining) ElMessage.warning('每条消息最多上传 3 张图片')
  for (const file of valid.slice(0, remaining)) {
    const id = ++nextAttachmentId
    attachments.value.push({ id, file, preview: URL.createObjectURL(file), url: '', status: 'pending', error: '' })
    // Retrieve the reactive entry so asynchronous upload updates render immediately.
    uploadAttachment(attachments.value.find(item => item.id === id))
  }
}
const onFileChange = event => { addFiles(Array.from(event.target.files || [])); event.target.value = '' }
const onDrop = event => addFiles(Array.from(event.dataTransfer?.files || []))
const onPaste = event => {
  const images = Array.from(event.clipboardData?.items || []).filter(item => item.kind === 'file' && item.type.startsWith('image/')).map(item => item.getAsFile()).filter(Boolean)
  if (!images.length) return
  event.preventDefault()
  addFiles(images)
}
const removeAttachment = id => {
  const attachment = attachments.value.find(item => item.id === id)
  if (attachment) URL.revokeObjectURL(attachment.preview)
  attachments.value = attachments.value.filter(item => item.id !== id)
}
onBeforeUnmount(() => attachments.value.forEach(item => URL.revokeObjectURL(item.preview)))
defineExpose({ focus, setDraft: value => { draft.value = String(value || ''); autoGrow(); focus() } })
</script>

<style scoped>
.composer { width: 100%; }
.composer-box { border: 1px solid var(--lf-border); border-radius: 10px; background: #fff; padding: 13px 14px 9px; transition: border-color .18s ease-out; cursor: text; }
.composer-box:hover { border-color: #cbd1db; }
.composer-box.is-focus { border-color: rgba(37, 99, 235, .55); }
.composer-input { display: block; box-sizing: border-box; width: 100%; padding: 0; border: 0; outline: 0; resize: none; background: transparent; font: inherit; font-size: 14px; line-height: 1.75; color: var(--lf-text); max-height: 144px; }
.composer-input::placeholder { color: rgba(31, 35, 41, .38); }
.composer-bar { display: flex; align-items: center; gap: 10px; margin-top: 10px; }
.composer-attach { width: 28px; height: 28px; display: inline-flex; align-items: center; justify-content: center; padding: 0; border: 0; border-radius: 5px; background: transparent; color: var(--lf-text-muted); cursor: pointer; flex-shrink: 0; }
.composer-attach:hover:not(:disabled) { color: var(--lf-primary); background: rgba(37, 99, 235, .04); }
.composer-hint { flex: 1; min-width: 0; font-size: 11px; color: var(--lf-text-muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.composer-count { font-size: 11px; color: var(--lf-text-muted); }
.composer-count.is-max { color: #b45309; }
.composer-send { width: 31px; height: 31px; display: inline-flex; align-items: center; justify-content: center; padding: 0; border: 0; border-radius: 7px; color: #fff; background: var(--lf-primary); cursor: pointer; flex-shrink: 0; }
.composer-send:hover:not(:disabled) { background: #1d4ed8; }
.composer-send:disabled { opacity: .35; cursor: not-allowed; }
.composer-stop { display: inline-flex; align-items: center; gap: 5px; padding: 6px 10px; border: 1px solid var(--lf-border); border-radius: 6px; background: transparent; color: var(--lf-text-secondary); font: inherit; font-size: 12px; cursor: pointer; }
.composer-stop:hover { color: var(--lf-primary); border-color: rgba(37, 99, 235, .35); }
.composer-attach:disabled { opacity: .35; cursor: not-allowed; }
.composer-note { margin: 7px 0 0; font-size: 10.5px; color: var(--lf-text-muted); opacity: .75; text-align: center; }
.composer-file-input { display: none; }
.composer-attachments { display: flex; flex-wrap: wrap; gap: 9px; margin: 1px 0 12px; }
.composer-attachment { position: relative; width: 68px; height: 68px; flex-shrink: 0; }
.composer-attachment > img { display: block; width: 100%; height: 100%; object-fit: cover; border-radius: 7px; }
.attachment-remove { position: absolute; right: -5px; top: -5px; width: 18px; height: 18px; display: flex; align-items: center; justify-content: center; border: 0; border-radius: 50%; background: #fff; color: var(--lf-text-secondary); cursor: pointer; padding: 0; }
.attachment-remove:hover { color: var(--lf-primary); }
.attachment-state { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; gap: 3px; background: rgba(255,255,255,.8); color: var(--lf-primary); border: 0; border-radius: 7px; font: inherit; font-size: 11px; }
.attachment-retry { cursor: pointer; color: #b45309; }
button:focus-visible { outline: 1px solid var(--lf-primary); outline-offset: 3px; }
@media (max-width: 600px) { .composer-hint { font-size: 10px; } .composer-bar { gap: 7px; } .composer-box { padding: 11px 12px 8px; } .composer-input { font-size: 16px; } .composer-note { font-size: 10px; } }
</style>
