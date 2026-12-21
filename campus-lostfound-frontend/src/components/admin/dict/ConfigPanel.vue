<template>
  <div class="config-panel">
    <div class="config-main">
      <div class="config-toolbar">
        <span class="config-toolbar__hint text-muted">
          平台运行参数，保存后即时生效（内存缓存即时刷新），无需重启服务
        </span>
        <el-button :icon="Plus" @click="openCreate">新增自定义参数</el-button>
      </div>

      <div v-loading="loading" class="config-list">
        <div v-for="row in configList" :key="row.configKey" class="config-row">
          <div class="config-row__info">
            <div class="config-row__keyline">
              <code class="config-key">{{ row.configKey }}</code>
              <span v-if="isBuiltin(row.configKey)" class="chip chip-primary">内置</span>
              <span v-else class="chip">自定义</span>
            </div>
            <p class="config-row__desc text-muted">{{ row.description || '暂无说明' }}</p>
          </div>

          <div class="config-row__editor">
            <el-input-number
              v-if="numberMeta(row.configKey)"
              v-model="row.draft"
              size="default"
              :min="numberMeta(row.configKey).min"
              :max="numberMeta(row.configKey).max"
              :step="numberMeta(row.configKey).step"
              controls-position="right"
              class="config-number"
            />
            <el-input
              v-else
              v-model="row.draft"
              placeholder="参数值"
              class="config-input"
              maxlength="200"
            />
            <span v-if="numberMeta(row.configKey)" class="config-unit text-muted">{{ numberMeta(row.configKey).unit }}</span>
            <el-button
              type="primary"
              size="default"
              :disabled="!isDirty(row)"
              :loading="savingKey === row.configKey"
              @click="saveRow(row)"
            >
              保存
            </el-button>
            <el-button
              v-if="!isBuiltin(row.configKey)"
              link
              type="danger"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </div>
        </div>
        <el-empty v-if="!loading && !configList.length" description="暂无参数" :image-size="80" />
      </div>
    </div>

    <aside class="config-side">
      <section class="side-block">
        <h4 class="side-title">参数生效说明</h4>
        <ul class="side-list text-muted">
          <li><strong>match.push.threshold</strong>：AI 匹配总分达到该阈值时，系统同时向失主与拾获者推送站内通知；调高可减少打扰，调低可提高找回率。</li>
          <li><strong>depot.overdue.days</strong>：招领处实物入库超过该天数未被认领领出，台账将自动转为「逾期上交」，对应招领信息同步下架。</li>
          <li>所有参数保存后立即生效，匹配推送与逾期计算读取的始终是最新值。</li>
        </ul>
      </section>

      <section class="side-block">
        <h4 class="side-title">当前生效值速览</h4>
        <div class="snapshot">
          <div class="snapshot-row">
            <span>匹配推送阈值</span>
            <strong>{{ snapshotOf('match.push.threshold') || '—' }}</strong>
          </div>
          <div class="snapshot-row">
            <span>实物逾期天数</span>
            <strong>{{ snapshotOf('depot.overdue.days') || '—' }}</strong>
          </div>
          <div class="snapshot-row">
            <span>参数总数</span>
            <strong>{{ configList.length }}</strong>
          </div>
        </div>
      </section>

      <section class="side-block">
        <h4 class="side-title">自定义参数约定</h4>
        <p class="side-note text-muted">
          参数键使用小写字母与点分格式（如 custom.switch.enabled），仅允许字母与数字；内置参数由系统保留，只能修改值、不可删除。
        </p>
      </section>
    </aside>

    <el-dialog v-model="dialogVisible" title="新增自定义参数" width="480px" append-to-body @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="参数键" prop="configKey">
          <el-input v-model="form.configKey" placeholder="如 custom.claim.remind.days" maxlength="50" />
        </el-form-item>
        <el-form-item label="参数值" prop="configValue">
          <el-input v-model="form.configValue" placeholder="参数初始值" maxlength="200" />
        </el-form-item>
        <el-form-item label="参数说明">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="该参数的用途与影响范围（选填）" maxlength="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  createConfigApi,
  deleteConfigApi,
  getConfigListApi,
  updateConfigApi
} from '@/api/dict'

/* 内置数值参数的输入约束（与后端校验对齐） */
const NUMBER_METAS = {
  'match.push.threshold': { min: 0, max: 100, step: 1, unit: '分' },
  'depot.overdue.days': { min: 1, max: 3650, step: 1, unit: '天' }
}

const BUILTIN_KEYS = Object.keys(NUMBER_METAS)

const loading = ref(false)
const saving = ref(false)
const savingKey = ref('')
const configList = ref([])

const numberMeta = (key) => NUMBER_METAS[key] || null
const isBuiltin = (key) => BUILTIN_KEYS.includes(key)
const isDirty = (row) => String(row.draft ?? '') !== String(row.configValue ?? '')

const snapshotOf = (key) => configList.value.find((c) => c.configKey === key)?.configValue

