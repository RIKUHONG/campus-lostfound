<template>
  <div class="location-panel">
    <!-- 左栏：校区导航（联动右侧建筑/区域列表） -->
    <aside class="campus-rail">
      <div class="campus-rail__head">
        <span>校区</span>
        <el-button link type="primary" size="small" :icon="Plus" @click="openCreateCampus">新增校区</el-button>
      </div>
      <button
        v-for="campus in campusList"
        :key="campus.id"
        type="button"
        class="campus-item"
        :class="{ 'is-active': activeCampusId === campus.id }"
        @click="activeCampusId = campus.id"
      >
        <div class="campus-item__main">
          <span class="campus-item__name">{{ campus.name }}</span>
          <span class="campus-item__meta text-muted">
            建筑 {{ countByType(campus, 'building') }} · 区域 {{ countByType(campus, 'zone') }} · 引用 {{ campus.refCount }}
          </span>
        </div>
        <span class="campus-item__actions" @click.stop>
          <el-icon :size="14" title="编辑校区" @click="openEditCampus(campus)"><Edit /></el-icon>
          <el-icon :size="14" title="删除校区" @click="handleDelete(campus)"><Delete /></el-icon>
        </span>
      </button>
      <el-empty v-if="!loading && !campusList.length" description="暂无校区" :image-size="60" />
    </aside>

    <!-- 右栏：选中校区下的建筑/区域 -->
    <div class="spot-area">
      <template v-if="activeCampus">
        <div class="spot-toolbar">
          <div class="spot-toolbar__title">
            <h3>{{ activeCampus.name }}</h3>
            <span class="text-muted">
              {{ spotList.length }} 个地点 · 被招领/寻物引用 {{ activeCampus.refCount }} 次
            </span>
          </div>
          <el-input
            v-model="spotKeyword"
            placeholder="搜索地点名称"
            clearable
            class="spot-search"
            :prefix-icon="Search"
          />
          <el-button type="primary" :icon="Plus" @click="openCreateSpot">新增地点</el-button>
        </div>

        <div class="type-filter">
          <button
            v-for="opt in typeFilters"
            :key="opt.value"
            type="button"
            class="type-filter__btn"
            :class="{ 'is-active': typeFilter === opt.value }"
            @click="typeFilter = opt.value"
          >
            {{ opt.label }}
            <em>{{ opt.count }}</em>
          </button>
          <span class="type-filter__hint text-muted">排序号越小越靠前，修改后即时生效于前台级联选择</span>
        </div>

        <el-table v-loading="loading" :data="filteredSpots" class="dict-table" :show-header="filteredSpots.length > 0">
          <el-table-column label="地点名称" min-width="200">
            <template #default="{ row }">
              <div class="name-cell">
                <el-icon :size="15" class="name-cell__icon">
                  <OfficeBuilding v-if="row.type === 'building'" />
                  <MapLocation v-else />
                </el-icon>
                <span class="name-text">{{ row.name }}</span>
                <span class="text-muted full-path">{{ row.fullPath }}</span>
                <span v-if="row.status === 0" class="chip">已停用</span>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="类型" width="96" align="center">
            <template #default="{ row }">
              <span class="chip" :class="{ 'chip-primary': row.type === 'building' }">
                {{ row.type === 'building' ? '建筑' : '区域' }}
              </span>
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

          <el-table-column label="引用" width="88" align="center">
            <template #default="{ row }">
              <span class="text-muted">{{ row.refCount }} 次</span>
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

          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openEditSpot(row)">编辑</el-button>
              <el-button link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-empty v-if="!loading && !filteredSpots.length" description="该校区暂无地点，点击右上角「新增地点」录入" :image-size="80" />
      </template>
      <el-empty v-else-if="!loading" description="请先在左侧创建校区" :image-size="80" />
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" append-to-body @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item v-if="!isCampusForm" label="所属校区">
          <el-input :model-value="form.campusName" disabled />
        </el-form-item>
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" :placeholder="isCampusForm ? '如 东校区' : '如 图书馆 / 风雨操场'" maxlength="30" show-word-limit />
        </el-form-item>
        <el-form-item v-if="!isCampusForm" label="地点类型">
          <el-radio-group v-model="form.type">
            <el-radio-button value="building">建筑</el-radio-button>
            <el-radio-button value="zone">区域</el-radio-button>
          </el-radio-group>
          <span class="form-hint text-muted">建筑=楼栋场馆；区域=操场/宿舍区/车站等开放场所</span>
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" style="width: 100%" />
        </el-form-item>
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
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Edit, MapLocation, OfficeBuilding, Plus, Search } from '@element-plus/icons-vue'
import {
  createLocationApi,
  deleteLocationApi,
  getAdminLocationTreeApi,
  updateLocationApi,
  updateLocationSortApi
} from '@/api/dict'

