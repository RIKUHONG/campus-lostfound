<template>
  <el-dialog
    :model-value="visible"
    :title="title"
    width="460px"
    append-to-body
    @update:model-value="(value) => emit('update:visible', value)"
    @open="reason = ''"
  >
    <div class="reason-dialog">
      <p class="reason-tip text-muted">{{ tip }}</p>
      <div v-if="presets.length" class="reason-presets">
        <button
          v-for="preset in presets"
          :key="preset"
          type="button"
          class="reason-preset"
          :class="{ 'is-active': reason === preset }"
          @click="reason = preset"
        >
          {{ preset }}
        </button>
      </div>
      <el-input
        v-model="reason"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        resize="none"
        :placeholder="placeholder"
      />
    </div>
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button :type="type" :loading="loading" :disabled="reason.trim().length < 2" @click="submit">
        {{ confirmText }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref } from 'vue'

/**
 * 驳回 / 违规下架理由对话框（必填 2-200 字，常用理由快捷填入）
 */
const props = defineProps({
  visible: { type: Boolean, default: false },
  title: { type: String, required: true },
  tip: { type: String, default: '' },
  placeholder: { type: String, default: '请填写理由（2-200 字）' },
  confirmText: { type: String, default: '确认' },
  type: { type: String, default: 'primary' },
  presets: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['update:visible', 'confirm'])

const reason = ref('')

const submit = () => {
  const value = reason.value.trim()
  if (value.length < 2) return
  emit('confirm', value)
}
</script>

<style scoped>
.reason-tip {
  font-size: 13px;
  line-height: 1.7;
  margin-bottom: 12px;
}

.reason-presets {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 10px;
}

.reason-preset {
  border: 1px solid var(--lf-border);
  background: transparent;
  border-radius: 999px;
  padding: 2px 12px;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.reason-preset:hover {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.reason-preset.is-active {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
}
</style>
