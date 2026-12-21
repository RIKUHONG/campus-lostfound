<template>
  <div class="workbench-layout" :class="[role + '-layout', { 'is-collapsed': isCollapsed && !isMobile }]">
    <aside v-if="!isMobile" :id="role + '-desktop-navigation'" class="workbench-sidebar" :class="role + '-sidebar'">
      <WorkbenchNavigation :role="role" :collapsed="isCollapsed" />
    </aside>

    <el-drawer
      v-if="isMobile"
      v-model="mobileOpen"
      direction="ltr"
      :size="Math.min(288, viewportWidth * 0.88)"
      :with-header="false"
      :append-to-body="true"
      class="workbench-navigation-drawer"
      :aria-label="roleTitle + '导航'"
    >
      <div :id="role + '-mobile-navigation'" class="mobile-navigation">
        <WorkbenchNavigation :role="role" closable @navigate="mobileOpen = false" @close="mobileOpen = false" />
      </div>
    </el-drawer>

    <div class="workbench-workspace">
      <header class="workbench-header" :class="role + '-header'">
        <div class="header-left">
          <button
            type="button"
            class="menu-toggle"
            :aria-label="toggleLabel"
            :title="toggleLabel"
            :aria-expanded="isMobile ? mobileOpen : !isCollapsed"
            :aria-controls="role + (isMobile ? '-mobile-navigation' : '-desktop-navigation')"
            @click="toggleSidebar"
          >
            <el-icon :size="20"><Expand v-if="isMobile || isCollapsed" /><Fold v-else /></el-icon>
          </button>
          <router-link :to="'/' + role + '/dashboard'" class="header-section">{{ roleTitle }}</router-link>
          <span class="header-divider" aria-hidden="true">/</span>
          <h1 class="header-title">{{ route.meta.title || roleTitle }}</h1>
        </div>

        <div class="header-right">
          <div v-if="role === 'admin'" class="header-tools">
            <button type="button" class="tool-button" aria-label="刷新页面" title="刷新页面" @click="refreshPage">
              <el-icon :size="17"><Refresh /></el-icon>
            </button>
            <button
              v-if="isFullscreenSupported"
              type="button"
              class="tool-button"
              :aria-label="isFullscreen ? '退出全屏' : '全屏显示'"
              :title="isFullscreen ? '退出全屏' : '全屏显示'"
              @click="toggleFullscreen"
            >
              <el-icon :size="17"><FullScreen /></el-icon>
            </button>
          </div>
          <el-dropdown v-if="role === 'admin'" class="mobile-tools" trigger="click" @command="handleToolCommand">
            <button type="button" class="tool-button" aria-label="更多操作" title="更多操作">
              <el-icon :size="18"><MoreFilled /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="refresh"><el-icon><Refresh /></el-icon>刷新页面</el-dropdown-item>
                <el-dropdown-item v-if="isFullscreenSupported" command="fullscreen">
                  <el-icon><FullScreen /></el-icon>{{ isFullscreen ? '退出全屏' : '全屏显示' }}
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <NotifyBell />
          <el-dropdown @command="handleUserCommand" trigger="click">
            <button type="button" class="user-info" aria-label="账号菜单">
              <el-avatar :size="32" :src="avatarUrl"><el-icon><User /></el-icon></el-avatar>
              <span class="username">{{ userStore.user?.nickname || userStore.user?.username }}</span>
              <el-icon class="dropdown-icon"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="message"><el-icon><Bell /></el-icon>消息中心</el-dropdown-item>
                <el-dropdown-item command="profile"><el-icon><User /></el-icon>个人资料</el-dropdown-item>
                <el-dropdown-item divided command="logout"><el-icon><SwitchButton /></el-icon>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main ref="mainElement" class="workbench-main" :class="role + '-main'">
        <div class="workbench-content main-content">
          <router-view v-slot="{ Component, route: viewRoute }">
            <transition name="workbench-fade" mode="out-in">
              <component :is="Component" :key="viewRoute.path" />
            </transition>
          </router-view>
        </div>
        <footer class="workbench-footer" :class="role + '-footer'">© 2026 拾光寻物 · {{ roleTitle }}</footer>
      </main>
    </div>

    <FloatAssistant />
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useFullscreen, useWindowSize } from '@vueuse/core'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { formatAvatarUrl } from '@/utils/url'
import { useIsMobile } from '@/composables/useResponsive'
import WorkbenchNavigation from '@/components/layout/WorkbenchNavigation.vue'
import NotifyBell from '@/components/common/NotifyBell.vue'
import FloatAssistant from '@/components/assistant/FloatAssistant.vue'
import { ArrowDown, Bell, Expand, Fold, FullScreen, MoreFilled, Refresh, SwitchButton, User } from '@element-plus/icons-vue'