const loading = ref(false)
const saving = ref(false)
const tree = ref([])
const activeCampusId = ref(null)
const spotKeyword = ref('')
const typeFilter = ref('all')

const campusList = computed(() => tree.value)
const activeCampus = computed(() => campusList.value.find((c) => c.id === activeCampusId.value) || null)
const spotList = computed(() => activeCampus.value?.children || [])

const countByType = (campus, type) => campus.children.filter((c) => c.type === type).length

const typeFilters = computed(() => [
  { value: 'all', label: '全部', count: spotList.value.length },
  { value: 'building', label: '建筑', count: countByType(activeCampus.value || { children: [] }, 'building') },
  { value: 'zone', label: '区域', count: countByType(activeCampus.value || { children: [] }, 'zone') }
])

const filteredSpots = computed(() => {
  const kw = spotKeyword.value.trim()
  return spotList.value.filter((s) => {
    const typeOk = typeFilter.value === 'all' || s.type === typeFilter.value
    const kwOk = !kw || s.name.includes(kw) || (s.fullPath || '').includes(kw)
    return typeOk && kwOk
  })
})

const fetchTree = async () => {
  loading.value = true
  try {
    const res = await getAdminLocationTreeApi()
    if (res.success) {
      tree.value = res.data || []
      if (!tree.value.some((c) => c.id === activeCampusId.value)) {
        activeCampusId.value = tree.value[0]?.id ?? null
      }
    } else {
      ElMessage.error(res.message || '地点加载失败')
    }
  } finally {
    loading.value = false
  }
}

const handleSortChange = async (row, value) => {
  if (value === null || value === undefined) return
  const res = await updateLocationSortApi([{ id: row.id, sortOrder: value }])
  if (res.success) {
    ElMessage.success('排序已保存')
  } else {
    ElMessage.error(res.message || '排序保存失败')
    fetchTree()
  }
}

const handleStatusChange = async (row) => {
  const res = await updateLocationApi(row.id, { status: row.status })
  if (res.success) {
    ElMessage.success(row.status === 1 ? '已启用' : '已停用')
  } else {
    ElMessage.error(res.message || '状态更新失败')
    row.status = row.status === 1 ? 0 : 1
  }
}

const handleDelete = async (row) => {
  const label = row.type === 'campus' ? `校区「${row.name}」` : `地点「${row.name}」`
  try {
    await ElMessageBox.confirm(
      `确定删除${label}吗？被招领/寻物信息引用的地点将被系统拒绝删除。`,
      '删除地点',
      { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  const res = await deleteLocationApi(row.id)
  if (res.success) {
    ElMessage.success('地点已删除')
    fetchTree()
  } else {
    ElMessage.error(res.message || '删除失败')
  }
}

/* ---------- 新增 / 编辑 ---------- */
const dialogVisible = ref(false)
const isCreate = ref(false)
const isCampusForm = ref(false)
const formRef = ref()
const form = reactive({
  id: null,
  parentId: 0,
  campusName: '',
  name: '',
  type: 'building',
  sortOrder: 0,
  status: 1
})

const rules = {
  name: [
    { required: true, message: '请输入地点名称', trigger: 'blur' },
    { max: 30, message: '地点名称不能超过 30 字', trigger: 'blur' }
  ]
}

const dialogTitle = computed(() => {
  if (isCampusForm.value) return isCreate.value ? '新增校区' : '编辑校区'
  return isCreate.value ? '新增地点' : '编辑地点'
})

const openCreateCampus = () => {
  isCreate.value = true
  isCampusForm.value = true
  Object.assign(form, {
    id: null,
    parentId: 0,
    campusName: '',
    name: '',
    type: 'campus',
    sortOrder: (tree.value.length + 1) * 10,
    status: 1
  })
  dialogVisible.value = true
}

const openEditCampus = (campus) => {
  isCreate.value = false
  isCampusForm.value = true
  Object.assign(form, {
    id: campus.id,
    parentId: 0,
    campusName: '',
    name: campus.name,
    type: 'campus',
    sortOrder: campus.sortOrder,
    status: campus.status
  })
  dialogVisible.value = true
}

const openCreateSpot = () => {
  if (!activeCampus.value) return
  isCreate.value = true
  isCampusForm.value = false
  Object.assign(form, {
    id: null,
    parentId: activeCampus.value.id,
    campusName: activeCampus.value.name,
    name: '',
    type: 'building',
    sortOrder: spotList.value.length + 1,
    status: 1
  })
  dialogVisible.value = true
}

const openEditSpot = (row) => {
  isCreate.value = false
  isCampusForm.value = false
  Object.assign(form, {
    id: row.id,
    parentId: row.parentId,
    campusName: activeCampus.value?.name || '',
    name: row.name,
    type: row.type,
    sortOrder: row.sortOrder,
    status: row.status
  })
  dialogVisible.value = true
}

const resetForm = () => {
  Object.assign(form, { id: null, parentId: 0, campusName: '', name: '', type: 'building', sortOrder: 0, status: 1 })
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
      status: form.status
    }
    const body = isCampusForm.value
      ? { ...payload, parentId: 0, type: 'campus' }
      : { ...payload, parentId: form.parentId, type: form.type }
    const res = isCreate.value ? await createLocationApi(body) : await updateLocationApi(form.id, body)
    if (res.success) {
      ElMessage.success(isCreate.value ? '地点已创建' : '地点已更新')
      dialogVisible.value = false
      fetchTree()
    } else {
      ElMessage.error(res.message || '保存失败')
    }
  } finally {
    saving.value = false
  }
}

watch(activeCampusId, () => {
  typeFilter.value = 'all'
  spotKeyword.value = ''
})

const reload = () => fetchTree()

defineExpose({ reload })

onMounted(fetchTree)
</script>

<style scoped>
.location-panel {
  display: grid;
  grid-template-columns: 264px minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}

/* 左栏校区导航 */
.campus-rail {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 6px;
}

.campus-rail__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
  border-bottom: 1px solid var(--lf-border-light);
}