const fetchList = async () => {
  loading.value = true
  try {
    const res = await getConfigListApi()
    if (res.success) {
      configList.value = (res.data || []).map((row) => ({
        ...row,
        draft: numberMeta(row.configKey)
          ? Number(row.configValue)
          : row.configValue
      }))
    } else {
      ElMessage.error(res.message || '参数加载失败')
    }
  } finally {
    loading.value = false
  }
}

const saveRow = async (row) => {
  const value = String(row.draft ?? '').trim()
  if (!value) {
    ElMessage.warning('参数值不能为空')
    return
  }
  savingKey.value = row.configKey
  try {
    const res = await updateConfigApi(row.configKey, value)
    if (res.success) {
      row.configValue = value
      ElMessage.success('已保存并即时生效')
    } else {
      ElMessage.error(res.message || '保存失败')
    }
  } finally {
    savingKey.value = ''
  }
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确定删除自定义参数「${row.configKey}」吗？引用该参数的功能将回退到默认行为。`,
      '删除参数',
      { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  const res = await deleteConfigApi(row.configKey)
  if (res.success) {
    ElMessage.success('参数已删除')
    fetchList()
  } else {
    ElMessage.error(res.message || '删除失败')
  }
}

/* ---------- 新增 ---------- */
const dialogVisible = ref(false)
const formRef = ref()
const form = reactive({ configKey: '', configValue: '', description: '' })

const rules = {
  configKey: [
    { required: true, message: '请输入参数键', trigger: 'blur' },
    {
      pattern: /^[a-z][a-z0-9]*(\.[a-z][a-z0-9]*){1,3}$/,
      message: '格式如 custom.switch.enabled（2-4 段小写字母数字点分）',
      trigger: 'blur'
    }
  ],
  configValue: [{ required: true, message: '请输入参数初始值', trigger: 'blur' }]
}

const openCreate = () => {
  dialogVisible.value = true
}

const resetForm = () => {
  Object.assign(form, { configKey: '', configValue: '', description: '' })
  formRef.value?.clearValidate()
}

const submitForm = async () => {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    const res = await createConfigApi({
      configKey: form.configKey.trim(),
      configValue: form.configValue.trim(),
      description: form.description.trim() || null
    })
    if (res.success) {
      ElMessage.success('参数已创建')
      dialogVisible.value = false
      fetchList()
    } else {
      ElMessage.error(res.message || '创建失败')
    }
  } finally {
    saving.value = false
  }
}

const reload = () => fetchList()

defineExpose({ reload })

onMounted(fetchList)
</script>

<style scoped>
.config-panel {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 280px;
  gap: 20px;
  align-items: start;
}

.config-main {
  min-width: 0;
}

.config-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 6px;
}

.config-toolbar__hint {
  font-size: 13px;
}

/* 参数行：直接长在底色上，行间用低透明度分隔线 */
.config-list {
  display: flex;
  flex-direction: column;
  min-height: 200px;
}

.config-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 16px 4px;
  border-bottom: 1px solid var(--lf-border-light);
}

.config-row:last-child {
  border-bottom: none;
}

.config-row__info {
  min-width: 0;
  flex: 1;
}

.config-row__keyline {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.config-key {
  font-family: 'JetBrains Mono', Consolas, Menlo, monospace;
  font-size: 13px;
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
  border-radius: 6px;
  padding: 2px 8px;
}

.config-row__desc {
  font-size: 12.5px;
  line-height: 1.65;
  margin-top: 6px;
  max-width: 560px;
}

.config-row__editor {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.config-number {
  width: 132px;
}

.config-input {
  width: 220px;
}

.config-unit {
  font-size: 12.5px;
  width: 18px;
}

/* 侧栏 */
.config-side {
  display: flex;
  flex-direction: column;
  gap: 22px;
  padding-top: 2px;
}

.side-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
  padding-bottom: 8px;
  border-bottom: 1px solid var(--lf-border-light);
}

.side-list {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.side-list li {
  font-size: 12.5px;
  line-height: 1.7;
  padding-left: 12px;
  position: relative;
}

.side-list li::before {
  content: '';
  position: absolute;
  left: 0;
  top: 8px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: rgba(31, 35, 41, 0.24);
}

.side-list strong {
  color: var(--lf-text-secondary);
  font-weight: 600;
}

.snapshot {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.snapshot-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 0;
  font-size: 13px;
  color: var(--lf-text-secondary);
}

.snapshot-row strong {
  color: var(--lf-text);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.side-note {
  font-size: 12.5px;
  line-height: 1.7;
  margin-top: 10px;
}

@media (max-width: 992px) {
  .config-panel {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .config-toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .config-row {
    flex-direction: column;
    align-items: stretch;
    gap: 12px;
  }

  .config-row__editor {
    flex-wrap: wrap;
  }

  .config-input,
  .config-number {
    flex: 1;
    width: auto;
  }
}
</style>
