<template>
  <el-dialog
    :model-value="visible"
    title="申请认领"
    width="580px"
    top="8vh"
    append-to-body
    class="claim-apply-dialog"
    @update:model-value="(value) => emit('update:visible', value)"
    @open="onOpen"
  >
    <!-- 提交成功态：单号回执 + 后续引导 -->
    <div v-if="result" class="ca-result">
      <el-icon class="ca-result-icon"><CircleCheck /></el-icon>
      <p class="ca-result-title">申请已提交，等待核验</p>
      <p class="ca-result-desc text-muted">
        认领单号 <b class="ca-result-no">{{ result.claimNo }}</b>
        <span class="ca-result-status">当前状态：{{ result.statusLabel }}</span>
      </p>
      <div v-if="result.sensitiveTip" class="ca-sensitive is-plain">
        <el-icon><Warning /></el-icon>{{ result.sensitiveTip }}
      </div>
      <p class="ca-result-note text-muted">
        审核结果将通过站内消息推送；通过后请在认领中心与拾获方完成归还双确认。
      </p>
      <div class="ca-result-actions">
        <el-button @click="close">关闭</el-button>
        <el-button type="primary" :icon="Stamp" @click="goClaimCenter">查看认领中心</el-button>
      </div>
    </div>

    <template v-else>
      <!-- 物品摘要行（脱敏标题 + 分类） -->
      <div class="ca-target">
        <span class="ca-target-label">认领物品</span>
        <span class="ca-target-title">{{ found?.title || '—' }}</span>
        <span v-if="found?.categoryName" class="chip">{{ found.categoryName }}</span>
        <span v-if="found?.sensitive" class="chip">证件卡类</span>
      </div>

      <div v-if="found?.sensitive" class="ca-sensitive">
        <el-icon><Warning /></el-icon>
        证件类需到失物招领处人工核验认领：线上提交申请后，请携带本人有效证件到失物招领处核对卡面信息后领取。
      </div>

      <el-form class="ca-form" label-position="top" @submit.prevent>
        <el-form-item required>
          <template #label>
            <span class="ca-label">物品独有特征描述</span>
            <span class="ca-label-sub text-muted">仅失主本人知晓的细节，用于拾获方核验身份</span>
          </template>
          <el-input
            v-model="featureDesc"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            resize="none"
            :placeholder="featurePlaceholder"
          />
          <div class="ca-examples">
            <span class="ca-examples-label">参考写法</span>
            <span class="ca-example">钥匙串上挂了一个蓝色小熊挂件，熊耳朵有磨损</span>
            <span class="ca-example">课本内夹着一张写有姓名的高数笔记，第 52 页有折角</span>
          </div>
          <p v-if="descError" class="ca-error">{{ descError }}</p>
        </el-form-item>

        <el-form-item>
          <template #label>
            <span class="ca-label">关联我的寻物启事</span>
            <span class="ca-label-sub text-muted">从匹配报告发起时可自动携带，选填</span>
          </template>
          <el-select
            v-model="lostItemId"
            placeholder="不关联"
            clearable
            filterable
            :loading="lostLoading"
            style="width: 100%"
          >
            <el-option
              v-for="lost in lostOptions"
              :key="lost.id"
              :value="lost.id"
              :label="lost.title"
            >
              <div class="ca-lost-option">
                <span class="ca-lost-title">{{ lost.title }}</span>
                <span class="ca-lost-time text-muted">{{ shortTime(lost.lostTime) }} 丢失</span>
              </div>
            </el-option>
          </el-select>
          <p v-if="!lostLoading && !lostOptions.length" class="ca-lost-empty text-muted">
            你暂无寻找中的寻物启事，可不关联直接提交
          </p>
        </el-form-item>
      </el-form>

      <p class="ca-privacy text-muted">
        线下联系方式已隐藏；描述通过核验后，双方在认领中心约定归还并完成双确认。
      </p>
    </template>

    <template v-if="!result" #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">提交认领申请</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { CircleCheck, Stamp, Warning } from '@element-plus/icons-vue'
import { createClaimApi } from '@/api/claim'
import { getLostMineApi } from '@/api/lost'
import { useUserStore } from '@/stores/user'

/**
 * 详情页"申请认领"对话框：独有特征描述必填（前端 10-500 字 + 后端 400 双侧校验）、
 * 证件卡类提示、关联我的寻物启事可选；自认领由详情页按钮与后端共同拦截
 */
const props = defineProps({
  visible: { type: Boolean, default: false },
  // 招领详情 DTO（含 title/categoryName/sensitive/id）
  found: { type: Object, default: null },
  // 从匹配报告发起时携带的寻物启事 ID（自动预选）
  presetLostId: { type: [Number, String], default: null }
})

const emit = defineEmits(['update:visible', 'submitted'])

const router = useRouter()
const userStore = useUserStore()

