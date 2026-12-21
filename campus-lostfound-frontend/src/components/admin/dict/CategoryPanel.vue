<template>
  <div class="category-panel">
    <div class="panel-main">
      <div class="panel-toolbar">
        <el-input
          v-model="keyword"
          placeholder="搜索分类名称"
          clearable
          class="toolbar-search"
          :prefix-icon="Search"
        />
        <el-button type="primary" :icon="Plus" @click="openCreate(null)">新增大类</el-button>
        <span class="toolbar-stat text-muted">
          {{ parentCount }} 个大类 · {{ childTotal }} 个子类 · 证件卡类 {{ sensitiveGroups.length }} 组
        </span>
      </div>

      <el-table
        v-loading="loading"
        :data="filteredTree"
        row-key="id"
        default-expand-all
        :tree-props="{ children: 'children' }"
        class="dict-table"
      >
        <el-table-column label="分类名称" min-width="240">
          <template #default="{ row }">
            <div class="name-cell">
              <span class="name-text" :class="{ 'is-parent': row.parentId === 0 }">{{ row.name }}</span>
              <span v-if="row.sensitive === 1" class="chip chip-primary">证件</span>
              <span v-if="row.status === 0" class="chip is-off">已停用</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="排序" width="104" align="center">
          <template #default="{ row }">
            <el-input-number
              v-model="row.sortOrder"
              size="small"
              :controls="false"
              :min="0"
              :max="9999"
              class="sort-input"
              @change="(value) => handleSortChange(row, value)"
            />
          </template>
        </el-table-column>

        <el-table-column label="规模与引用" width="150">
          <template #default="{ row }">
            <span v-if="row.parentId === 0" class="text-muted scale-text">
              {{ row.childCount }} 个子类 · {{ row.refCount }} 次引用
            </span>
            <span v-else class="text-muted scale-text">{{ row.refCount }} 次引用</span>
          </template>
        </el-table-column>

        <el-table-column label="启用" width="72" align="center">
          <template #default="{ row }">
            <el-switch
              v-model="row.status"
              size="small"
              :active-value="1"
              :inactive-value="0"
              @change="handleStatusChange(row)"
            />
          </template>
        </el-table-column>

        <el-table-column label="操作" width="176" fixed="right">
          <template #default="{ row }">
            <template v-if="row.parentId === 0">
              <el-button link type="primary" size="small" @click="openCreate(row)">新增子类</el-button>
              <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            </template>
            <template v-else>
              <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            </template>
            <el-button link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <aside class="panel-side">
      <section class="side-block">
        <h4 class="side-title">证件卡类管控</h4>
        <template v-if="sensitiveGroups.length">
          <div v-for="group in sensitiveGroups" :key="group.id" class="sensitive-group">
            <div class="sensitive-group__name">{{ group.name }}</div>
            <div class="sensitive-group__children">
              <span v-for="child in group.children" :key="child.id" class="chip">{{ child.name }}</span>
            </div>
          </div>
          <p class="side-note text-muted">证件卡类物品的卡号与姓名将自动脱敏展示，认领需由失物招领处人工核验留痕。</p>
        </template>
        <p v-else class="side-note text-muted">暂无证件卡类分类，可在新增/编辑分类时开启「证件卡类」标记。</p>
      </section>

      <section class="side-block">
        <h4 class="side-title">高频分类 TOP{{ topCategories.length || 6 }}</h4>
        <template v-if="topCategories.length">
          <div v-for="item in topCategories" :key="item.id" class="rank-row">
            <span class="rank-row__name">{{ item.name }}</span>
            <div class="rank-row__bar">
              <div class="rank-row__fill" :style="{ width: barWidth(item) }"></div>
            </div>
            <span class="rank-row__count text-muted">{{ item.refCount }}</span>
          </div>
        </template>
        <p v-else class="side-note text-muted">暂无物品信息引用分类。</p>
        <p class="side-note text-muted">按招领、寻物与实物台账的引用次数汇总。</p>
      </section>

      <section class="side-block">
        <h4 class="side-title">使用说明</h4>
        <ul class="side-list text-muted">
          <li>分类为两级结构（大类-子类），发布物品时选择到子类。</li>
          <li>排序号越小越靠前，修改后即时生效于前台级联与筛选。</li>
          <li>存在子类或被物品引用的分类不可删除，可改为停用。</li>
          <li>停用后前台不可见，历史物品信息不受影响。</li>
        </ul>
      </section>
    </aside>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="480px"
      append-to-body
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item v-if="form.parentName" label="所属大类">
          <el-input :model-value="form.parentName" disabled />
        </el-form-item>
        <el-form-item label="分类名称" prop="name">
          <el-input v-model="form.name" placeholder="如 电子设备 / 耳机" maxlength="20" show-word-limit />
        </el-form-item>
        <div class="form-grid">
          <el-form-item label="排序号" prop="sortOrder">
            <el-input-number v-model="form.sortOrder" :min="0" :max="9999" style="width: 100%" />
          </el-form-item>
          <el-form-item label="证件卡类">
            <el-switch v-model="form.sensitive" :active-value="1" :inactive-value="0" />
            <span class="form-hint text-muted">卡号/姓名脱敏，认领需招领处核验</span>
          </el-form-item>
        </div>
        <el-form-item label="启用状态">
          <el-radio-group v-model="form.status">
            <el-radio-button :value="1">启用</el-radio-button>
            <el-radio-button :value="0">停用</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import {
  createCategoryApi,
  deleteCategoryApi,
  getAdminCategoryTreeApi,
  updateCategoryApi,
  updateCategorySortApi
} from '@/api/dict'

