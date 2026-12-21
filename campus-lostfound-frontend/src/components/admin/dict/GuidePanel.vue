<template>
  <div class="guide-panel">
    <div class="guide-main">
      <div class="guide-toolbar">
        <div class="guide-toolbar__filters">
          <el-select v-model="category" class="guide-select" placeholder="全部分类" clearable @change="reload">
            <el-option v-for="(label, key) in CATEGORY_LABELS" :key="key" :label="label" :value="key" />
          </el-select>
          <el-select v-model="status" class="guide-select guide-select--sm" placeholder="全部状态" clearable @change="reload">
            <el-option label="上线" :value="1" />
            <el-option label="下线" :value="0" />
          </el-select>
          <el-input
            v-model="keyword"
            class="guide-keyword"
            placeholder="搜索问题或答案"
            clearable
            :prefix-icon="Search"
            @keyup.enter="reload"
            @clear="reload"
          />
        </div>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增指南</el-button>
      </div>

      <div v-loading="loading" class="guide-groups">
        <template v-for="group in grouped" :key="group.key">
          <section class="guide-group">
            <header class="guide-group__head">
              <span class="guide-group__name">{{ group.label }}</span>
              <span class="text-muted">{{ group.rows.length }} 条</span>
            </header>

            <div v-for="(row, index) in group.rows" :key="row.id" class="guide-row">
              <div class="guide-row__info">
                <div class="guide-row__qline">
                  <span class="guide-row__q">{{ row.question }}</span>
                  <span class="lf-status" :class="row.status === 1 ? 'tone-open' : 'tone-closed'">
                    {{ row.status === 1 ? '上线' : '下线' }}
                  </span>
                </div>
                <p class="guide-row__answer text-muted">{{ plainBrief(row.answer) }}</p>
              </div>

              <div class="guide-row__ops">
                <span class="text-muted guide-row__time">{{ shortDate(row.updateTime || row.createTime) }}</span>
                <div class="guide-row__btns">
                  <el-button :icon="Top" text :disabled="index === 0" @click="move(row, 'up')" />
                  <el-button :icon="Bottom" text :disabled="index === group.rows.length - 1" @click="move(row, 'down')" />
                  <el-button text @click="toggleStatus(row)">{{ row.status === 1 ? '下线' : '上线' }}</el-button>
                  <el-button text :icon="EditPen" @click="openEdit(row)">编辑</el-button>
                  <el-button text type="danger" :icon="Delete" @click="remove(row)" />
                </div>
              </div>
            </div>
          </section>
        </template>

        <el-empty v-if="!loading && !rows.length" description="暂无指南条目，新增后前台即刻可见" :image-size="80" />
      </div>
    </div>

    <aside class="guide-side">
      <section class="side-block">
        <h4 class="side-title">维护说明</h4>
        <ul class="side-list text-muted">
          <li>新增/上线即刻同步前台 <router-link to="/guide" target="_blank">办事指南页</router-link> 与 寻物智能体检索语料</li>
          <li>排序为分类内生效：上移/下移与相邻条目交换，编辑时也可直接指定排序号（越小越靠前，留空排到末尾）</li>
          <li>答案支持换行分段，以「- 」开头的行前台渲染为要点列表；无需富文本排版</li>
          <li>下线条目保留数据但前台与助手检索即刻不可见，可随时恢复</li>
        </ul>
      </section>

      <section class="side-block">
        <h4 class="side-title">当前速览</h4>
        <div class="snapshot">
          <div class="snapshot-row">
            <span>条目总数</span>
            <strong>{{ rows.length }}</strong>
          </div>
          <div class="snapshot-row">
            <span>上线中</span>
            <strong>{{ onlineCount }}</strong>
          </div>
          <div class="snapshot-row">
            <span>覆盖分类</span>
            <strong>{{ grouped.length }} / 6</strong>
          </div>
        </div>
      </section>
    </aside>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑指南' : '新增指南'" width="560px" append-to-body @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="dialog-grid">
          <el-form-item label="分类" prop="category">
            <el-select v-model="form.category" placeholder="选择问题分类">
              <el-option v-for="(label, key) in CATEGORY_LABELS" :key="key" :label="label" :value="key" />
            </el-select>
          </el-form-item>
          <el-form-item label="排序号" prop="sortOrder">
            <el-input-number v-model="form.sortOrder" :min="0" :max="9990" :step="10" controls-position="right" placeholder="留空排到末尾" />
          </el-form-item>
        </div>
        <el-form-item label="问题" prop="question">
          <el-input v-model="form.question" maxlength="200" show-word-limit placeholder="如：校园卡丢了该怎么认领" />
        </el-form-item>
        <el-form-item label="答案" prop="answer">
          <el-input
            v-model="form.answer"
            type="textarea"
            :rows="6"
            maxlength="10000"
            show-word-limit
            resize="vertical"
            placeholder="支持换行分段；以「- 」开头的行将渲染为要点列表"
          />
        </el-form-item>
        <el-form-item label="发布状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="上线" inactive-text="下线" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">
          {{ editingId ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import DOMPurify from 'dompurify'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Bottom, Delete, EditPen, Plus, Search, Top } from '@element-plus/icons-vue'
import {
  createGuideApi,
  deleteGuideApi,
  getAdminGuideListApi,
  moveGuideApi,
  setGuideStatusApi,
  updateGuideApi
} from '@/api/guide'

/**
 * 管理端办事指南维护：分类分组列表 + 排序/上下线/删除 + 新增编辑弹窗
 * 与前台 /guide 共用一张 guide 表，保存后前台即刻可见
 */
const CATEGORY_LABELS = {
  publish: '发布信息',
  claim: '认领流程',
  credential: '证件类',
  overdue: '逾期处理',
  material: '认领材料',
  other: '其他'
}
const CATEGORY_ORDER = Object.keys(CATEGORY_LABELS)

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const category = ref('')
const status = ref(null)
const keyword = ref('')

const grouped = computed(() => {
  const byKey = new Map(CATEGORY_ORDER.map((key) => [key, { key, label: CATEGORY_LABELS[key], rows: [] }]))
  for (const row of rows.value) {
    (byKey.get(row.category) || byKey.get('other')).rows.push(row)
  }
  return CATEGORY_ORDER
    .map((key) => byKey.get(key))
    .filter((group) => group.rows.length)
})

const onlineCount = computed(() => rows.value.filter((row) => row.status === 1).length)

const plainBrief = (answer) => {
  const text = DOMPurify.sanitize(String(answer || ''), { ALLOWED_TAGS: [] }).replace(/\s+/g, ' ').trim()
  return text.length > 80 ? text.slice(0, 80) + '…' : text
}

const shortDate = (value) => (value ? String(value).replace('T', ' ').slice(0, 10) : '')

const fetchList = async () => {
  loading.value = true
  try {
    const res = await getAdminGuideListApi({
      category: category.value || undefined,
      status: status.value ?? undefined,
      keyword: keyword.value.trim() || undefined
    })
    if (res.success) {
      rows.value = res.data || []
    } else {
      ElMessage.error(res.message || '指南加载失败')
    }
  } finally {
    loading.value = false
  }
}

const reload = () => fetchList()

const move = async (row, direction) => {
  const res = await moveGuideApi(row.id, direction)
  if (res.success) {
    fetchList()
  } else {
    ElMessage.error(res.message || '排序失败')
  }
}

const toggleStatus = async (row) => {
  const next = row.status === 1 ? 0 : 1
  const res = await setGuideStatusApi(row.id, next)
  if (res.success) {
    row.status = next
    ElMessage.success(next === 1 ? '已上线，前台即刻可见' : '已下线，前台即刻隐藏')
  } else {
    ElMessage.error(res.message || '操作失败')
  }
}

const remove = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确定删除「${row.question}」吗？前台与 寻物智能体检索将即刻不可见。`,
      '删除指南',
      { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  const res = await deleteGuideApi(row.id)
  if (res.success) {
    ElMessage.success('已删除')
    fetchList()
  } else {
    ElMessage.error(res.message || '删除失败')
  }
}

/* ---------- 新增 / 编辑 ---------- */

const dialogVisible = ref(false)
const formRef = ref()
const editingId = ref(null)
const form = reactive({ category: '', question: '', answer: '', sortOrder: undefined, status: 1 })

const rules = {
  category: [{ required: true, message: '请选择分类', trigger: 'change' }],
  question: [
    { required: true, message: '请填写问题', trigger: 'blur' },
    { max: 200, message: '问题不超过 200 字', trigger: 'blur' }
  ],
  answer: [{ required: true, message: '请填写答案', trigger: 'blur' }]
}

const openCreate = () => {
  editingId.value = null
  if (category.value) form.category = category.value
  dialogVisible.value = true
}

const openEdit = (row) => {
  editingId.value = row.id
  Object.assign(form, {
    category: row.category,
    question: row.question,
    answer: row.answer,
    sortOrder: row.sortOrder,
    status: row.status
  })
  dialogVisible.value = true
}

const resetForm = () => {
  Object.assign(form, { category: '', question: '', answer: '', sortOrder: undefined, status: 1 })
  editingId.value = null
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
    const payload = {
      category: form.category,
      question: form.question.trim(),
      answer: form.answer.trim(),
      sortOrder: form.sortOrder ?? null,
      status: form.status
    }
    const res = editingId.value
      ? await updateGuideApi(editingId.value, payload)
      : await createGuideApi(payload)
    if (res.success) {
      ElMessage.success(editingId.value ? '已保存' : '已新增并上线，前台即刻可见')
      dialogVisible.value = false
      fetchList()
    } else {
      ElMessage.error(res.message || '保存失败')
    }
  } finally {
    saving.value = false
  }
}

defineExpose({ reload })

onMounted(fetchList)
</script>

<style scoped>
.guide-panel {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 280px;
  gap: 20px;
  align-items: start;
}

.guide-main {
  min-width: 0;
}

.guide-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}

.guide-toolbar__filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.guide-select {
  width: 148px;
}

.guide-select--sm {
  width: 112px;
}

.guide-keyword {
  width: 220px;
}

.guide-groups {
  display: flex;
  flex-direction: column;
  min-height: 200px;
}

.guide-group + .guide-group {
  margin-top: 10px;
}

.guide-group__head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 4px 6px;
}

.guide-group__name {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
}

.guide-group__head .text-muted {
  font-size: 12px;
}

.guide-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 13px 4px;
  border-top: 1px solid var(--lf-border-light);
}

.guide-row__info {
  flex: 1;
  min-width: 0;
}

.guide-row__qline {
  display: flex;
  align-items: center;
  gap: 10px;
}

.guide-row__q {
  font-size: 14px;
  font-weight: 500;
  color: var(--lf-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.guide-row__answer {
  font-size: 12.5px;
  line-height: 1.6;
  margin-top: 4px;
  max-width: 560px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.guide-row__ops {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  flex-shrink: 0;
}

.guide-row__time {
  font-size: 12px;
}

.guide-row__btns {
  display: flex;
  align-items: center;
}

.guide-row__btns .el-button + .el-button {
  margin-left: 4px;
}

.guide-row__btns .el-button {
  padding: 5px 7px;
}

/* 侧栏 */
.guide-side {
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

.side-list a {
  color: var(--lf-primary);
  text-decoration: none;
}

.side-list a:hover {
  text-decoration: underline;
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

/* 弹窗 */
.dialog-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  column-gap: 14px;
}

@media (max-width: 992px) {
  .guide-panel {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .guide-toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .guide-toolbar__filters {
    width: 100%;
  }

  .guide-select,
  .guide-keyword {
    flex: 1;
    width: auto;
    min-width: 120px;
  }

  .guide-row {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
  }

  .guide-row__ops {
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
    width: 100%;
  }

  .guide-row__q {
    white-space: normal;
  }

  .dialog-grid {
    grid-template-columns: 1fr;
  }
}
</style>
