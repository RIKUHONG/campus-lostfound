<template>
  <div class="user-layout" :class="{ 'is-collapsed': isCollapsed && !isMobile }">
    <aside v-if="!isMobile" id="user-desktop-navigation" class="user-sidebar">
      <UserNavigation :collapsed="isCollapsed" />
    </aside>

    <el-drawer
      v-if="isMobile"
      v-model="mobileOpen"
      direction="ltr"
      :size="Math.min(288, viewportWidth * 0.88)"
      :with-header="false"
      :append-to-body="true"
      class="user-navigation-drawer"
      aria-label="用户导航"
    >
      <div id="user-mobile-navigation" class="mobile-navigation">
        <UserNavigation closable @navigate="mobileOpen = false" @close="mobileOpen = false" />
      </div>
    </el-drawer>

    <div class="user-workspace">
      <header class="user-header">
        <div class="header-left">
          <button
            type="button"
            class="menu-toggle"
            :aria-label="toggleLabel"
            :title="toggleLabel"
            :aria-expanded="isMobile ? mobileOpen : !isCollapsed"
            :aria-controls="isMobile ? 'user-mobile-navigation' : 'user-desktop-navigation'"
            @click="toggleSidebar"
          >
            <el-icon :size="20"><Expand v-if="isMobile || isCollapsed" /><Fold v-else /></el-icon>
          </button>
          <span class="header-section">师生服务</span>
          <span class="header-divider" aria-hidden="true">/</span>
          <h1 class="header-title">{{ route.meta.title || '拾光寻物' }}</h1>
        </div>

        <div class="header-right">
          <template v-if="userStore.isLoggedIn">
            <NotifyBell />
            <el-dropdown @command="handleUserCommand" trigger="click">
              <button type="button" class="user-info" aria-label="账号菜单">
                <el-avatar :size="32" :src="avatarUrl"><el-icon><User /></el-icon></el-avatar>
                <span class="username">{{ userStore.user?.nickname || userStore.user?.username }}</span>
                <el-icon class="dropdown-icon"><ArrowDown /></el-icon>
              </button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile"><el-icon><User /></el-icon>个人中心</el-dropdown-item>
                  <el-dropdown-item command="message"><el-icon><Bell /></el-icon>消息中心</el-dropdown-item>
                  <el-dropdown-item divided command="publish-mine"><el-icon><Tickets /></el-icon>我的发布</el-dropdown-item>
                  <el-dropdown-item command="my-match"><el-icon><Aim /></el-icon>我的匹配</el-dropdown-item>
                  <el-dropdown-item command="claim-center"><el-icon><Stamp /></el-icon>认领中心</el-dropdown-item>
                  <el-dropdown-item divided command="thanks-wall"><el-icon><Present /></el-icon>感谢墙</el-dropdown-item>
                  <el-dropdown-item command="notice"><el-icon><Notification /></el-icon>公告与通知</el-dropdown-item>
                  <el-dropdown-item command="guide"><el-icon><Reading /></el-icon>办事指南</el-dropdown-item>
                  <el-dropdown-item divided command="logout"><el-icon><SwitchButton /></el-icon>退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button text class="register-btn" @click="router.push('/register')">注册</el-button>
            <el-button type="primary" @click="router.push('/login')">登录</el-button>
          </template>
        </div>
      </header>

      <main class="user-main" :class="{ 'is-fullbleed': isFullBleed }">
        <div class="main-content" :class="{ 'is-fullbleed': isFullBleed }">
          <router-view v-slot="{ Component, route: viewRoute }">
            <transition name="fade" mode="out-in">
              <component :is="Component" :key="viewRoute.path" />
            </transition>
          </router-view>
        </div>
        <footer v-if="!isFullBleed" class="user-footer">© 2026 拾光寻物 · 校园失物招领平台</footer>
      </main>
    </div>

    <FloatAssistant />
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useWindowSize } from '@vueuse/core'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { formatAvatarUrl } from '@/utils/url'
import { useIsMobile } from '@/composables/useResponsive'
import UserNavigation from '@/components/layout/UserNavigation.vue'
import NotifyBell from '@/components/common/NotifyBell.vue'
import FloatAssistant from '@/components/assistant/FloatAssistant.vue'
import {
  Aim, ArrowDown, Bell, Expand, Fold, Notification,
  Present, Reading, Stamp, SwitchButton, Tickets, User
} from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const isMobile = useIsMobile()
const { width: viewportWidth } = useWindowSize()
const isCollapsed = ref(false)
const mobileOpen = ref(false)
const isFullBleed = computed(() => !!route.meta.fullBleed)
const avatarUrl = computed(() => formatAvatarUrl(userStore.user?.avatar))
const toggleLabel = computed(() => isMobile.value ? '打开导航' : isCollapsed.value ? '展开侧边栏' : '收起侧边栏')

