<template>
  <div class="admin-users">
    <header class="page-head">
      <div>
        <h2 class="page-head__title">用户管理</h2>
        <p class="page-head__sub">三角色账号的创建、角色分配与状态管理；角色切换后该用户重新登录进入对应端</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新增用户</el-button>
    </header>

    <!-- 角色分布筛选（真实统计，点击联动列表） -->
    <nav class="role-tabs">
      <button
        v-for="tab in roleTabs"
        :key="tab.code"
        type="button"
        class="role-tab"
        :class="{ 'is-active': filters.role === tab.code }"
        @click="switchRoleTab(tab.code)"
      >
        <span class="role-tab__dot" :style="{ background: tab.color }"></span>
        {{ tab.label }}
        <em>{{ tab.count }}</em>
      </button>
      <span v-if="statsLoading" class="text-muted role-tabs__hint">统计加载中…</span>
    </nav>

    <!-- 检索工具行 -->
    <div class="toolbar">
      <el-input
        v-model="filters.keyword"
        placeholder="搜索用户名 / 昵称 / 邮箱"
        clearable
        class="toolbar__search"
        :prefix-icon="Search"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-select v-model="filters.status" placeholder="账号状态" clearable class="toolbar__status" @change="handleSearch">
        <el-option label="启用" :value="1" />
        <el-option label="禁用" :value="0" />
      </el-select>
      <el-button :icon="Refresh" @click="resetFilters">重置</el-button>
      <span class="toolbar__total text-muted">共 {{ pagination.total }} 个账号</span>
    </div>

    <el-table v-loading="loading" :data="userList" class="user-table">
      <el-table-column label="用户" min-width="200">
        <template #default="{ row }">
          <div class="user-cell">
            <el-avatar :size="34" :src="formatAvatarUrl(row.avatar)">
              <el-icon><User /></el-icon>
            </el-avatar>
            <div class="user-cell__info">
              <span class="user-cell__name">{{ row.nickname }}</span>
              <span class="user-cell__sub text-muted">{{ row.username }} · #{{ row.id }}</span>
            </div>
          </div>
        </template>
      </el-table-column>

      <el-table-column label="联系方式" min-width="180">
        <template #default="{ row }">
          <div class="stack">
            <span class="stack__line">{{ row.email || '—' }}</span>
            <span class="stack__line text-muted">{{ row.phone || '手机号未填写' }}</span>
          </div>
        </template>
      </el-table-column>

      <el-table-column label="身份档案" min-width="150">
        <template #default="{ row }">
          <div class="stack">
            <span class="stack__line">{{ row.profile?.studentNo || '学号未填写' }}</span>
            <span class="stack__line text-muted">{{ row.profile?.department || '院系未填写' }}</span>
          </div>
        </template>
      </el-table-column>

      <el-table-column label="角色" width="150">
        <template #default="{ row }">
          <el-select
            :model-value="row.role"
            size="small"
            class="role-select"
            :disabled="row.id === currentUserId"
            @change="(value) => handleRoleChange(row, value)"
          >
            <el-option v-for="opt in roleOptions" :key="opt.value" :value="opt.value" :label="opt.label">
              <span class="role-option">
                <span class="role-option__dot" :style="{ background: roleMeta(opt.value).color }"></span>
                {{ opt.label }}
              </span>
            </el-option>
          </el-select>
          <div v-if="row.id === currentUserId" class="role-self-hint text-muted">当前登录账号</div>
        </template>
      </el-table-column>

      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-switch
            v-model="row.status"
            :active-value="1"
            :inactive-value="0"
            :disabled="row.id === currentUserId"
            @change="handleStatusChange(row)"
          />
        </template>
      </el-table-column>

      <el-table-column label="注册时间" width="120">
        <template #default="{ row }">
          <span class="time-text">{{ formatDate(row.createTime) }}</span>
        </template>
      </el-table-column>

      <el-table-column label="操作" width="170" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
          <el-button link type="primary" size="small" @click="openResetPassword(row)">重置密码</el-button>
          <el-button link type="danger" size="small" :disabled="row.id === currentUserId" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination">
      <el-pagination
        v-model:current-page="pagination.page"
        v-model:page-size="pagination.size"
        :page-sizes="[10, 20, 50]"
        :total="pagination.total"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="fetchUsers"
        @current-change="fetchUsers"
      />
    </div>

    <!-- 新增 / 编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="isCreate ? '新增用户' : '编辑用户'" width="560px" @closed="resetDialog">
      <el-form ref="userFormRef" :model="userForm" :rules="userRules" label-position="top">
        <div class="dialog-grid">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="userForm.username" :disabled="!isCreate" placeholder="登录用户名" />
          </el-form-item>
          <el-form-item label="昵称" prop="nickname">
            <el-input v-model="userForm.nickname" placeholder="展示昵称" />
          </el-form-item>
          <template v-if="isCreate">
            <el-form-item label="密码" prop="password">
              <el-input v-model="userForm.password" type="password" show-password placeholder="6-20 位" />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="userForm.confirmPassword" type="password" show-password placeholder="再次输入密码" />
            </el-form-item>
          </template>
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="userForm.email" placeholder="选填" clearable />
          </el-form-item>
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="userForm.phone" placeholder="选填" clearable />
          </el-form-item>
          <el-form-item label="角色" prop="role">
            <el-select v-model="userForm.role" :disabled="!isCreate && userForm.id === currentUserId" style="width: 100%">
              <el-option v-for="opt in roleOptions" :key="opt.value" :value="opt.value" :label="opt.label" />
            </el-select>
          </el-form-item>
          <el-form-item label="账号状态">
            <el-radio-group v-model="userForm.status" :disabled="!isCreate && userForm.id === currentUserId">
              <el-radio-button :value="1">启用</el-radio-button>
              <el-radio-button :value="0">禁用</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="学号 / 工号" prop="studentNo">
            <el-input v-model="userForm.studentNo" placeholder="选填" clearable />
          </el-form-item>
          <el-form-item label="院系 / 部门">
            <el-input v-model="userForm.department" placeholder="选填" clearable />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitDialog">
          {{ isCreate ? '创建账号' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search, User } from '@element-plus/icons-vue'
import { formatAvatarUrl } from '@/utils/url'
import { roleMeta, ROLE_OPTIONS } from '@/utils/role'
import { useUserStore } from '@/stores/user'
import {
  createUserApi,
  deleteUserApi,
  getRoleStatsApi,
  getUserListApi,
  resetUserPasswordApi,
  updateUserApi,
  updateUserRoleApi,
  updateUserStatusApi
} from '@/api/admin'

const userStore = useUserStore()
const currentUserId = computed(() => userStore.user?.id)

const roleOptions = ROLE_OPTIONS

const loading = ref(false)
const statsLoading = ref(false)
const userList = ref([])
const roleStats = ref([])

const filters = reactive({ role: '', keyword: '', status: null })
const pagination = reactive({ page: 1, size: 10, total: 0 })

const roleTabs = computed(() => {
  const total = roleStats.value.reduce((sum, item) => sum + Number(item.userCount || 0), 0)
  const tabs = [{ code: '', label: '全部账号', color: '#2563EB', count: total }]
  roleOptions.forEach((opt) => {
    const stat = roleStats.value.find((item) => item.code === opt.value)
    tabs.push({ code: opt.value, label: opt.label, color: roleMeta(opt.value).color, count: stat?.userCount || 0 })
  })
  return tabs
})

const emptyForm = () => ({
  id: null,
  username: '',
  nickname: '',
  password: '',
  confirmPassword: '',
  email: '',
  phone: '',
  role: 'user',
  status: 1,
  studentNo: '',
  department: ''
})

const dialogVisible = ref(false)
const isCreate = ref(false)
const saving = ref(false)
const userFormRef = ref()
const userForm = reactive(emptyForm())

const phonePattern = /^1[3-9]\d{9}$/
const userRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '用户名长度 3-20 位', trigger: 'blur' }
  ],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度 6-20 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        value !== userForm.password ? callback(new Error('两次输入的密码不一致')) : callback()
      },
      trigger: 'blur'
    }
  ],
  email: [{ type: 'email', message: '请输入有效的邮箱地址', trigger: 'blur' }],
  phone: [{ pattern: phonePattern, message: '请输入有效的手机号', trigger: 'blur' }],
  studentNo: [{ pattern: /^[A-Za-z0-9-]{2,30}$/, message: '2-30 位字母、数字或短横线', trigger: 'blur' }]
}

