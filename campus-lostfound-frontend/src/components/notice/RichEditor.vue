<template>
  <div class="rich-editor">
    <Toolbar class="rich-editor__toolbar" :editor="editorRef" :default-config="toolbarConfig" :mode="mode" />
    <Editor
      v-model="html"
      class="rich-editor__body"
      :style="{ height: `${height}px` }"
      :default-config="editorConfig"
      :mode="mode"
      @on-created="handleCreated"
    />
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, shallowRef, watch } from 'vue'
import { ElMessage } from 'element-plus'
import '@wangeditor/editor/dist/css/style.css'
import { Editor, Toolbar } from '@wangeditor/editor-for-vue'
import { uploadFileApi } from '@/api/file'
import { formatImageUrl } from '@/utils/url'

/**
 * wangEditor 富文本编辑器封装（公告/通知共用）：
 * 容器高度固定、图片上传走 /file/upload（MD5 去重）、卸载时销毁编辑器实例
 */
const props = defineProps({
  modelValue: { type: String, default: '' },
  height: { type: Number, default: 320 },
  placeholder: { type: String, default: '请输入正文内容…' }
})

const emit = defineEmits(['update:modelValue'])

const mode = 'default'
const editorRef = shallowRef()
const html = ref(props.modelValue || '<p><br></p>')

watch(
  () => props.modelValue,
  (val) => {
    if (val !== html.value) html.value = val
  }
)

watch(html, (val) => emit('update:modelValue', val))

const toolbarConfig = {
  // 视频上传与全屏在弹窗场景不可用，从工具栏剔除
  excludeKeys: ['group-video', 'fullScreen']
}

const editorConfig = computed(() => ({
  placeholder: props.placeholder,
  scroll: true,
  MENU_CONF: {
    uploadImage: {
      maxFileSize: 10 * 1024 * 1024,
      customUpload: async (file, insertFn) => {
        if (file.size > 10 * 1024 * 1024) {
          ElMessage.error('图片大小不能超过 10MB')
          return
        }
        try {
          const res = await uploadFileApi(file)
          if (res.success && res.data?.fileUrl) {
            insertFn(formatImageUrl(res.data.fileUrl), file.name.replace(/\.[^.]+$/, ''), '')
          } else {
            ElMessage.error(res.message || '图片上传失败，请重试')
          }
        } catch {
          ElMessage.error('图片上传失败，请检查网络后重试')
        }
      }
    }
  }
}))

const handleCreated = (editor) => {
  editorRef.value = editor
}

/** 供表单校验使用：当前正文纯文本 */
const getText = () => editorRef.value?.getText() || ''

defineExpose({ getText })

onBeforeUnmount(() => {
  editorRef.value?.destroy()
  editorRef.value = null
})
</script>

<style scoped>
.rich-editor {
  border: 1px solid var(--lf-border);
  border-radius: var(--lf-radius);
  overflow: hidden;
  z-index: 2;
}

.rich-editor__toolbar {
  border-bottom: 1px solid var(--lf-border-light);
}

.rich-editor__body {
  overflow: hidden;
}

.rich-editor__body :deep(.w-e-text-container) {
  background: #fff;
}

.rich-editor__body :deep(.w-e-text-container [data-slate-editor]) {
  padding: 12px 16px;
  font-size: 14px;
  line-height: 1.75;
}

.rich-editor__body :deep(.w-e-text-container p),
.rich-editor__body :deep(.w-e-text-container li) {
  margin: 0 0 8px;
}

.rich-editor__body :deep(img) {
  max-width: 100%;
  border-radius: 6px;
}

.rich-editor__body :deep(blockquote) {
  margin: 8px 0;
  padding: 4px 12px;
  border-left: 3px solid var(--lf-border);
  color: var(--lf-text-muted);
  background: var(--lf-bg-soft);
}

.rich-editor__body :deep(table) {
  border-collapse: collapse;
}

.rich-editor__body :deep(th),
.rich-editor__body :deep(td) {
  border: 1px solid var(--lf-border);
  padding: 6px 10px;
}

/* 深色主题下的基础适配（编辑区底色与描边弱化） */
html.dark .rich-editor {
  border-color: rgba(255, 255, 255, 0.14);
}

html.dark .rich-editor__body :deep(.w-e-text-container) {
  background: transparent;
}
</style>