const loading = ref(false)
const saving = ref(false)
const tree = ref([])
const keyword = ref('')

const childTotal = computed(() => tree.value.reduce((sum, p) => sum + (p.childCount || 0), 0))
const parentCount = computed(() => tree.value.length)

const sensitiveGroups = computed(() => tree.value.filter((p) => p.sensitive === 1))

const topCategories = computed(() => {
  return tree.value
    .map((p) => ({ id: p.id, name: p.name, refCount: p.refCount || 0 }))
    .filter((p) => p.refCount > 0)
    .sort((a, b) => b.refCount - a.refCount)
    .slice(0, 6)
})

const maxRef = computed(() => Math.max(1, ...topCategories.value.map((i) => i.refCount)))

const barWidth = (item) => `${Math.max(6, Math.round((item.refCount / maxRef.value) * 100))}%`

const filteredTree = computed(() => {
  const kw = keyword.value.trim()
  if (!kw) return tree.value
  return tree.value
    .map((parent) => {
      const parentHit = parent.name.includes(kw)
      const hitChildren = parent.children.filter((c) => c.name.includes(kw))
      if (parentHit) return parent
      if (hitChildren.length) return { ...parent, children: hitChildren }
      return null
    })
    .filter(Boolean)
})

const fetchTree = async () => {
  loading.value = true
  try {
    const res = await getAdminCategoryTreeApi()
    if (res.success) {
      tree.value = res.data || []
    } else {
      ElMessage.error(res.message || '分类加载失败')
    }
  } finally {
    loading.value = false
  }
}

const handleSortChange = async (row, value) => {
  if (value === null || value === undefined) return
  const res = await updateCategorySortApi([{ id: row.id, sortOrder: value }])
  if (res.success) {
    ElMessage.success('排序已保存')
  } else {
    ElMessage.error(res.message || '排序保存失败')
    fetchTree()
  }
}

const handleStatusChange = async (row) => {
  const res = await updateCategoryApi(row.id, { status: row.status })
  if (res.success) {
    ElMessage.success(row.status === 1 ? '已启用' : '已停用')
  } else {
    ElMessage.error(res.message || '状态更新失败')
    row.status = row.status === 1 ? 0 : 1
  }
}

