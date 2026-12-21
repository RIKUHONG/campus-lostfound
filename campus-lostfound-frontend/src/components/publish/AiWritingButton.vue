<template>
  <el-popover
    v-model:visible="visible"
    placement="bottom-end"
    :width="340"
    trigger="click"
    :teleported="true"
  >
    <template #reference>
      <button type="button" class="aw-button">
        <el-icon><MagicStick /></el-icon>
        <span>AI 帮写</span>
      </button>
    </template>

    <div class="aw-pop">
      <div class="aw-pop-title">AI 帮写描述</div>
      <div class="aw-pop-sub text-muted">输入一句话要点，AI 扩写为规范物品描述后填入描述框，可继续编辑</div>
      <el-input
        v-model="brief"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        resize="none"
        placeholder="如：白色蓝牙耳机，图书馆三楼自习区丢的，昨天下午"
        class="aw-pop-input"
      />
      <div class="aw-pop-examples">
        <span class="text-muted">试试：</span>
        <span v-for="example in examples" :key="example" class="aw-example" @click="brief = example">
          {{ example }}
        </span>
      </div>
      <div class="aw-pop-actions">
        <span class="text-muted aw-pop-hint">真实调用对话模型，约需 3~10 秒</span>
        <el-button size="small" type="primary" :loading="loading" :disabled="!brief.trim()" @click="generate">
          生成描述
        </el-button>
      </div>
    </div>
  </el-popover>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick } from '@element-plus/icons-vue'
import { aiDescribeApi } from '@/api/ai'

const props = defineProps({
  type: { type: String, default: 'found' }
})

const emit = defineEmits(['applied'])

const visible = ref(false)
const brief = ref('')
const loading = ref(false)

const examples =
  props.type === 'lost'
    ? ['黑色长柄雨伞，食堂门口忘拿了', 'AirPods 耳机充电盒，操场看台丢失']
    : ['白色无线耳机一副，自习室捡到', '一串钥匙挂小熊挂件，教学楼走廊拾获']

const generate = async () => {
  const text = brief.value.trim()
  if (!text) return
  loading.value = true
  try {
    const res = await aiDescribeApi({ type: props.type, brief: text })
    if (!res.success || !res.data?.description) {
      ElMessage.error(res.message || 'AI 帮写暂不可用，请手动填写描述')
      return
    }
    emit('applied', res.data.description)
    visible.value = false
    brief.value = ''
    ElMessage.success('已生成描述并填入，可继续编辑')
  } catch {
    ElMessage.error('AI 帮写暂不可用，请手动填写描述')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.aw-button {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 26px;
  padding: 0 11px;
  border: 1px solid rgba(37, 99, 235, 0.35);
  border-radius: 999px;
  background: transparent;
  color: var(--lf-primary);
  font-size: 12px;
  cursor: pointer;
  transition: background-color var(--lf-transition), border-color var(--lf-transition);
}

.aw-button:hover {
  background: var(--lf-primary-bg);
}

.aw-button .el-icon {
  font-size: 13px;
}

.aw-pop-title {
  font-size: 13px;
  font-weight: 600;
}

.aw-pop-sub {
  font-size: 12px;
  margin-top: 3px;
  line-height: 1.6;
}

.aw-pop-input {
  margin-top: 10px;
}

.aw-pop-examples {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  font-size: 12px;
}

.aw-example {
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  padding: 1px 9px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: border-color var(--lf-transition), color var(--lf-transition);
}

.aw-example:hover {
  border-color: rgba(37, 99, 235, 0.4);
  color: var(--lf-primary);
}

.aw-pop-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 12px;
}

.aw-pop-hint {
  font-size: 11px;
}
</style>
