<template>
  <div v-loading="loading" class="profile-page" :class="{ 'is-embedded': embedded }">
    <header v-if="!embedded" class="page-head">
      <div>
        <h2 class="page-head__title">个人资料</h2>
        <p class="page-head__sub">管理账户信息与师生身份档案，档案信息用于认领核验与归还约定</p>
      </div>
      <span class="role-chip" :style="{ color: meta.color, background: meta.bg, borderColor: meta.border }">
        {{ meta.label }}
      </span>
    </header>

    <!-- 账户概览条 -->
    <section class="card account-bar">
      <AvatarUpload v-model="form.avatar" :size="72" @success="handleAvatarSuccess" @error="handleAvatarError" />
      <div class="account-bar__main">
        <div class="account-bar__name">
          <span class="name">{{ form.nickname || form.username }}</span>
          <span class="account text-muted">@{{ form.username }}</span>
        </div>
        <div class="account-bar__meta">
          <span class="text-muted">
            账号状态
            <b class="status-text" :class="form.status === 1 ? 'ok' : 'off'">{{ form.status === 1 ? '正常' : '已禁用' }}</b>
          </span>
          <span class="dot"></span>
          <span class="text-muted">注册于 {{ formatDate(form.createTime) }}</span>
          <template v-if="form.email">
            <span class="dot"></span>
            <span class="text-muted">{{ form.email }}</span>
          </template>
        </div>
      </div>
    </section>

    <!-- 双栏：基本信息 / 师生身份档案 -->
    <div class="profile-grid">
      <section class="card form-section">
        <div class="section-head">
          <div class="section-head__title">
            <el-icon :size="16"><User /></el-icon>
            <span>基本信息</span>
          </div>
          <el-button type="primary" size="small" :loading="savingBase" @click="saveBase">保存基本信息</el-button>
        </div>
        <el-form ref="baseFormRef" :model="form" :rules="baseRules" label-position="top" class="section-form">
          <div class="form-grid">
            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="form.nickname" placeholder="大厅与消息中展示的名称" clearable />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="用于接收平台通知" clearable />
            </el-form-item>
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" placeholder="11 位手机号" clearable />
            </el-form-item>
            <el-form-item label="性别">
              <el-select v-model="form.gender" placeholder="选择性别" clearable>
                <el-option label="男" value="M" />
                <el-option label="女" value="F" />
                <el-option label="保密" value="U" />
              </el-select>
            </el-form-item>
            <el-form-item label="年龄">
              <el-input-number v-model="form.age" :min="10" :max="100" controls-position="right" class="w-full" />
            </el-form-item>
            <el-form-item label="个人简介" class="span-2">
              <el-input v-model="form.bio" type="textarea" :rows="2" maxlength="200" show-word-limit placeholder="一句话介绍自己" />
            </el-form-item>
          </div>
        </el-form>
      </section>

      <section class="card form-section">
        <div class="section-head">
          <div class="section-head__title">
            <el-icon :size="16"><Postcard /></el-icon>
            <span>师生身份档案</span>
          </div>
          <span class="text-muted progress-text">档案完成 {{ profileProgress }}/4</span>
        </div>
        <el-form ref="profileFormRef" :model="form.profile" :rules="profileRules" label-position="top" class="section-form">
          <div class="form-grid form-grid--stack">
            <el-form-item label="学号 / 工号" prop="studentNo">
              <el-input v-model="form.profile.studentNo" placeholder="2-30 位字母、数字或短横线" clearable />
            </el-form-item>
            <el-form-item label="院系 / 部门" prop="department">
              <el-input v-model="form.profile.department" placeholder="如：计算机学院" clearable />
            </el-form-item>
            <el-form-item label="联系电话" prop="contactPhone">
              <el-input v-model="form.profile.contactPhone" placeholder="用于认领核验时联系" clearable />
            </el-form-item>
            <el-form-item label="领取地址" prop="address">
              <el-input v-model="form.profile.address" type="textarea" :rows="2" maxlength="200" placeholder="如：桃李宿舍 7 栋 512，认领约定归还时提供给对方" />
            </el-form-item>
          </div>
        </el-form>
        <div class="section-foot">
          <span class="text-muted">证件类认领需到失物招领处凭学号/工号人工核验，请确保信息真实</span>
          <el-button type="primary" size="small" :loading="savingProfile" @click="saveProfile">保存身份档案</el-button>
        </div>
      </section>
    </div>

    <!-- 修改密码 -->
    <section class="card password-section">
      <div class="section-head">
        <div class="section-head__title">
          <el-icon :size="16"><Lock /></el-icon>
          <span>修改密码</span>
        </div>
      </div>
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-position="top" class="section-form">
        <div class="form-grid form-grid--pwd">
          <el-form-item label="当前密码" prop="oldPassword">
            <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="输入当前密码" />
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6-20 位字符" />
          </el-form-item>
          <el-form-item label="确认新密码" prop="confirmPassword">
            <div class="pwd-row">
              <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" @keyup.enter="changePassword" />
              <el-button type="primary" :loading="savingPwd" @click="changePassword">确认修改</el-button>
            </div>
          </el-form-item>
        </div>
      </el-form>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Lock, Postcard, User } from '@element-plus/icons-vue'