const FEATURE_MIN = 10
const featurePlaceholder = '请描述仅你本人知晓的物品细节，如挂饰、磨损位置、刻字、夹层物品、配件数量等（10-500 字）'

const featureDesc = ref('')
const descError = ref('')
const lostItemId = ref(null)
const lostOptions = ref([])
const lostLoading = ref(false)
const submitting = ref(false)
const result = ref(null)

const shortTime = (value) => (value ? String(value).replace('T', ' ').slice(5, 16) : '—')

const onOpen = () => {
  featureDesc.value = ''
  descError.value = ''
  result.value = null
  lostItemId.value = props.presetLostId ? Number(props.presetLostId) : null
  loadLostOptions()
}

// 寻找中的寻物启事才可关联（后端同口径校验）
const loadLostOptions = async () => {
  if (!userStore.isLoggedIn) return
  lostLoading.value = true
  try {
    const res = await getLostMineApi({ status: 1, pageNum: 1, pageSize: 50 })
    if (res.success) {
      lostOptions.value = res.data?.records || []
      // 预选的寻物不在列表中（已找到/已关闭）则放弃预选，避免后端 400
      if (lostItemId.value && !lostOptions.value.some((lost) => lost.id === lostItemId.value)) {
        lostItemId.value = null
      }
    }
  } finally {
    lostLoading.value = false
  }
}

const submit = async () => {
  const desc = featureDesc.value.trim()
  if (desc.length < FEATURE_MIN) {
    descError.value = `请至少描述 ${FEATURE_MIN} 字，具体说明仅失主知晓的细节，防止冒领`
    return
  }
  descError.value = ''
  submitting.value = true
  try {
    const res = await createClaimApi({
      foundItemId: props.found?.id,
      lostItemId: lostItemId.value || null,
      featureDesc: desc
    })
    if (res.success) {
      result.value = res.data
      emit('submitted', res.data)
    } else {
      ElMessage.error(res.message || '提交失败，请稍后重试')
    }
  } catch (e) {
    // 拦截器已提示具体原因（自认领 / 重复申请 / 状态不可认领等）
  } finally {
    submitting.value = false
  }
}

const close = () => emit('update:visible', false)

const goClaimCenter = () => {
  close()
  router.push('/claim')
}
</script>

<style scoped>
.ca-target {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 10px 14px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  background: var(--lf-bg-soft);
  margin-bottom: 14px;
}

.ca-target-label {
  font-size: 12px;
  color: var(--lf-text-muted);
}

.ca-target-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--lf-text);
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 320px;
}

.ca-sensitive {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  font-size: 12.5px;
  line-height: 1.7;
  color: #b45309;
  background: rgba(180, 83, 9, 0.05);
  border: 1px solid rgba(180, 83, 9, 0.2);
  border-radius: var(--lf-radius);
  padding: 9px 13px;
  margin-bottom: 14px;
}

.ca-sensitive.is-plain {
  margin: 0 0 14px;
}

.ca-sensitive .el-icon {
  font-size: 14px;
  flex-shrink: 0;
  margin-top: 3px;
}

.ca-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.ca-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.ca-label-sub {
  margin-left: 8px;
  font-size: 12px;
  font-weight: 400;
}

.ca-examples {
  display: flex;
  align-items: baseline;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 8px;
}

.ca-examples-label {
  font-size: 12px;
  color: var(--lf-text-muted);
}

.ca-example {
  font-size: 12px;
  color: var(--lf-text-secondary);
  padding: 1px 9px;
  border: 1px solid var(--lf-border-light);
  border-radius: 999px;
}

.ca-error {
  font-size: 12px;
  color: #c0402f;
  margin: 6px 0 0;
}

.ca-lost-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.ca-lost-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ca-lost-time {
  font-size: 12px;
  flex-shrink: 0;
}

.ca-lost-empty {
  font-size: 12px;
  margin: 6px 0 0;
}

.ca-privacy {
  font-size: 12px;
  line-height: 1.7;
  margin: 4px 0 0;
}

/* 成功回执 */
.ca-result {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 18px 10px 8px;
}

.ca-result-icon {
  font-size: 44px;
  color: #2f7d51;
}

.ca-result-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 12px 0 6px;
}

.ca-result-desc {
  font-size: 13px;
  margin: 0 0 14px;
}

.ca-result-no {
  color: var(--lf-primary);
  font-family: 'SF Mono', Consolas, monospace;
  letter-spacing: 0.4px;
}

.ca-result-status {
  margin-left: 12px;
}

.ca-result .ca-sensitive {
  text-align: left;
  width: 100%;
  box-sizing: border-box;
}

.ca-result-note {
  font-size: 12px;
  line-height: 1.7;
  margin: 0 0 16px;
}

.ca-result-actions {
  display: flex;
  gap: 10px;
}

@media (max-width: 768px) {
  .claim-apply-dialog :deep(.el-dialog) {
    width: 92vw;
  }

  .ca-target-title {
    max-width: 180px;
  }
}
</style>