const handleDelete = async (row) => {
  const label = row.parentId === 0 ? `大类「${row.name}」及其全部 ${row.childCount} 个子类` : `子类「${row.name}」`
  try {
    await ElMessageBox.confirm(
      `确定删除${label}吗？被物品信息引用的分类将被系统拒绝删除。`,
      '删除分类',
      { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  const res = await deleteCategoryApi(row.id)
  if (res.success) {
    ElMessage.success('分类已删除')
    fetchTree()
  } else {
    ElMessage.error(res.message || '删除失败')
  }
}

/* ---------- 新增 / 编辑 ---------- */
const dialogVisible = ref(false)
const isCreate = ref(false)
const formRef = ref()
const form = reactive({ id: null, parentId: 0, parentName: '', name: '', sortOrder: 0, sensitive: 0, status: 1 })

const rules = {
  name: [
    { required: true, message: '请输入分类名称', trigger: 'blur' },
    { max: 20, message: '分类名称不能超过 20 字', trigger: 'blur' }
  ]
}

const dialogTitle = computed(() => {
  if (isCreate.value) return form.parentId ? '新增子类' : '新增大类'
  return '编辑分类'
})

const openCreate = (parent) => {
  isCreate.value = true
  Object.assign(form, {
    id: null,
    parentId: parent ? parent.id : 0,
    parentName: parent ? parent.name : '',
    name: '',
    sortOrder: parent ? (parent.children?.length || 0) + 1 : (tree.value.length + 1) * 10,
    sensitive: parent ? parent.sensitive || 0 : 0,
    status: 1
  })
  dialogVisible.value = true
}

const openEdit = (row) => {
  isCreate.value = false
  const parent = row.parentId === 0 ? null : tree.value.find((p) => p.id === row.parentId)
  Object.assign(form, {
    id: row.id,
    parentId: row.parentId,
    parentName: parent ? parent.name : '',
    name: row.name,
    sortOrder: row.sortOrder,
    sensitive: row.sensitive || 0,
    status: row.status
  })
  dialogVisible.value = true
}

const resetForm = () => {
  Object.assign(form, { id: null, parentId: 0, parentName: '', name: '', sortOrder: 0, sensitive: 0, status: 1 })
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
      name: form.name.trim(),
      sortOrder: form.sortOrder,
      sensitive: form.sensitive,
      status: form.status
    }
    const res = isCreate.value
      ? await createCategoryApi({ ...payload, parentId: form.parentId })
      : await updateCategoryApi(form.id, payload)
    if (res.success) {
      ElMessage.success(isCreate.value ? '分类已创建' : '分类已更新')
      dialogVisible.value = false
      fetchTree()
    } else {
      ElMessage.error(res.message || '保存失败')
    }
  } finally {
    saving.value = false
  }
}

const reload = () => fetchTree()

defineExpose({ reload })

onMounted(fetchTree)
</script>

<style scoped>
.category-panel {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 292px;
  gap: 20px;
  align-items: start;
}

.panel-main {
  min-width: 0;
}

.panel-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.toolbar-search {
  width: 240px;
}

.toolbar-stat {
  margin-left: auto;
  font-size: 13px;
  white-space: nowrap;
}

.dict-table {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
}

.name-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 24px;
}

.name-text {
  font-size: 14px;
  color: var(--lf-text);
}

.name-text.is-parent {
  font-weight: 600;
}

.chip.is-off {
  color: var(--lf-text-muted);
}

.sort-input {
  width: 64px;
}

.scale-text {
  font-size: 12.5px;
}

/* 侧栏：留白分区，不套卡片 */
.panel-side {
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

.sensitive-group + .sensitive-group {
  margin-top: 12px;
}

.sensitive-group__name {
  font-size: 13px;
  font-weight: 500;
  color: var(--lf-text);
  margin-bottom: 7px;
}

.sensitive-group__children {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.side-note {
  font-size: 12.5px;
  line-height: 1.7;
  margin-top: 10px;
}

.rank-row {
  display: grid;
  grid-template-columns: 72px 1fr 34px;
  align-items: center;
  gap: 8px;
  padding: 5px 0;
}

.rank-row__name {
  font-size: 13px;
  color: var(--lf-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-row__bar {
  height: 6px;
  border-radius: 3px;
  background: rgba(37, 99, 235, 0.08);
  overflow: hidden;
}

.rank-row__fill {
  height: 100%;
  border-radius: 3px;
  background: rgba(37, 99, 235, 0.55);
  transition: width 220ms ease-out;
}

.rank-row__count {
  font-size: 12px;
  text-align: right;
}

.side-list {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.side-list li {
  font-size: 12.5px;
  line-height: 1.65;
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

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  column-gap: 16px;
  align-items: start;
}

.form-hint {
  display: block;
  font-size: 12px;
  margin-top: 4px;
}

@media (max-width: 992px) {
  .category-panel {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .panel-toolbar {
    flex-wrap: wrap;
  }

  .toolbar-search {
    width: 100%;
    order: -1;
  }

  .toolbar-stat {
    width: 100%;
    margin-left: 0;
  }
}
</style>