import AvatarUpload from '@/components/AvatarUpload.vue'
import { useUserStore } from '@/stores/user'
import { roleMeta } from '@/utils/role'
import {
  changePasswordApi,
  getProfileDetailApi,
  updateAvatarApi,
  updateProfileDetailApi
} from '@/api/user'

// embedded：作为个人中心"资料与密码"子页嵌入时隐藏页头（用户端 /profile/account）
defineProps({
  embedded: {
    type: Boolean,
    default: false
  }
})

const userStore = useUserStore()

const loading = ref(false)
const savingBase = ref(false)
const savingProfile = ref(false)
const savingPwd = ref(false)

const baseFormRef = ref()
const profileFormRef = ref()
const pwdFormRef = ref()

const emptyDetail = () => ({
  id: '',
  username: '',
  nickname: '',
  email: '',
  phone: '',
  gender: 'U',
  age: undefined,
  bio: '',
  avatar: '',
  role: 'user',
  status: 1,
  createTime: '',
  profile: { studentNo: '', department: '', contactPhone: '', address: '' }
})

const form = reactive(emptyDetail())
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const meta = computed(() => roleMeta(form.role))
const profileProgress = computed(() =>
  ['studentNo', 'department', 'contactPhone', 'address'].filter((k) => String(form.profile[k] || '').trim()).length
)

const phoneRule = { pattern: /^1[3-9]\d{9}$/, message: '请输入有效的手机号', trigger: 'blur' }
const baseRules = {
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  email: [{ type: 'email', message: '请输入有效的邮箱地址', trigger: 'blur' }],
  phone: [phoneRule]
}
const profileRules = {
  studentNo: [{ pattern: /^[A-Za-z0-9-]{2,30}$/, message: '2-30 位字母、数字或短横线', trigger: 'blur' }],
  contactPhone: [phoneRule]
}
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度 6-20 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        value !== pwdForm.newPassword ? callback(new Error('两次输入的密码不一致')) : callback()
      },
      trigger: 'blur'
    }
  ]
}

