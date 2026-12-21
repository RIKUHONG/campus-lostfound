<template>
  <el-dialog
    :model-value="visible"
    title="证件核验留痕"
    width="520px"
    append-to-body
    @update:model-value="(value) => emit('update:visible', value)"
    @open="onOpen"
  >
    <div class="cmd">
      <p class="cmd-tip text-muted">
        证件卡类认领必须现场核验。请比对申请人报称信息与卡面/档案信息后填写留痕，
        记录提交后不可修改，可在「证件核验记录」中查询。
      </p>

      <!-- 档案对照（只读，不自动填入报称值） -->
      <div v-if="applicant?.studentNo || applicant?.department" class="cmd-profile">
        <span class="cmd-profile-title">申请人档案</span>
        <span v-if="applicant.studentNo">学号/工号 <b>{{ applicant.studentNo }}</b></span>
        <span v-if="applicant.department">院系 <b>{{ applicant.department }}</b></span>
        <span class="cmd-profile-note text-muted">仅作对照参考，请以申请人现场报称为准填写下方留痕</span>
      </div>

      <el-form class="cmd-form" label-position="top" @submit.prevent>
        <el-form-item label="申请人报称学号/工号" required>
          <el-input v-model="studentNo" maxlength="30" placeholder="申请人现场报称的学号或工号" />
        </el-form-item>
        <el-form-item label="报称姓名" required>
          <el-input v-model="name" maxlength="30" placeholder="与证件/卡面姓名比对" />
        </el-form-item>
        <el-form-item label="报称信息与卡面一致性" required>
          <el-radio-group v-model="consistent">
            <el-radio-button :value="true">一致</el-radio-button>
            <el-radio-button :value="false">不一致</el-radio-button>
          </el-radio-group>
          <p v-if="consistent === false && action === 'pass'" class="cmd-warn">
            <el-icon><Warning /></el-icon>报称信息与卡面不一致时不能通过核验，请取消并将审核结论改为拒绝
          </p>
        </el-form-item>
        <el-form-item label="核验补充说明">
          <el-input
            v-model="conclusion"
            type="textarea"
            :rows="2"
            maxlength="100"
            show-word-limit
            resize="none"
            placeholder="如核验过程、辅助证件等（选填，100 字以内）"
          />
        </el-form-item>
      </el-form>
    </div>

    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button
        :type="action === 'pass' ? 'primary' : 'danger'"
        :loading="loading"
        :disabled="!formValid"
        @click="submit"
      >
        {{ action === 'pass' ? '确认一致并通过' : '确认留痕并拒绝' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref } from 'vue'
import { Warning } from '@element-plus/icons-vue'

/**
 * 证件核验留痕表单（证件卡类认领审核必经步骤）
 * 学号/工号 + 姓名 + 卡面一致性结论必填；一致才允许通过，不一致只能拒绝
 */
const props = defineProps({
  visible: { type: Boolean, default: false },
  // 申请人（staff 视角含档案 studentNo/department，仅作对照展示）
  applicant: { type: Object, default: null },
  // 触发核验的审核动作 pass / reject
  action: { type: String, default: 'pass' },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['update:visible', 'confirm'])

const studentNo = ref('')
const name = ref('')
const consistent = ref(null)
const conclusion = ref('')

const formValid = computed(() =>
  !!studentNo.value.trim() && !!name.value.trim() && consistent.value !== null
  && !(props.action === 'pass' && consistent.value === false)
)

const onOpen = () => {
  studentNo.value = ''
  name.value = ''
  consistent.value = null
  conclusion.value = ''
}

const submit = () => {
  if (!formValid.value) return
  emit('confirm', {
    studentNo: studentNo.value.trim(),
    name: name.value.trim(),
    consistent: consistent.value,
    conclusion: conclusion.value.trim() || null
  })
}
</script>

<style scoped>
.cmd-tip {
  font-size: 13px;
  line-height: 1.7;
  margin: 0 0 14px;
}

.cmd-profile {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  background: var(--lf-bg-soft);
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  padding: 9px 13px;
  margin-bottom: 14px;
}

.cmd-profile-title {
  font-weight: 600;
  color: var(--lf-text);
}

.cmd-profile b {
  color: var(--lf-text);
}

.cmd-profile-note {
  font-size: 11.5px;
  width: 100%;
}

.cmd-form :deep(.el-form-item) {
  margin-bottom: 14px;
}

.cmd-warn {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: #c0402f;
  margin: 8px 0 0;
}

@media (max-width: 768px) {
  .cmd :deep(.el-dialog) {
    width: 92vw;
  }
}
</style>
