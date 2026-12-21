<template>
  <div class="inbound-side">
    <VisionRecognizer
      ref="recognizerRef"
      biz-type="depot"
      title="入库拍照识别"
      @success="onSuccess"
      @error="onError"
      @uploaded="(url) => emit('image-added', url)"
      @manual="emit('manual')"
    />

    <div class="is-card">
      <div class="is-card-head">
        <span class="is-card-title">本次识别记录</span>
        <span class="text-muted">{{ records.length }} 次调用</span>
      </div>
      <div v-if="!records.length" class="is-empty text-muted">
        尚未发起识别，拍照上传或点击物品照片上的识别图标即可开始
      </div>
      <ul v-else class="is-list">
        <li v-for="(record, index) in records" :key="index" class="is-row" :class="{ 'is-failed': !record.ok }">
          <el-icon class="is-row-icon" :class="record.ok ? 'is-ok' : 'is-bad'">
            <CircleCheck v-if="record.ok" />
            <CircleClose v-else />
          </el-icon>
          <span class="is-row-main">{{ record.ok ? record.label : record.error }}</span>
          <span class="is-row-meta text-muted">{{ record.meta }}</span>
        </li>
      </ul>
    </div>

    <div class="is-card">
      <div class="is-card-head">
        <span class="is-card-title">入库流程</span>
      </div>
      <ol class="is-steps">
        <li>拍照并触发 AI 识别，特征自动回填表单</li>
        <li>核对物品信息，分配保管柜格并放入实物</li>
        <li>登记拾获时间地点，提交后招领信息自动进入审核</li>
        <li>保管期满未领出将转逾期上交，招领同步下架</li>
      </ol>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { CircleCheck, CircleClose } from '@element-plus/icons-vue'
import VisionRecognizer from '@/components/vision/VisionRecognizer.vue'

const emit = defineEmits(['success', 'error', 'image-added', 'manual'])

const recognizerRef = ref(null)
const records = ref([])

const pushRecord = (ok, label, meta, error) => {
  records.value.unshift({ ok, label, meta, error })
  if (records.value.length > 5) records.value.pop()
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
.inbound-side {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.is-card {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 13px 16px;
}

.is-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.is-card-title {
  font-size: 13px;
  font-weight: 600;
}

.is-card-head .text-muted {
  font-size: 12px;
}

.is-empty {
  font-size: 12px;
  margin-top: 8px;
  line-height: 1.6;
}

.is-list {
  list-style: none;
  margin-top: 4px;
}

.is-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 0;
  min-width: 0;
}

.is-row + .is-row {
  border-top: 1px solid var(--lf-border-light);
}

.is-row-icon {
  font-size: 14px;
  flex-shrink: 0;
}

.is-row-icon.is-ok {
  color: var(--lf-primary);
}

.is-row-icon.is-bad {
  color: #b45309;
}

.is-row-main {
  font-size: 12.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.is-row.is-failed .is-row-main {
  color: #b45309;
}

.is-row-meta {
  margin-left: auto;
  font-size: 11.5px;
  flex-shrink: 0;
}

.is-steps {
  list-style: none;
  counter-reset: step;
  margin-top: 10px;
}

.is-steps li {
  position: relative;
  padding: 0 0 12px 26px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--lf-text-secondary);
}

.is-steps li:last-child {
  padding-bottom: 2px;
}

.is-steps li::before {
  counter-increment: step;
  content: counter(step);
  position: absolute;
  left: 0;
  top: 3px;
  width: 17px;
  height: 17px;
  border: 1px solid rgba(37, 99, 235, 0.3);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 10.5px;
  color: var(--lf-primary);
}

.is-steps li::after {
  content: '';
  position: absolute;
  left: 8px;
  top: 24px;
  bottom: 2px;
  width: 1px;
  background: var(--lf-border-light);
}

.is-steps li:last-child::after {
  display: none;
}
</style>
