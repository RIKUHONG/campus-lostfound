<template>
  <AuthShell>
    <div class="auth-header">
      <h1 class="auth-title">欢迎回来</h1>
      <p class="auth-subtitle">登录拾光寻物，继续你的寻物与招领</p>
    </div>

    <el-form
      ref="loginFormRef"
      :model="loginForm"
      :rules="loginRules"
      label-position="top"
      size="large"
      hide-required-asterisk
      novalidate
      @submit.prevent="handleLogin"
    >
      <el-form-item label="用户名" prop="username">
        <el-input v-model="loginForm.username" placeholder="请输入用户名" autocomplete="username" clearable>
          <template #prefix><el-icon><User /></el-icon></template>
        </el-input>
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input v-model="loginForm.password" type="password" placeholder="请输入密码" autocomplete="current-password" show-password>
          <template #prefix><el-icon><Lock /></el-icon></template>
        </el-input>
      </el-form-item>
      <el-button type="primary" native-type="submit" class="auth-btn" :loading="loading">{{ loading ? '登录中…' : '登录' }}</el-button>
    </el-form>

    <div class="auth-footer">
      <span>还没有账户？</span>
      <router-link class="auth-text-link" to="/register">立即注册</router-link>
    </div>

    <div class="demo-accounts">
      <div class="demo-heading"><span>演示账号</span><small>点击自动填入</small></div>
      <div class="demo-list">
        <button v-for="account in demoAccounts" :key="account.username" type="button" class="demo-chip" :disabled="loading" @click="fillAccount(account.username)">
          <el-icon :size="16"><component :is="account.icon" /></el-icon>
          <span>{{ account.label }}</span>
        </button>
      </div>
    </div>
  </AuthShell>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { User, Lock, OfficeBuilding, Setting } from '@element-plus/icons-vue'
import AuthShell from '@/components/auth/AuthShell.vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const loginFormRef = ref()
const loading = ref(false)
const loginForm = reactive({ username: '', password: '' })
const demoAccounts = [
  { label: '师生用户', username: 'user', icon: User },
  { label: '招领处', username: 'staff', icon: OfficeBuilding },
  { label: '管理员', username: 'admin', icon: Setting }
]
const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}
const fillAccount = (username) => {
  loginForm.username = username
  loginForm.password = '123456'
}
const handleLogin = async () => {
  if (loading.value) return
  loading.value = true
  try {
    await loginFormRef.value.validate()
    const result = await userStore.login(loginForm)
    if (result.success) {
      const profileResult = await userStore.getUserInfo()
      if (!profileResult.success) return
      const redirect = route.query.redirect
      if (typeof redirect === 'string' && redirect.startsWith('/') && !redirect.startsWith('//')) {
        await router.push(redirect)
        return
      }
      await router.push(userStore.role === 'admin' ? '/admin' : userStore.role === 'staff' ? '/staff' : '/')
    }
  } catch (error) {
    if (error?.message) console.error('登录失败:', error)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-text-link { font-size: 13px; font-weight: 600; color: #2563eb; text-decoration: none; }
.auth-text-link:hover { color: #1d4ed8; }
.auth-text-link:focus-visible,
.demo-chip:focus-visible { outline: 2px solid #2563eb; outline-offset: 3px; border-radius: 4px; }
.demo-accounts { margin-top: 30px; padding-top: 22px; border-top: 1px solid #e8edf5; }
.demo-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; font-size: 12px; color: #64748b; }
.demo-heading small { font-size: 11px; color: #64748b; }
.demo-list { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; margin-top: 12px; }
.demo-chip { display: flex; align-items: center; justify-content: center; gap: 8px; min-height: 40px; padding: 8px; border: 1px solid #e1e8f2; border-radius: 8px; color: #5d6d84; background: #fff; font-size: 12px; line-height: 20px; white-space: nowrap; cursor: pointer; transition: color 180ms ease-out, border-color 180ms ease-out, background-color 180ms ease-out; }
.demo-chip:hover:not(:disabled) { color: #2563eb; border-color: #afc7f8; background: #f7faff; }
.demo-chip:disabled { cursor: wait; opacity: 0.55; }
@media (max-width: 360px) {
  .demo-list { gap: 6px; }
  .demo-chip { gap: 5px; padding: 8px 4px; font-size: 11px; }
}
</style>
