<template>
  <div class="storage-picker">
    <div v-if="!customMode" class="sp-composer">
      <el-select v-model="cabinet" placeholder="选择柜体" class="sp-select" @change="onCabinetChange">
        <el-option v-for="item in CABINETS" :key="item.value" :value="item.value" :label="item.label">
          <span class="sp-option-label">{{ item.label }}</span>
          <span class="sp-option-note">{{ item.note }}</span>
        </el-option>
      </el-select>
      <el-select
        v-model="slotNo"
        placeholder="格口"
        class="sp-slot"
        :disabled="!cabinet"
        @change="compose"
      >
        <el-option v-for="n in SLOT_COUNT" :key="n" :value="String(n).padStart(2, '0')" :label="String(n).padStart(2, '0') + ' 格'" />
      </el-select>
      <span v-if="modelValue" class="chip chip-primary sp-preview">{{ modelValue }}</span>
    </div>

    <div v-else class="sp-custom">
      <el-input
        :model-value="modelValue"
        maxlength="50"
        placeholder="如 前台保险柜 / 东门值班室二号抽屉"
        @update:model-value="emitValue"
      />
    </div>

    <div class="sp-foot">
      <el-checkbox v-model="customMode" size="small" @change="onModeSwitch">自定义位置（不在标准柜格中）</el-checkbox>
      <span v-if="!customMode" class="sp-hint text-muted">柜格由招领处统一编号，录入后请将实物放入对应格口</span>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: String, default: '' }
})

const emit = defineEmits(['update:modelValue'])

const CABINETS = [
  { value: 'A柜', label: 'A柜', note: '常规货架' },
  { value: 'B柜', label: 'B柜', note: '常规货架' },
  { value: 'C柜', label: 'C柜', note: '大件物品区' },
  { value: '证件专柜', label: '证件专柜', note: '证件卡类专用' },
  { value: '贵重物品柜', label: '贵重物品柜', note: '电子/贵重物品' }
]
const SLOT_COUNT = 12

const customMode = ref(false)
const cabinet = ref('')
const slotNo = ref('')

const emitValue = (value) => emit('update:modelValue', value)

const compose = () => {
  if (cabinet.value && slotNo.value) {
    emitValue(`${cabinet.value}-${slotNo.value}格`)
  }
}

const onCabinetChange = () => {
  // 换柜体后保留格口号，即时拼出新位置便于确认
  if (slotNo.value) compose()
}

const onModeSwitch = () => {
  emitValue('')
}

// 回填既有值（如上次录入遗留）：标准格式自动拆解到两个下拉
watch(
  () => props.modelValue,
  (value) => {
    if (customMode.value) return
    const match = value?.match(/^(A柜|B柜|C柜|证件专柜|贵重物品柜)-(\d{1,2})格$/)
    if (match) {
      cabinet.value = match[1]
      slotNo.value = match[2].padStart(2, '0')
    }
  }
)
</script>

<style scoped>
.sp-composer {
  display: flex;
  align-items: center;
  gap: 10px;
}

.sp-select {
  width: 170px;
}

.sp-slot {
  width: 110px;
}

.sp-preview {
  flex-shrink: 0;
  font-variant-numeric: tabular-nums;
}

.sp-option-note {
  float: right;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.sp-custom {
  width: 100%;
}

.sp-foot {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-top: 6px;
}

.sp-hint {
  font-size: 12px;
}

@media (max-width: 768px) {
  .sp-composer {
    flex-wrap: wrap;
  }

  .sp-select,
  .sp-slot {
    width: calc(50% - 5px);
  }
}
</style>
