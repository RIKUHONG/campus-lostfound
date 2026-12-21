<template>
  <div class="form-preview">
    <div class="fp-head">
      <div class="fp-title">表单回填预览</div>
      <div class="fp-sub text-muted">模拟发布招领 / 寻物启事 / 台账入库表单的 AI 回填效果，修正过的字段带蓝色圆点标记</div>
    </div>

    <div v-if="recognition" class="fp-notice">
      <el-icon><MagicStick /></el-icon>
      <span>AI 已识别，信息已回填，请确认后修正</span>
      <span class="fp-notice-extra text-muted">{{ bizLabel }}场景 · 耗时 {{ (recognition.durationMs / 1000).toFixed(1) }}s</span>
    </div>

    <div class="fp-grid">
      <div class="fp-field" :class="{ 'is-touched': touched.has('category') }">
        <span class="fp-label">物品分类<span v-if="touched.has('category')" class="fp-dot" /></span>
        <el-cascader
          v-model="form.categoryId"
          :options="categoryOptions"
          :props="cascaderProps"
          placeholder="请选择分类（AI 未映射到分类时需手选）"
          clearable
          filterable
          class="fp-control"
          @change="markTouched('category')"
        />
      </div>
      <div class="fp-field" :class="{ 'is-touched': touched.has('valueRange') }">
        <span class="fp-label">价值区间<span v-if="touched.has('valueRange')" class="fp-dot" /></span>
        <el-input v-model="form.valueRange" placeholder="如 100-300 元" class="fp-control" @input="markTouched('valueRange')" />
      </div>
      <div class="fp-field" :class="{ 'is-touched': touched.has('color') }">
        <span class="fp-label">颜色<span v-if="touched.has('color')" class="fp-dot" /></span>
        <el-input v-model="form.color" placeholder="如 白色" class="fp-control" @input="markTouched('color')" />
      </div>
      <div class="fp-field" :class="{ 'is-touched': touched.has('brand') }">
        <span class="fp-label">品牌<span v-if="touched.has('brand')" class="fp-dot" /></span>
        <el-input v-model="form.brand" placeholder="如 Apple" class="fp-control" @input="markTouched('brand')" />
      </div>
      <div class="fp-field" :class="{ 'is-touched': touched.has('model') }">
        <span class="fp-label">型号<span v-if="touched.has('model')" class="fp-dot" /></span>
        <el-input v-model="form.model" placeholder="如 AirPods Pro 2" class="fp-control" @input="markTouched('model')" />
      </div>
    </div>

    <div class="fp-field fp-field-wide" :class="{ 'is-touched': touched.has('features') }">
      <span class="fp-label">物品特征<span v-if="touched.has('features')" class="fp-dot" /></span>
      <FeatureChips ref="chipsRef" v-model="form.features" placeholder="输入特征后回车添加，可删改 AI 回填项" class="fp-control" @update:model-value="markTouched('features')" />
    </div>

    <div class="fp-field fp-field-wide" :class="{ 'is-touched': touched.has('description') }">
      <span class="fp-label">详细描述<span v-if="touched.has('description')" class="fp-dot" /></span>
      <el-input
        v-model="form.description"
        type="textarea"
        :rows="3"
        placeholder="AI 识别摘要将追加到描述开头，可继续补充拾获经过、独有标记等信息"
        resize="vertical"
        class="fp-control"
        @input="markTouched('description')"
      />
    </div>

    <div class="fp-actions">
      <el-button size="small" text type="primary" @click="reset">清空回填内容</el-button>
      <span class="fp-hint text-muted">该预览仅用于组件联调，不提交数据</span>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch } from 'vue'
import FeatureChips from '@/components/common/FeatureChips.vue'
import { getCategoryTreeApi } from '@/api/dict'

const props = defineProps({
  recognition: { type: Object, default: null },
  bizType: { type: String, default: 'found' }
})

const BIZ_LABELS = { found: '发布招领', lost: '发布寻物', depot: '台账入库' }

const chipsRef = ref(null)
const categoryOptions = ref([])
const touched = reactive(new Set())
// AI 批量回填特征时不计入“用户修正”标记
let suppressTouch = false
const form = reactive({
  categoryId: null,
  color: '',
  brand: '',
  model: '',
  valueRange: '',
  features: [],
  description: ''
})

const cascaderProps = { value: 'id', label: 'name', children: 'children', emitPath: false, checkStrictly: true }
const bizLabel = computed(() => BIZ_LABELS[props.bizType] || props.bizType)

const loadCategories = async () => {
  const res = await getCategoryTreeApi()
  if (res.success) {
    categoryOptions.value = (res.data || []).map((top) => ({
      ...top,
      children: top.children?.length ? top.children : undefined
    }))
  }
}
loadCategories()

const markTouched = (key) => {
  if (suppressTouch || !props.recognition) {
    return
  }
  touched.add(key)
}

watch(
  () => props.recognition,
  (recognition) => {
    touched.clear()
    if (!recognition) {
      reset()
      return
    }
    const { result, categoryId } = recognition
    form.categoryId = categoryId ?? null
    form.color = result.color || ''
    form.brand = result.brand || ''
    form.model = result.model || ''
    form.valueRange = result.valueRange || ''
    form.features = []
    suppressTouch = true
    chipsRef.value?.addItems([...(result.styleFeatures || []), ...(result.distinctFeatures || [])])
    suppressTouch = false
    form.description = result.summary
      ? `【AI 识别摘要】${result.summary}`
      : ''
  }
)

const reset = () => {
  form.categoryId = null
  form.color = ''
  form.brand = ''
  form.model = ''
  form.valueRange = ''
  form.features = []
  form.description = ''
  touched.clear()
}

defineExpose({ reset })
</script>

<style scoped>
.form-preview {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 18px 20px 16px;
}

.fp-head {
  margin-bottom: 14px;
}

.fp-title {
  font-size: 15px;
  font-weight: 600;
}

.fp-sub {
  font-size: 12px;
  margin-top: 3px;
}

.fp-notice {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
  border-radius: var(--lf-radius);
  padding: 7px 12px;
  margin-bottom: 16px;
}

.fp-notice-extra {
  margin-left: auto;
  font-size: 12px;
}

.fp-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px 18px;
}

.fp-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.fp-field-wide {
  margin-top: 14px;
}

.fp-label {
  font-size: 13px;
  color: var(--lf-text-secondary);
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

/* 修正过 AI 回填值的字段：淡蓝小圆点标记 */
.fp-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: rgba(37, 99, 235, 0.55);
  flex-shrink: 0;
}

.fp-control {
  width: 100%;
}

.fp-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px solid var(--lf-border-light);
}

.fp-hint {
  font-size: 12px;
}

@media (max-width: 768px) {
  .form-preview {
    padding: 14px 15px;
  }

  .fp-grid {
    grid-template-columns: 1fr;
    gap: 12px;
  }
}
</style>