const formatDate = (value) => {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

const fillForm = (data) => {
  Object.assign(form, emptyDetail(), data, {
    profile: {
      studentNo: data.profile?.studentNo || '',
      department: data.profile?.department || '',
      contactPhone: data.profile?.contactPhone || '',
      address: data.profile?.address || ''
    }
  })
}

const loadDetail = async () => {
  loading.value = true
  try {
    const res = await getProfileDetailApi()
    if (res.success) {
      fillForm(res.data)
    } else {
      ElMessage.error(res.message || '获取个人资料失败')
    }
  } finally {
    loading.value = false
  }
}

const saveBase = async () => {
  try {
    await baseFormRef.value.validate()
  } catch {
    return
  }
  savingBase.value = true
  try {
    const payload = {
      nickname: form.nickname,
      email: form.email || null,
      phone: form.phone || null,
      gender: form.gender || 'U',
      age: form.age ?? null,
      bio: form.bio || ''
    }
    const res = await updateProfileDetailApi(payload)
    if (res.success) {
      fillForm(res.data)
      userStore.setUser(res.data)
      ElMessage.success('基本信息已保存')
    } else {
      ElMessage.error(res.message || '保存失败')
    }
  } finally {
    savingBase.value = false
  }
}

const saveProfile = async () => {
  try {
    await profileFormRef.value.validate()
  } catch {
    return
  }
  savingProfile.value = true
  try {
    const res = await updateProfileDetailApi({
      profile: {
        studentNo: form.profile.studentNo || null,
        department: form.profile.department || null,
        contactPhone: form.profile.contactPhone || null,
        address: form.profile.address || null
      }
    })
    if (res.success) {
      fillForm(res.data)
      ElMessage.success('身份档案已保存')
    } else {
      ElMessage.error(res.message || '保存失败')
    }
  } finally {
    savingProfile.value = false
  }
}

const changePassword = async () => {
  try {
    await pwdFormRef.value.validate()
  } catch {
    return
  }
  savingPwd.value = true
  try {
    const res = await changePasswordApi(pwdForm.oldPassword, pwdForm.newPassword)
    if (res.success) {
      Object.assign(pwdForm, { oldPassword: '', newPassword: '', confirmPassword: '' })
      pwdFormRef.value.clearValidate()
      ElMessage.success('密码修改成功，下次登录请使用新密码')
    } else {
      ElMessage.error(res.message || '密码修改失败')
    }
  } finally {
    savingPwd.value = false
  }
}

const handleAvatarSuccess = async (fileInfo) => {
  const res = await updateAvatarApi(fileInfo.fileUrl)
  if (res.success) {
    form.avatar = fileInfo.fileUrl
    userStore.setUser({ avatar: fileInfo.fileUrl })
    ElMessage.success('头像已更新')
  } else {
    ElMessage.error(res.message || '头像更新失败')
  }
}

const handleAvatarError = (error) => {
  console.error('头像上传失败:', error)
}

onMounted(loadDetail)
</script>

<style scoped>
.profile-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 100%;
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

.role-chip {
  flex-shrink: 0;
  padding: 3px 12px;
  border: 1px solid;
  border-radius: 999px;
  font-size: 12px;
  line-height: 1.7;
}

/* 账户概览条 */
.account-bar {
  display: flex;
  align-items: center;
  gap: 20px;
}

.account-bar__name {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.account-bar__name .name {
  font-size: 17px;
  font-weight: 600;
  color: var(--lf-text);
}

.account-bar__name .account {
  font-size: 13px;
}

.account-bar__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 6px;
  font-size: 13px;
}

.status-text {
  font-weight: 500;
}

.status-text.ok {
  color: #16a34a;
}

.status-text.off {
  color: #dc2626;
}

.dot {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: var(--lf-border);
}

/* 双栏 */
.profile-grid {
  display: grid;
  grid-template-columns: 7fr 5fr;
  gap: 16px;
  align-items: start;
}

/* 分区卡片内部 */
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.section-head__title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
}

.section-head__title .el-icon {
  color: var(--lf-primary);
}

.progress-text {
  font-size: 12px;
}

.section-form {
  margin-bottom: -18px;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  column-gap: 16px;
}

.form-grid--stack {
  grid-template-columns: 1fr;
}

.form-grid--pwd {
  grid-template-columns: repeat(3, 1fr);
}

.span-2 {
  grid-column: span 2;
}

.w-full {
  width: 100%;
}

.section-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid var(--lf-border-light);
  font-size: 12px;
}

.pwd-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

/* 移动端单列自适应 */
@media (max-width: 768px) {
  .page-head {
    flex-direction: column;
    align-items: stretch;
  }

  .account-bar {
    flex-direction: column;
    text-align: center;
  }

  .account-bar__meta {
    justify-content: center;
  }

  .profile-grid {
    grid-template-columns: 1fr;
  }

  .form-grid,
  .form-grid--pwd {
    grid-template-columns: 1fr;
  }

  .span-2 {
    grid-column: auto;
  }

  .section-foot {
    flex-direction: column-reverse;
    align-items: stretch;
    text-align: center;
  }

  .section-foot .el-button {
    width: 100%;
  }
}
</style>
