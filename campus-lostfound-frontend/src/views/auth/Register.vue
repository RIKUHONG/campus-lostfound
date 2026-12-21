<template>
  <AuthShell variant="register">
    <div class="auth-header">
      <h1 class="auth-title">创建账户</h1>
      <p class="auth-subtitle">注册后即可发布招领与寻物信息，启用 AI 识别与匹配</p>
    </div>

    <el-form
      ref="registerFormRef"
      :model="registerForm"
      :rules="registerRules"
      label-position="top"
      size="large"
      require-asterisk-position="right"
      scroll-to-error
      novalidate
      @submit.prevent="handleRegister"
    >
      <div class="form-row">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="registerForm.username" placeholder="3–20 个字符，登录使用" autocomplete="username" clearable>
            <template #prefix><el-icon><User /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="registerForm.nickname" placeholder="请输入昵称" autocomplete="nickname" clearable>
            <template #prefix><el-icon><Postcard /></el-icon></template>
          </el-input>
        </el-form-item>
      </div>
      <el-form-item label="邮箱" prop="email">
        <el-input v-model="registerForm.email" type="email" placeholder="请输入邮箱地址" autocomplete="email" clearable>
          <template #prefix><el-icon><Message /></el-icon></template>
        </el-input>
      </el-form-item>
      <div class="form-row">
        <el-form-item label="密码" prop="password">
          <el-input v-model="registerForm.password" type="password" placeholder="6–20 位字符" autocomplete="new-password" show-password>
            <template #prefix><el-icon><Lock /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="registerForm.confirmPassword" type="password" placeholder="再次输入密码" autocomplete="new-password" show-password>
            <template #prefix><el-icon><Lock /></el-icon></template>
          </el-input>
        </el-form-item>
      </div>

      <section class="campus-block" aria-labelledby="campus-identity-title">
        <div class="campus-block-heading">
          <h2 id="campus-identity-title">校园身份<span>（选填）</span></h2>
          <span class="campus-hint">也可以稍后完善</span>
        </div>
        <div class="form-row">
          <el-form-item label="学号 / 工号" prop="studentNo">
            <el-input v-model="registerForm.studentNo" placeholder="请输入学号 / 工号" autocomplete="off" clearable>
              <template #prefix><el-icon><Postcard /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item label="院系 / 部门" prop="department">
            <el-input v-model="registerForm.department" placeholder="请输入院系 / 部门" autocomplete="organization" clearable>
              <template #prefix><el-icon><School /></el-icon></template>
            </el-input>
          </el-form-item>
        </div>
      </section>

      <el-button type="primary" native-type="submit" class="auth-btn" :loading="loading">{{ loading ? '注册中…' : '注册' }}</el-button>
    </el-form>

    <div class="auth-footer"><span>已有账户？</span><router-link class="auth-text-link" to="/login">立即登录</router-link></div>
  </AuthShell>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { User, Postcard, Message, Lock, School } from '@element-plus/icons-vue'
import AuthShell from '@/components/auth/AuthShell.vue'

const router = useRouter()
const userStore = useUserStore()
const registerFormRef = ref()
const loading = ref(false)
const registerForm = reactive({ username: '', nickname: '', email: '', studentNo: '', department: '', password: '', confirmPassword: '' })
const validateConfirmPassword = (rule, value, callback) => {
  if (!value) callback(new Error('请再次输入密码'))
  else if (value !== registerForm.password) callback(new Error('两次输入的密码不一致'))
  else callback()
}
const registerRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '用户名长度在 3-20 个字符', trigger: 'blur' }
  ],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  email: [
    { required: true, message: '请输入邮箱地址', trigger: 'blur' },
    { type: 'email', message: '请输入有效的邮箱地址', trigger: 'blur' }
  ],
  studentNo: [{ pattern: /^[A-Za-z0-9-]{2,30}$/, message: '2-30 位字母、数字或短横线', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度在 6-20 位', trigger: 'blur' }
  ],
  confirmPassword: [{ required: true, validator: validateConfirmPassword, trigger: 'blur' }]
}
const handleRegister = async () => {
  if (loading.value) return
  loading.value = true
  try {
    await registerFormRef.value.validate()
    const result = await userStore.register({
      username: registerForm.username,
      nickname: registerForm.nickname,
      email: registerForm.email,
      password: registerForm.password,
      profile: { studentNo: registerForm.studentNo || null, department: registerForm.department || null }
    })
    if (result.success) await router.push('/login')
  } catch (error) {
    if (error?.message) console.error('注册失败:', error)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.form-row { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 24px; }
.form-row > * { min-width: 0; }
.campus-block { margin: 2px 0 0; padding-top: 18px; border-top: 1px solid #e6edf5; }
.campus-block-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 16px; }
.campus-block-heading h2 { margin: 0; color: #33425a; font-size: 13px; font-weight: 600; line-height: 20px; }
.campus-block-heading h2 span { margin-left: 3px; color: #64748b; font-size: 12px; font-weight: 400; }
.campus-hint { color: #64748b; font-size: 11px; white-space: nowrap; }
.auth-text-link { font-size: 13px; font-weight: 600; color: #2563eb; text-decoration: none; }
.auth-text-link:hover { color: #1d4ed8; }
.auth-text-link:focus-visible { outline: 2px solid #2563eb; outline-offset: 3px; border-radius: 4px; }
@media (max-width: 480px) {
  .form-row { grid-template-columns: minmax(0, 1fr); gap: 0; }
  .campus-block { padding-top: 18px; margin-top: 2px; }
  .campus-block-heading { margin-bottom: 18px; }
}
</style>
