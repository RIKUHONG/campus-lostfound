<template>
  <el-dialog
    :model-value="visible"
    title="感谢评价"
    width="460px"
    append-to-body
    :close-on-click-modal="false"
    @update:model-value="emit('update:visible', $event)"
  >
    <div class="td">
      <div class="td-item">
        <span class="td-item-title">{{ itemTitle }}</span>
        <span class="chip chip-primary">{{ directionLabel }}</span>
      </div>
      <div class="td-rate">
        <span class="td-rate-label">综合评分</span>
        <el-rate
          v-model="rating"
          size="large"
          :texts="RATE_TEXTS"
          show-text
          void-color="rgba(31, 35, 41, 0.18)"
        />
      </div>
      <div class="td-presets">
        <button
          v-for="preset in PRESETS"
          :key="preset"
          type="button"
          class="td-preset"
          :class="{ 'is-active': content === preset }"
          @click="content = preset"
        >
          {{ preset }}
        </button>
      </div>
      <el-input
        v-model="content"
        type="textarea"
        :rows="4"
        maxlength="500"
        show-word-limit
        resize="none"
        placeholder="写下这次归还中对方让你感到温暖的地方（2-500 字）"
      />
      <p class="td-note text-muted">
        每单每方向仅可评价一次，提交后对双方可见；真挚的感谢有机会被精选登上感谢墙。
      </p>
    </div>
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button
        type="primary"
        :loading="submitting"
        :disabled="content.trim().length < 2 || !rating"
        @click="submit"
      >
        送出感谢
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createThanksApi } from '@/api/thanks'
import { useUserStore } from '@/stores/user'

/**
 * 感谢评价对话框：星级 + 文本 + 常用语；归还完成后双方向各一次；
 * 感谢方向由后端按身份推导，此处仅按当前登录人展示提示
 */
const props = defineProps({
  visible: { type: Boolean, default: false },
  // ClaimDTO 行或 ClaimReviewDTO（取 id 与 foundItem.title）
  claim: { type: Object, required: true }
})

const emit = defineEmits(['update:visible', 'submitted'])

const PRESETS = ['拾金不昧，万分感谢', '物品完好归还，沟通顺畅', '核对无误、归还及时，谢谢', '感谢你和平台的帮助']
const RATE_TEXTS = ['很差', '较差', '一般', '满意', '非常满意']

const userStore = useUserStore()
const rating = ref(5)
const content = ref('')
const submitting = ref(false)

const itemTitle = computed(() => props.claim?.foundItem?.title || '该物品')
// 申请人感谢拾获方；拾获方（含招领处代管）感谢失主
const directionLabel = computed(() => {
  const applicantId = props.claim?.applicant?.userId
  const me = userStore.user?.id
  return applicantId && me && applicantId === me ? '致拾获方' : '致失主'
})

watch(() => props.visible, (open) => {
  if (open) {
    rating.value = 5
    content.value = ''
  }
})

const submit = async () => {
  const value = content.value.trim()
  if (value.length < 2) {
    ElMessage.warning('感谢内容至少 2 个字')
    return
  }
  submitting.value = true
  try {
    const res = await createThanksApi({
      claimId: props.claim.id,
      content: value,
      rating: rating.value
    })
    if (res.success) {
      ElMessage.success(res.message || '感谢已送出')
      emit('update:visible', false)
      emit('submitted')
    } else {
      ElMessage.error(res.message || '提交失败，请稍后重试')
    }
  } catch (e) {
    ElMessage.error('网络异常，请稍后重试')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.td {
  display: flex;
  flex-direction: column;
  gap: 13px;
}

.td-item {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.td-item-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.td-rate {
  display: flex;
  align-items: center;
  gap: 12px;
}

.td-rate-label {
  font-size: 13px;
  color: var(--lf-text-secondary);
}

.td-presets {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.td-preset {
  border: 1px solid var(--lf-border);
  background: transparent;
  border-radius: 999px;
  padding: 2px 12px;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.td-preset:hover {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.td-preset.is-active {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
}

.td-note {
  font-size: 12px;
  line-height: 1.7;
  margin: 0;
}

@media (max-width: 768px) {
  .td-rate {
    flex-wrap: wrap;
    gap: 6px;
  }
}
</style>
