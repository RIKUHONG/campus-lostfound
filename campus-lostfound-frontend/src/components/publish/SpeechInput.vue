<template>
  <div v-if="speech.supported" class="speech-input">
    <el-tooltip :content="tooltip" placement="top" :show-after="300">
      <button
        type="button"
        class="si-button"
        :class="'is-' + speech.status.value"
        @click="toggle"
      >
        <span v-if="speech.status.value === 'recording'" class="si-pulse" />
        <el-icon v-else-if="speech.status.value === 'recognizing'" class="is-loading"><Loading /></el-icon>
        <el-icon v-else-if="speech.status.value === 'done'"><CircleCheck /></el-icon>
        <el-icon v-else><Microphone /></el-icon>
        <span class="si-text">{{ STATE_TEXT[speech.status.value] || '语音输入' }}</span>
      </button>
    </el-tooltip>
  </div>
</template>

<script setup>
import { computed, watch, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { Microphone, Loading, CircleCheck } from '@element-plus/icons-vue'
import { useSpeechRecognition } from '@/composables/useSpeechRecognition'

const emit = defineEmits(['segment', 'interim'])

const STATE_TEXT = {
  idle: '语音输入',
  recording: '录音中 · 点击结束',
  recognizing: '识别中',
  done: '已转写'
}

const speech = useSpeechRecognition({
  onFinal: (text) => emit('segment', text),
  onInterim: (text) => emit('interim', text)
})

const tooltip = computed(() =>
  speech.status.value === 'recording'
    ? '对着麦克风描述物品，转写内容将实时追加到描述框'
    : '使用浏览器语音识别转写物品描述（Chrome / Edge 支持）'
)

const toggle = () => {
  if (speech.status.value === 'recording') {
    speech.stop()
  } else {
    speech.start()
  }
}

watch(
  () => speech.errorMessage.value,
  (message) => {
    if (message) {
      ElMessage.error(message)
    }
  }
)

// “完成”态短暂停留后回到待启动，便于再次录音
let resetTimer = null
watch(
  () => speech.status.value,
  (status) => {
    if (status === 'done') {
      resetTimer = setTimeout(() => {
        if (speech.status.value === 'done') {
          speech.reset()
        }
      }, 1800)
    }
  }
)

onBeforeUnmount(() => {
  clearTimeout(resetTimer)
  speech.reset()
})
</script>

<style scoped>
.si-button {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 26px;
  padding: 0 11px;
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  background: transparent;
  color: var(--lf-text-secondary);
  font-size: 12px;
  cursor: pointer;
  transition: border-color var(--lf-transition), color var(--lf-transition), background-color var(--lf-transition);
}

.si-button:hover {
  border-color: rgba(37, 99, 235, 0.4);
  color: var(--lf-primary);
}

.si-button.is-recording {
  border-color: rgba(37, 99, 235, 0.5);
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
}

.si-button.is-done {
  border-color: rgba(37, 99, 235, 0.35);
  color: var(--lf-primary);
}

.si-button .el-icon {
  font-size: 13px;
}

.si-pulse {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--lf-primary);
  animation: si-pulse 1.2s ease-in-out infinite;
}

@keyframes si-pulse {
  0%,
  100% {
    opacity: 1;
    box-shadow: 0 0 0 0 rgba(37, 99, 235, 0.35);
  }
  50% {
    opacity: 0.55;
    box-shadow: 0 0 0 4px rgba(37, 99, 235, 0);
  }
}
</style>