const toggleSidebar = () => {
  if (isMobile.value) mobileOpen.value = !mobileOpen.value
  else isCollapsed.value = !isCollapsed.value
}

watch(() => route.fullPath, () => { mobileOpen.value = false })
watch(isMobile, () => { mobileOpen.value = false })

const accountRoutes = {
  message: '/message',
  profile: '/profile',
  'publish-mine': '/profile/publish',
  'my-match': '/match',
  'claim-center': '/claim',
  'thanks-wall': '/thanks-wall',
  notice: '/notice',
  guide: '/guide'
}

const handleUserCommand = (command) => {
  if (command === 'logout') {
    userStore.logout()
    router.push('/login')
  } else if (accountRoutes[command]) {
    router.push(accountRoutes[command])
  }
}
</script>

<style scoped>
.user-layout {
  --user-sidebar-width: 224px;
  display: flex;
  height: 100vh;
  height: 100dvh;
  overflow: hidden;
  background: var(--lf-bg);
}
.user-layout.is-collapsed { --user-sidebar-width: 64px; }

.user-sidebar {
  width: var(--user-sidebar-width);
  flex-shrink: 0;
  border-right: 1px solid var(--lf-border-light);
  transition: width var(--lf-transition);
}

.user-workspace {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.user-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 72px;
  padding: 0 28px;
  flex-shrink: 0;
  background: #fff;
  border-bottom: 1px solid var(--lf-border-light);
}
.header-left,
.header-right { display: flex; align-items: center; gap: 16px; }
.header-left { min-width: 0; }
.header-right { flex-shrink: 0; gap: 12px; }
.header-right :deep(.el-button + .el-button) { margin-left: 0; }

.menu-toggle {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  width: 34px;
  height: 34px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  background: #fff;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: color var(--lf-transition), background-color var(--lf-transition);
}
.menu-toggle:hover { color: var(--lf-primary); background: var(--lf-primary-bg); }
.menu-toggle:focus-visible,
.user-info:focus-visible { outline: 2px solid var(--lf-primary); outline-offset: 3px; }
.header-section { font-size: 13px; color: var(--lf-text-muted); white-space: nowrap; }
.header-divider { color: var(--lf-border); }
.header-title {
  min-width: 0;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 5px 8px;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  font: inherit;
  color: var(--lf-text-secondary);
  cursor: pointer;
}
.user-info:hover { background: var(--lf-bg); }
.username { max-width: 140px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.dropdown-icon { font-size: 12px; color: var(--lf-text-muted); }

.user-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  overflow-y: auto;
  container: user-content / inline-size;
}
.main-content {
  width: 100%;
  max-width: 1440px;
  margin: 0 auto;
  padding: 28px;
  flex: 1 0 auto;
  min-width: 0;
}
.user-footer {
  flex-shrink: 0;
  padding: 16px 20px;
  text-align: center;
  font-size: 12px;
  color: var(--lf-text-muted);
}
.user-main.is-fullbleed { overflow: hidden; }
.main-content.is-fullbleed {
  flex: 1;
  min-height: 0;
  max-width: none;
  height: 100%;
  padding: 0;
}
.mobile-navigation { height: 100%; }
.fade-enter-active,
.fade-leave-active { transition: opacity var(--lf-transition); }
.fade-enter-from,
.fade-leave-to { opacity: 0; }

@media (max-width: 1100px) {
  .user-header { padding: 0 20px; }
  .main-content { padding: 20px; }
}
@media (max-width: 768px) {
  .user-header { height: 60px; padding: 0 16px; gap: 12px; }
  .header-left { gap: 10px; }
  .header-right { gap: 8px; }
  .header-section,
  .header-divider,
  .username { display: none; }
  .user-info { padding: 4px; gap: 5px; }
  .main-content { padding: 16px; }
  .main-content.is-fullbleed { padding: 0; }
}
@media (prefers-reduced-motion: reduce) {
  .user-sidebar,
  .fade-enter-active,
  .fade-leave-active { transition: none; }
}
</style>

<style>
.user-navigation-drawer .el-drawer__body { padding: 0; overflow: hidden; }
</style>