const formatDate = (value) => (value ? String(value).replace('T', ' ').slice(0, 10) : '—')

const fetchUsers = async () => {
  loading.value = true
  try {
    const res = await getUserListApi({
      pageNum: pagination.page,
      pageSize: pagination.size,
      keyword: filters.keyword || undefined,
      role: filters.role || undefined,
      status: filters.status ?? undefined
    })
    if (res.success) {
      userList.value = res.data.records || []
      pagination.total = Number(res.data.total || 0)
    } else {
      ElMessage.error(res.message || '获取用户列表失败')
    }
  } finally {
    loading.value = false
  }
}

const fetchRoleStats = async () => {
  statsLoading.value = true
  try {
    const res = await getRoleStatsApi()
    if (res.success) {
      roleStats.value = res.data || []
    }
  } finally {
    statsLoading.value = false
  }
}

const switchRoleTab = (code) => {
  if (filters.role === code) return
  filters.role = code
  pagination.page = 1
  fetchUsers()
}

const handleSearch = () => {
  pagination.page = 1
  fetchUsers()
}

const resetFilters = () => {
  filters.keyword = ''
  filters.role = ''
  filters.status = null
  pagination.page = 1
  fetchUsers()
}

const roleLabel = (code) => roleMeta(code).label

const handleRoleChange = async (row, value) => {
  if (value === row.role) return
  const target = roleLabel(value)
  try {
    await ElMessageBox.confirm(
      `确定将「${row.nickname}」的角色由 ${roleLabel(row.role)} 切换为 ${target} 吗？切换后该用户重新登录将进入对应端。`,
      '切换角色',
      { confirmButtonText: '确认切换', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  const res = await updateUserRoleApi(row.id, value)
  if (res.success) {
    row.role = value
    ElMessage.success(`角色已切换为${target}`)
    fetchRoleStats()
  } else {
    ElMessage.error(res.message || '角色切换失败')
  }
}

const handleStatusChange = async (row) => {
  const res = await updateUserStatusApi(row.id, row.status)
  if (res.success) {
    ElMessage.success(`账号已${row.status === 1 ? '启用' : '禁用'}`)
  } else {
    row.status = row.status === 1 ? 0 : 1
    ElMessage.error(res.message || '状态更新失败')
  }
}

const openResetPassword = async (row) => {
  try {
    const { value } = await ElMessageBox.prompt(
      `为「${row.nickname}」设置新密码，修改后需使用新密码登录。`,
      '重置密码',
      {
        confirmButtonText: '确认重置',
        cancelButtonText: '取消',
        inputType: 'password',
        inputPlaceholder: '6-20 位新密码',
        inputValidator: (v) =>
              !v ? '请输入新密码' : (v.length >= 6 && v.length <= 20) || '密码长度 6-20 位'
      }
    )
    const res = await resetUserPasswordApi(row.id, value.trim())
    if (res.success) {
      ElMessage.success('密码已重置')
    } else {
      ElMessage.error(res.message || '密码重置失败')
    }
  } catch {
    /* 用户取消 */
  }
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确定删除账号「${row.nickname}（${row.username}）」吗？删除后该账号无法登录，此操作不可恢复。`,
      '删除账号',
      { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  const res = await deleteUserApi(row.id)
  if (res.success) {
    ElMessage.success('账号已删除')
    fetchUsers()
    fetchRoleStats()
  } else {
    ElMessage.error(res.message || '删除失败')
  }
}

const openCreate = () => {
  isCreate.value = true
  Object.assign(userForm, emptyForm())
  dialogVisible.value = true
}

const openEdit = (row) => {
  isCreate.value = false
  Object.assign(userForm, emptyForm(), {
    id: row.id,
    username: row.username,
    nickname: row.nickname || '',
    email: row.email || '',
    phone: row.phone || '',
    role: row.role || 'user',
    status: row.status ?? 1,
    studentNo: row.profile?.studentNo || '',
    department: row.profile?.department || ''
  })
  dialogVisible.value = true
}

const submitDialog = async () => {
  try {
    await userFormRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    let res
    if (isCreate.value) {
      res = await createUserApi({
        username: userForm.username.trim(),
        nickname: userForm.nickname.trim(),
        password: userForm.password,
        email: userForm.email || null,
        phone: userForm.phone || null,
        role: userForm.role,
        status: userForm.status,
        profile: {
          studentNo: userForm.studentNo || null,
          department: userForm.department || null
        }
      })
    } else {
      res = await updateUserApi(userForm.id, {
        nickname: userForm.nickname.trim(),
        email: userForm.email || null,
        phone: userForm.phone || null,
        role: userForm.role,
        status: userForm.status,
        profile: {
          studentNo: userForm.studentNo || null,
          department: userForm.department || null
        }
      })
    }
    if (res.success) {
      ElMessage.success(isCreate.value ? '账号已创建' : '修改已保存')
      dialogVisible.value = false
      fetchUsers()
      fetchRoleStats()
    } else {
      ElMessage.error(res.message || '保存失败')
    }
  } finally {
    saving.value = false
  }
}

const resetDialog = () => {
  Object.assign(userForm, emptyForm())
  userFormRef.value?.clearValidate()
}

onMounted(() => {
  fetchUsers()
  fetchRoleStats()
})
</script>

<style scoped>
.admin-users {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

/* 页头 */
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-head__title {
  font-size: 20px;
  font-weight: 600;
  color: var(--lf-text);
}

.page-head__sub {
  margin-top: 4px;
  font-size: 13px;
  color: var(--lf-text-muted);
}

/* 角色分布筛选 tabs */
.role-tabs {
  display: flex;
  align-items: center;
  gap: 22px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
  overflow-x: auto;
}

.role-tab {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 6px 2px;
  border: none;
  border-bottom: 2px solid transparent;
  background: transparent;
  font-size: 14px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  white-space: nowrap;
  transition: color var(--lf-transition), border-color var(--lf-transition);
}

.role-tab:hover {
  color: var(--lf-primary);
}

.role-tab.is-active {
  color: var(--lf-primary);
  border-bottom-color: var(--lf-primary);
  font-weight: 600;
}

.role-tab__dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.role-tab em {
  font-style: normal;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.role-tabs__hint {
  font-size: 12px;
  margin-left: auto;
}

/* 工具行 */
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
}

.toolbar__search {
  width: 280px;
}

.toolbar__status {
  width: 120px;
}

.toolbar__total {
  margin-left: auto;
  font-size: 13px;
}

/* 表格单元格 */
.user-table {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-cell__info {
  display: flex;
  flex-direction: column;
  line-height: 1.5;
}

.user-cell__name {
  font-weight: 500;
  color: var(--lf-text);
}

.user-cell__sub {
  font-size: 12px;
}

.stack {
  display: flex;
  flex-direction: column;
  line-height: 1.55;
}

.stack__line {
  font-size: 13px;
  color: var(--lf-text);
}

.role-select :deep(.el-select__wrapper) {
  background: transparent;
  box-shadow: none;
  padding-left: 0;
}

.role-select :deep(.el-select__wrapper.is-disabled) {
  background: transparent;
}

.role-self-hint {
  font-size: 11px;
  margin-top: 2px;
}

.role-option {
  display: inline-flex;
  align-items: center;
  gap: 7px;
}

.role-option__dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.time-text {
  font-size: 13px;
  color: var(--lf-text-muted);
}

.pagination {
  display: flex;
  justify-content: flex-end;
}

/* 对话框双列 */
.dialog-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  column-gap: 16px;
}

/* 移动端 */
@media (max-width: 768px) {
  .page-head {
    flex-direction: column;
    align-items: stretch;
  }

  .page-head .el-button {
    width: 100%;
  }

  .role-tabs {
    gap: 16px;
  }

  .toolbar {
    flex-wrap: wrap;
  }

  .toolbar__search {
    width: 100%;
    order: -1;
  }

  .toolbar__total {
    width: 100%;
    margin-left: 0;
  }

  .dialog-grid {
    grid-template-columns: 1fr;
  }

  .user-table {
    border-radius: 0;
  }
}
</style>