const props = defineProps({
  role: { type: String, required: true, validator: (value) => ['staff', 'admin'].includes(value) }
})
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const isMobile = useIsMobile()
const { width: viewportWidth } = useWindowSize()
const { isFullscreen, isSupported: isFullscreenSupported, toggle: toggleNativeFullscreen } = useFullscreen()
const isCollapsed = ref(false)
const mobileOpen = ref(false)
const mainElement = ref(null)
const roleTitle = computed(() => props.role === 'staff' ? '招领处工作台' : '平台管理端')
const avatarUrl = computed(() => formatAvatarUrl(userStore.user?.avatar))
const toggleLabel = computed(() => isMobile.value ? '打开导航' : isCollapsed.value ? '展开侧边栏' : '收起侧边栏')

const toggleSidebar = () => {
  if (isMobile.value) mobileOpen.value = !mobileOpen.value
  else isCollapsed.value = !isCollapsed.value
}

watch(() => route.fullPath, () => {
  mobileOpen.value = false
  if (mainElement.value) mainElement.value.scrollTop = 0
})
watch(isMobile, () => { mobileOpen.value = false })

const handleUserCommand = (command) => {
  if (command === 'message') router.push('/message')
  else if (command === 'profile') router.push('/' + props.role + '/profile')
  else if (command === 'logout') {
    userStore.logout()
    router.push('/login')
  }
}
const refreshPage = () => window.location.reload()
const toggleFullscreen = async () => {
  try {
    await toggleNativeFullscreen()
  } catch {
    ElMessage.info('当前浏览器暂不支持全屏显示')
  }
}
const handleToolCommand = (command) => {
  if (command === 'refresh') refreshPage()
  else if (command === 'fullscreen') toggleFullscreen()
}
</script>

<style scoped>
.workbench-layout {
  --workbench-sidebar-width: 224px;
  display: flex;
  height: 100vh;
  height: 100dvh;
  overflow: hidden;
  background: var(--lf-bg);
}
.workbench-layout.is-collapsed { --workbench-sidebar-width: 64px; }
.workbench-sidebar {
  width: var(--workbench-sidebar-width);
  flex-shrink: 0;
  border-right: 1px solid var(--lf-border-light);
  transition: width var(--lf-transition);
}
.workbench-workspace {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}
.workbench-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 72px;
  padding: 0 24px;
  flex-shrink: 0;
  border-bottom: 1px solid var(--lf-border-light);
  background: #fff;
}
.header-left,
.header-right { display: flex; align-items: center; gap: 16px; }
.header-left { min-width: 0; }
.header-right { flex-shrink: 0; gap: 12px; }
.menu-toggle,
.tool-button {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  background: #fff;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: color var(--lf-transition), background-color var(--lf-transition);
}
.menu-toggle:hover,
.tool-button:hover { color: var(--lf-primary); background: var(--lf-primary-bg); }
.header-section { font-size: 13px; color: var(--lf-text-muted); white-space: nowrap; text-decoration: none; }
.header-section:hover { color: var(--lf-primary); }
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
.header-tools { display: flex; align-items: center; gap: 6px; padding-right: 12px; border-right: 1px solid var(--lf-border-light); }
.mobile-tools { display: none; }
.tool-button { border-color: transparent; }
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
.workbench-main { display: flex; flex: 1; flex-direction: column; min-height: 0; overflow-y: auto; }
.workbench-content { flex: 1 0 auto; min-width: 0; width: 100%; padding: 24px; }
.workbench-footer { flex-shrink: 0; padding: 16px 20px; font-size: 12px; color: var(--lf-text-muted); text-align: center; }
.mobile-navigation { height: 100%; }
.menu-toggle:focus-visible,
.tool-button:focus-visible,
.user-info:focus-visible,
.header-section:focus-visible { outline: 2px solid var(--lf-primary); outline-offset: 3px; }
.workbench-fade-enter-active,
.workbench-fade-leave-active { transition: opacity var(--lf-transition); }
.workbench-fade-enter-from,
.workbench-fade-leave-to { opacity: 0; }
@media (max-width: 1100px) {
  .workbench-header { padding: 0 20px; }
  .workbench-content { padding: 20px; }
}
@media (max-width: 768px) {
  .workbench-header { height: 60px; padding: 0 16px; gap: 12px; }
  .header-left { gap: 10px; }
  .header-right { gap: 8px; }
  .header-section,
  .header-divider,
  .header-tools,
  .username { display: none; }
  .mobile-tools { display: inline-flex; }
  .user-info { padding: 4px; gap: 5px; }
  .workbench-content { padding: 16px; }
}
@media (prefers-reduced-motion: reduce) {
  .workbench-sidebar,
  .workbench-fade-enter-active,
  .workbench-fade-leave-active { transition: none; }
}
</style>

<style>
.workbench-navigation-drawer .el-drawer__body { padding: 0; overflow: hidden; }
</style>
