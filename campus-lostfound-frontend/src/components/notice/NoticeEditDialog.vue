<template>
  <el-dialog
    v-model="visible"
    :title="dialogTitle"
    width="860px"
    top="5vh"
    destroy-on-close
    :close-on-click-modal="false"
    append-to-body
  >
    <div v-loading="loadingDetail" class="ned-body">
      <el-form label-position="top" class="ned-form" @submit.prevent>
        <el-form-item label="标题" required>
          <el-input
            v-model="form.title"
            :maxlength="100"
            show-word-limit
            clearable
            :placeholder="scope === 'staff' ? '例：本周六失物招领处暂停线下认领的通知' : '例：关于证件卡类物品集中招领的公告'"
          />
        </el-form-item>

        <div class="ned-meta">
          <div v-if="scope === 'admin'" class="ned-meta__item">
            <span class="ned-meta__label">类型</span>
            <el-radio-group v-model="form.type">
              <el-radio-button value="platform">平台公告</el-radio-button>
              <el-radio-button value="staff">招领处通知</el-radio-button>
            </el-radio-group>
          </div>
          <div v-else class="ned-meta__item">
            <span class="ned-meta__label">类型</span>
            <span class="chip">招领处通知</span>
          </div>

          <div class="ned-meta__item">
            <span class="ned-meta__label">置顶展示</span>
            <el-switch v-model="form.isTop" :active-value="1" :inactive-value="0" />
            <span class="text-muted ned-meta__hint">置顶后优先展示在首页公告条与列表最前</span>
          </div>

          <div class="ned-meta__item">
            <span class="ned-meta__label">当前状态</span>
            <span class="lf-status" :class="isOnline ? 'tone-open' : 'tone-closed'">
              {{ isOnline ? '已上线' : '未上线' }}
            </span>
          </div>
        </div>

        <el-form-item label="正文（支持加粗、图片、列表等富文本）" required>
          <RichEditor ref="editorRef" v-model="form.content" placeholder="请输入公告正文…" />
        </el-form-item>
      </el-form>

      <p v-if="isOnline" class="ned-tip text-muted">公告当前处于上线状态，保存后前台内容即时更新。</p>
      <p v-else class="ned-tip text-muted">
        保存为草稿不会推送；执行「保存并上线」后将向全体启用账号发送公告站内信，在线用户实时收到。
      </p>
    </div>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="saving === 'draft'" @click="submit(false)">
        {{ form.id ? '保存修改' : '保存草稿' }}
      </el-button>
      <el-button v-if="!isOnline" type="primary" :loading="saving === 'publish'" @click="submit(true)">
        保存并上线
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import RichEditor from '@/components/notice/RichEditor.vue'
import { adminNoticeApi, staffNoticeApi } from '@/api/notice'

/**
 * 公告/招领处通知共用编辑弹窗：
 * scope=admin 可选择 platform/staff 类型；scope=staff 固定发布招领处通知；
 * 新建/下线状态可直接「保存并上线」触发全站推送，上线状态保存即生效
 */
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  scope: { type: String, default: 'admin' },
  /** 编辑时传入列表行（含 id/status），null 表示新建 */
  notice: { type: Object, default: null }
})

const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

const api = computed(() => (props.scope === 'staff' ? staffNoticeApi : adminNoticeApi))
const noun = computed(() => (props.scope === 'staff' ? '通知' : '公告'))

const dialogTitle = computed(() => {
  if (!props.notice) return `新建${noun.value}`
  return props.scope === 'staff' ? '编辑招领处通知' : '编辑公告'
})

const editorRef = ref()
const loadingDetail = ref(false)
const saving = ref('')
const form = reactive({
  id: null,
  title: '',
  content: '',
  type: 'platform',
  isTop: 0,
  status: 0
})

const isOnline = computed(() => form.status === 1)

const resetForm = () => {
  form.id = null
  form.title = ''
  form.content = '<p><br></p>'
  form.type = props.scope === 'staff' ? 'staff' : 'platform'
  form.isTop = 0
  form.status = 0
}

watch(
  () => props.modelValue,
  async (open) => {
    if (!open) return
    if (props.notice?.id) {
      loadingDetail.value = true
      try {
        const res = await api.value.detail(props.notice.id)
        if (res.success && res.data) {
          form.id = res.data.id
          form.title = res.data.title || ''
          form.content = res.data.content || '<p><br></p>'
          form.type = res.data.type || 'platform'
          form.isTop = res.data.top ? 1 : 0
          form.status = res.data.status ?? 0
        } else {
          ElMessage.error(res.message || `${noun.value}内容加载失败`)
          visible.value = false
        }
      } finally {
        loadingDetail.value = false
      }
    } else {
      resetForm()
    }
  }
)

const submit = async (publish) => {
  const title = form.title.trim()
  if (!title) {
    ElMessage.warning('请输入标题')
    return
  }
  const text = (editorRef.value?.getText() || '').replace(/\u00a0/g, ' ').trim()
  if (!text) {
    ElMessage.warning('正文不能为空，请输入公告内容')
    return
  }

  saving.value = publish ? 'publish' : 'draft'
  try {
    const payload = {
      title,
      content: form.content,
      isTop: form.isTop,
      publish
    }
    if (props.scope === 'admin') payload.type = form.type
    const res = form.id ? await api.value.update(form.id, payload) : await api.value.create(payload)
    if (res.success) {
      ElMessage.success(publish ? `${noun.value}已上线并推送全站通知` : form.id ? `${noun.value}已保存` : `${noun.value}草稿已保存`)
      visible.value = false
      emit('saved')
    } else {
      ElMessage.error(res.message || '保存失败，请重试')
    }
  } finally {
    saving.value = ''
  }
}
</script>

<style scoped>
.ned-body {
  min-height: 240px;
}

.ned-form :deep(.el-form-item) {
  margin-bottom: 14px;
}

.ned-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px 28px;
  padding: 12px 14px;
  margin-bottom: 14px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  background: var(--lf-bg-soft);
}

.ned-meta__item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.ned-meta__label {
  font-size: 13px;
  color: var(--lf-text-secondary);
}

.ned-meta__hint {
  font-size: 12px;
}

.ned-tip {
  font-size: 12.5px;
  margin-top: 2px;
}

@media (max-width: 768px) {
  .ned-meta {
    gap: 10px 18px;
  }

  .ned-meta__hint {
    display: none;
  }
}
</style>
