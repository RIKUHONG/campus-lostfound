<template>
  <el-dialog
    v-model="visible"
    title="拍照寻物 · AI 识别"
    width="640px"
    align-center
    destroy-on-close
    :close-on-click-modal="false"
  >
    <div class="psd-body">
      <p class="psd-tip text-muted">
        {{ userStore.isLoggedIn
          ? '确认识别结果后，可携带图片与特征继续填写寻物启事'
          : '正在保存所选照片，登录后将自动继续识别，再完善寻物启事' }}
      </p>
      <VisionRecognizer
        v-if="userStore.isLoggedIn"
        ref="recognizerRef"
        biz-type="lost"
        title="丢失物品 AI 识别"
        @update:model-value="recognition = $event"
        @success="onSuccess"
      />
    </div>
    <template #footer>
      <div class="psd-footer">
        <span class="psd-footer-hint text-muted">
          {{ recognition ? '识别完成，可携带结果继续发布' : '识别失败也可直接手动填写寻物信息' }}
        </span>
        <div class="psd-footer-btns">
          <el-button v-if="!recognition" text type="primary" @click="goPublish(false)">直接手动发布</el-button>
          <el-button @click="cancel">取消</el-button>
          <el-button type="primary" :disabled="!recognition" @click="goPublish(true)">
            携带识别结果，去发布寻物启事
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, nextTick, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import VisionRecognizer from '@/components/vision/VisionRecognizer.vue'
import { useUserStore } from '@/stores/user'
import { savePhotoSeekResume, consumePhotoSeekResume, clearPhotoSeekResume } from '@/utils/photoSeekResume'

const PREFILL_KEY = 'lf:publish-prefill'

/**
 * 拍照寻物弹窗：匿名先暂存原始照片并登录，返回后驱动识别器上传 + 真实模型推理
 * 确认后把图片与识别结果写入 sessionStorage，由发布寻物页读取预填
 */
const emit = defineEmits(['published'])

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const visible = ref(false)
const recognizerRef = ref(null)
const recognition = ref(null)

const open = async (file) => {
  await clearPhotoSeekResume()
  sessionStorage.removeItem(PREFILL_KEY)
  recognition.value = null
  visible.value = true
  if (!userStore.isLoggedIn) {
    try {
      await savePhotoSeekResume(file)
      if (!visible.value) {
        await clearPhotoSeekResume()
        return
      }
      visible.value = false
      router.push({ path: '/login', query: { redirect: '/?photoSeek=resume' } })
    } catch {
      ElMessage.error('照片暂存失败，请允许浏览器存储照片后重试')
    }
    return
  }
  await nextTick()
  recognizerRef.value?.handleFile(file)
}

const cancel = () => {
  visible.value = false
  clearPhotoSeekResume()
}

onMounted(async () => {
  if (route.query.photoSeek !== 'resume' || !userStore.isLoggedIn) return
  const file = await consumePhotoSeekResume()
  const query = { ...route.query }
  delete query.photoSeek
  await router.replace({ path: route.path, query })
  if (!file) {
    ElMessage.info('所选照片已过期，请重新选择照片')
    return
  }
  recognition.value = null
  visible.value = true
  await nextTick()
  recognizerRef.value?.handleFile(file)
})

const onSuccess = (result) => {
  recognition.value = result
}

const goPublish = (withRecognition) => {
  try {
    if (withRecognition && recognition.value) {
      sessionStorage.setItem(
        PREFILL_KEY,
        JSON.stringify({ image: recognition.value.imageUrl, recognition: recognition.value })
      )
      ElMessage.success('已携带识别结果，去完善寻物启事')
    } else {
      sessionStorage.removeItem(PREFILL_KEY)
    }
  } catch {
    ElMessage.error('识别结果暂存失败，请重试')
    return
  }
  clearPhotoSeekResume()
  visible.value = false
  emit('published')
  router.push('/publish/lost')
}

defineExpose({ open })
</script>

<style scoped>
.psd-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.psd-tip {
  font-size: 12.5px;
  line-height: 1.6;
  padding: 8px 12px;
  background: var(--lf-primary-bg);
  border-radius: var(--lf-radius);
}

.psd-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.psd-footer-hint {
  font-size: 12px;
}

.psd-footer-btns {
  display: flex;
  gap: 4px;
  align-items: center;
}

@media (max-width: 768px) {
  .psd-footer {
    flex-direction: column;
    align-items: stretch;
  }

  .psd-footer-hint {
    display: none;
  }

  .psd-footer-btns {
    flex-direction: column-reverse;
    align-items: stretch;
  }
}
</style>
