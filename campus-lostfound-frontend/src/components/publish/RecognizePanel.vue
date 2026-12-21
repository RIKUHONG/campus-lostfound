<template>
  <div class="recognize-panel">
    <VisionRecognizer
      ref="recognizerRef"
      :biz-type="type"
      :title="typeLabel + ' · 物品照片 AI 识别'"
      @success="onSuccess"
      @error="onError"
      @uploaded="(url) => emit('image-added', url)"
      @manual="emit('manual')"
    />

    <div class="rp-records">
      <div class="rp-records-head">
        <span class="rp-records-title">本次识别记录</span>
        <span class="text-muted">{{ records.length }} 次调用</span>
      </div>
      <div v-if="!records.length" class="rp-records-empty text-muted">
        尚未发起识别，上传照片或在物品照片上点击识别图标即可开始
      </div>
      <ul v-else class="rp-list">
        <li v-for="(record, index) in records" :key="index" class="rp-row" :class="{ 'is-failed': !record.ok }">
          <el-icon class="rp-row-icon" :class="record.ok ? 'is-ok' : 'is-bad'">
            <CircleCheck v-if="record.ok" />
            <CircleClose v-else />
          </el-icon>
          <span class="rp-row-main">{{ record.ok ? record.label : record.error }}</span>
          <span class="rp-row-meta text-muted">{{ record.meta }}</span>
        </li>
      </ul>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { CircleCheck, CircleClose } from '@element-plus/icons-vue'
import VisionRecognizer from '@/components/vision/VisionRecognizer.vue'

const props = defineProps({
  type: { type: String, default: 'found' },
  label: { type: String, default: '' }
})

const emit = defineEmits(['success', 'error', 'image-added', 'manual'])

const recognizerRef = ref(null)
const records = ref([])

const typeLabel = props.label || (props.type === 'lost' ? '发布寻物' : '发布招领')

const pushRecord = (ok, label, meta, error) => {
  records.value.unshift({ ok, label, meta, error })
  if (records.value.length > 6) {
    records.value.pop()
  }
}

const onSuccess = (recognition) => {
  pushRecord(
    true,
    recognition.result?.categoryName || '未识别到分类',
    `${recognition.categoryId ? '已映射分类' : '需手选分类'} · ${(recognition.durationMs / 1000).toFixed(1)}s`
  )
  emit('success', recognition)
}

const onError = (message) => {
  pushRecord(false, '', '识别失败', String(message || '识别失败').slice(0, 40))
  emit('error', message)
}

const recognize = (url) => recognizerRef.value?.recognize(url)

defineExpose({ recognize })
</script>

<style scoped>
.recognize-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.rp-records {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 13px 16px;
}

.rp-records-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.rp-records-title {
  font-size: 13px;
  font-weight: 600;
}

.rp-records-head .text-muted {
  font-size: 12px;
}

.rp-records-empty {
  font-size: 12px;
  margin-top: 8px;
  line-height: 1.6;
}

.rp-list {
  list-style: none;
  margin-top: 4px;
}

.rp-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 0;
  min-width: 0;
}

.rp-row + .rp-row {
  border-top: 1px solid var(--lf-border-light);
}

.rp-row-icon {
  font-size: 14px;
  flex-shrink: 0;
}

.rp-row-icon.is-ok {
  color: var(--lf-primary);
}

.rp-row-icon.is-bad {
  color: #b45309;
}

.rp-row-main {
  font-size: 12.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rp-row.is-failed .rp-row-main {
  color: #b45309;
}

.rp-row-meta {
  margin-left: auto;
  font-size: 11.5px;
  flex-shrink: 0;
}
</style>
