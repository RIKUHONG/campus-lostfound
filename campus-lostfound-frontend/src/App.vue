<template>
  <div id="app">
    <router-view />
  </div>
</template>

<script setup>
import { watch } from 'vue'
import { useUserStore } from '@/stores/user'
import { useWebSocket } from '@/composables/useWebSocket'

const userStore = useUserStore()
const { ensureStarted, teardown } = useWebSocket()

// 登录即建立通知实时通道，登出/换号时断开重连
watch(
  () => [userStore.isLoggedIn, userStore.token],
  ([loggedIn]) => {
    if (loggedIn) {
      ensureStarted()
    } else {
      teardown()
    }
  },
  { immediate: true }
)
</script>

<style scoped>
#app {
  height: 100%;
  width: 100%;
}
</style>
