<template>
  <div class="feature-chips" :class="{ 'is-disabled': disabled, 'is-empty': !chips.length }" @mousedown="focusInput">
    <span v-for="(chip, index) in chips" :key="chip + '-' + index" class="chip feature-chip">
      <span class="feature-chip-text" :title="chip">{{ chip }}</span>
      <el-icon v-if="!disabled" class="feature-chip-remove" @click.stop="removeAt(index)">
        <Close />
      </el-icon>
    </span>

    <span v-if="!disabled" class="chip-input-wrap" :class="{ 'is-focused': inputFocused }">
      <span ref="mirror" class="chip-input-mirror">{{ inputText || placeholder }}</span>
      <input
        ref="inputRef"
        v-model="inputText"
        class="chip-input"
        :placeholder="chips.length ? '' : placeholder"
        :maxlength="itemMaxLength"
        @focus="inputFocused = true"
        @blur="onBlur"
        @keydown="onKeydown"
      />
    </span>

    <span v-if="disabled && !chips.length" class="feature-chips-empty text-muted">暂无特征</span>
  </div>
</template>

<script setup>
import { ref, nextTick, computed } from 'vue'
import { ElMessage } from 'element-plus'

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  placeholder: { type: String, default: '输入特征后回车添加' },
  max: { type: Number, default: 12 },
  itemMaxLength: { type: Number, default: 20 },
  disabled: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'add', 'remove'])

const inputRef = ref(null)
const mirror = ref(null)
const inputText = ref('')
const inputFocused = ref(false)

const chips = computed(() => (Array.isArray(props.modelValue) ? props.modelValue.filter(Boolean) : []))

const focusInput = () => {
  if (props.disabled) return
  inputRef.value?.focus()
}

const commitInput = () => {
  const value = inputText.value.trim().replace(/[,，;；、]$/, '')
  if (!value) {
    inputText.value = ''
    return
  }
  addItems([value])
  inputText.value = ''
}

const onBlur = () => {
  inputFocused.value = false
  commitInput()
}

const onKeydown = (event) => {
  if (event.key === 'Enter' || event.key === ',' || event.key === '，' || event.key === ';' || event.key === '；') {
    event.preventDefault()
    commitInput()
  } else if (event.key === 'Escape') {
    inputText.value = ''
  } else if (event.key === 'Backspace' && !inputText.value && chips.value.length) {
    removeAt(chips.value.length - 1)
  }
}

const removeAt = (index) => {
  const next = [...chips.value]
  const [removed] = next.splice(index, 1)
  emit('update:modelValue', next)
  emit('remove', removed)
  nextTick(() => inputRef.value?.focus())
}

/**
 * 批量并入特征（AI 识别结果回填用），自动去重，超出上限的部分丢弃并提示
 */
const addItems = (items) => {
  const incoming = (items || [])
    .map((item) => String(item).trim().slice(0, props.itemMaxLength))
    .filter(Boolean)
  if (!incoming.length) return
  const existing = new Set(chips.value)
  const next = [...chips.value]
  let dropped = 0
  for (const item of incoming) {
    if (existing.has(item)) continue
    if (next.length >= props.max) {
      dropped++
      continue
    }
    existing.add(item)
    next.push(item)
  }
  if (dropped) {
    ElMessage.warning(`特征最多 ${props.max} 条，超出部分已忽略`)
  }
  if (next.length !== chips.value.length) {
    emit('update:modelValue', next)
    emit('add', incoming.filter((item) => !chips.value.includes(item)))
  }
}

defineExpose({ addItems, focus: () => inputRef.value?.focus() })
</script>

<style scoped>
.feature-chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  width: 100%;
  cursor: text;
}

.feature-chips.is-disabled {
  cursor: default;
}

.feature-chip {
  max-width: 100%;
  animation: chip-in 180ms ease-out;
}

.feature-chip-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.feature-chip-remove {
  font-size: 12px;
  opacity: 0.4;
  cursor: pointer;
  transition: opacity var(--lf-transition);
  flex-shrink: 0;
}

.feature-chip-remove:hover {
  opacity: 1;
  color: var(--lf-primary);
}

.chip-input-wrap {
  display: inline-flex;
  align-items: center;
  padding: 2px 10px;
  border: 1px dashed var(--lf-border);
  border-radius: 999px;
  position: relative;
  min-width: 120px;
  transition: border-color var(--lf-transition);
}

.feature-chips.is-empty .chip-input-wrap {
  min-width: 200px;
}

.chip-input-wrap.is-focused {
  border-style: solid;
  border-color: rgba(37, 99, 235, 0.45);
}

.chip-input {
  position: absolute;
  left: 10px;
  right: 10px;
  top: 0;
  bottom: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 12px;
  color: var(--lf-text);
  line-height: 1.6;
  padding: 0;
}

.chip-input::placeholder {
  color: rgba(31, 35, 41, 0.35);
}

.chip-input-mirror {
  font-size: 12px;
  line-height: 1.6;
  visibility: hidden;
  white-space: pre;
  height: 0;
  overflow: hidden;
}

.feature-chips-empty {
  font-size: 12px;
}

@keyframes chip-in {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@media (max-width: 768px) {
  .feature-chips.is-empty .chip-input-wrap {
    min-width: 100%;
  }
}
</style>
