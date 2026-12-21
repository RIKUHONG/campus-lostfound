<template>
  <div class="forbidden-page">
    <div class="card">
      <el-result
        icon="warning"
        title="无权限访问"
        sub-title="当前账号没有访问该页面的权限，请切换账号或返回登录。"
      >
        <template #extra>
          <div class="actions">
            <el-button type="primary" @click="goLogin">返回登录</el-button>
            <el-button @click="goBack">返回上一页</el-button>
          </div>
        </template>
      </el-result>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const goLogin = async () => {
  userStore.logout()
  await router.replace('/login')
}

const goBack = () => {
  if (window.history.length > 1) router.back()
  else router.replace('/login')
}
</script>

<style scoped>
.forbidden-page {
  min-height: 100vh;
  background:
    radial-gradient(circle at 18% 20%, rgba(64, 158, 255, 0.14), transparent 42%),
    radial-gradient(circle at 82% 28%, rgba(64, 158, 255, 0.08), transparent 46%),
    #f5f7fa;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}

.card {
  width: 100%;
  max-width: 680px;
  background: rgba(255, 255, 255, 0.96);
  border-radius: 16px;
  box-shadow: 0 8px 30px rgba(0, 0, 0, 0.06);
  padding: 10px 0;
}

.actions {
  display: flex;
  gap: 12px;
  justify-content: center;
}

@media (max-width: 768px) {
  .forbidden-page {
    padding: 12px;
  }

  .card {
    padding: 0;
  }

  .actions {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>