.campus-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  margin-top: 4px;
  padding: 10px 12px;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background-color var(--lf-transition);
}

.campus-item:hover {
  background: var(--lf-bg-soft);
}

.campus-item.is-active {
  background: var(--lf-primary-bg);
}

.campus-item__main {
  min-width: 0;
}

.campus-item__name {
  display: block;
  font-size: 14px;
  font-weight: 500;
  color: var(--lf-text);
}

.campus-item.is-active .campus-item__name {
  color: var(--lf-primary);
}

.campus-item__meta {
  display: block;
  font-size: 12px;
  margin-top: 2px;
}

.campus-item__actions {
  display: inline-flex;
  gap: 8px;
  color: var(--lf-text-muted);
  opacity: 0;
  transition: opacity var(--lf-transition);
}

.campus-item:hover .campus-item__actions {
  opacity: 1;
}

.campus-item__actions .el-icon {
  cursor: pointer;
  padding: 3px;
  border-radius: 4px;
}

.campus-item__actions .el-icon:hover {
  color: var(--lf-primary);
  background: rgba(37, 99, 235, 0.08);
}

/* 右栏 */
.spot-area {
  min-width: 0;
}

.spot-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.spot-toolbar__title {
  display: flex;
  align-items: baseline;
  gap: 10px;
  min-width: 0;
}

.spot-toolbar__title h3 {
  font-size: 16px;
  font-weight: 600;
  color: var(--lf-text);
  white-space: nowrap;
}

.spot-toolbar__title .text-muted {
  font-size: 12.5px;
  white-space: nowrap;
}

.spot-search {
  width: 200px;
  margin-left: auto;
}

.type-filter {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 12px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--lf-border-light);
}

.type-filter__btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: none;
  background: transparent;
  font-size: 13px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  padding: 2px 0;
  border-bottom: 2px solid transparent;
  transition: color var(--lf-transition), border-color var(--lf-transition);
}

.type-filter__btn:hover {
  color: var(--lf-primary);
}

.type-filter__btn.is-active {
  color: var(--lf-primary);
  border-bottom-color: var(--lf-primary);
  font-weight: 600;
}

.type-filter__btn em {
  font-style: normal;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.type-filter__hint {
  margin-left: auto;
  font-size: 12px;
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

.name-cell__icon {
  color: var(--lf-text-muted);
}

.name-text {
  font-size: 14px;
  color: var(--lf-text);
  white-space: nowrap;
}

.full-path {
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sort-input {
  width: 64px;
}

.form-hint {
  display: block;
  font-size: 12px;
  margin-top: 4px;
}

@media (max-width: 992px) {
  .location-panel {
    grid-template-columns: 1fr;
  }

  .campus-rail {
    display: flex;
    align-items: center;
    gap: 2px;
    overflow-x: auto;
    padding: 6px;
  }

  .campus-rail__head {
    border-bottom: none;
    white-space: nowrap;
    padding-right: 14px;
  }

  .campus-rail__head .el-button {
    margin-left: 4px;
  }

  .campus-item {
    width: auto;
    margin-top: 0;
    white-space: nowrap;
    padding: 8px 12px;
  }

  .campus-item__meta {
    display: none;
  }

  .campus-item__actions {
    display: inline-flex;
    opacity: 1;
    flex-shrink: 0;
  }

  .campus-item__actions .el-icon {
    width: 24px;
    height: 24px;
  }

  .location-panel > .spot-area {
    margin-top: 0;
  }
}

@media (max-width: 768px) {
  .spot-toolbar {
    flex-wrap: wrap;
  }

  .spot-toolbar__title {
    width: 100%;
    justify-content: space-between;
  }

  .spot-search {
    width: 100%;
    order: 3;
    margin-left: 0;
  }

  .type-filter__hint {
    display: none;
  }
}
</style>
