<template>
  <div class="user-navigation" :class="{ 'is-collapsed': collapsed }">
    <div class="navigation-brand">
      <router-link to="/" class="brand-link" aria-label="拾光寻物首页" @click="emit('navigate')">
        <span class="brand-icon"><BrandLogo :size="32" /></span>
        <span v-if="!collapsed" class="brand-copy">
          <strong>拾光寻物</strong>
          <small>校园失物招领平台</small>
        </span>
      </router-link>
      <button v-if="closable" type="button" class="close-navigation" aria-label="关闭导航" @click="emit('close')">
        <el-icon :size="19"><Close /></el-icon>
      </button>
    </div>

    <nav class="navigation-scroll" aria-label="用户导航">
      <el-menu
        ref="navigationMenu"
        :default-active="activeMenu"
        :default-openeds="openMenus"
        :collapse="collapsed"
        :collapse-transition="false"
        class="sidebar-menu"
        router
        @select="emit('navigate')"
      >
        <el-menu-item-group v-for="group in menuGroups" :key="group.title" :title="group.title">
          <template v-for="item in group.items" :key="item.path">
            <el-sub-menu
              v-if="item.children"
              :index="item.path"
              :aria-label="item.title"
              tabindex="0"
              popper-class="user-publish-popup"
              @keydown="handlePublishKeydown"
            >
              <template #title>
                <el-icon><component :is="item.icon" /></el-icon>
                <span>{{ item.title }}</span>
              </template>
              <el-menu-item
                v-for="child in item.children"
                :key="child.path"
                :index="child.path"
                :aria-label="child.title"
                tabindex="0"
                @keydown="handleItemKeydown"
              >
                {{ child.title }}
              </el-menu-item>
            </el-sub-menu>
            <el-menu-item
              v-else
              :index="item.path"
              :aria-label="item.title"
              tabindex="0"
              @keydown="handleItemKeydown"
            >
              <el-icon><component :is="item.icon" /></el-icon>
              <template #title>{{ item.title }}</template>
            </el-menu-item>
          </template>
        </el-menu-item-group>
      </el-menu>
    </nav>

    <div v-if="!collapsed" class="navigation-footer">
      <span class="footer-dot" />
      让遗失有归处，让善意有回响
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, ref } from 'vue'
import { useRoute } from 'vue-router'
import BrandLogo from '@/components/common/BrandLogo.vue'
import {
  Aim, Bell, Box, ChatDotRound, Close, EditPen, House,
  Notification, Present, Reading, Search, Stamp, User
} from '@element-plus/icons-vue'

const props = defineProps({
  collapsed: { type: Boolean, default: false },
  closable: { type: Boolean, default: false }
})
const emit = defineEmits(['navigate', 'close'])
const route = useRoute()
const navigationMenu = ref(null)

const closePublishMenu = () => {
  navigationMenu.value?.close('/publish')
  navigationMenu.value?.$el.querySelector('.el-sub-menu')?.focus()
}

// Element Plus 的纵向菜单不初始化键盘处理，保留其路由和点击行为并补齐键盘入口。
const handleItemKeydown = (event) => {
  if (event.target !== event.currentTarget) return
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    event.stopPropagation()
    event.currentTarget.click()
  } else if (['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(event.key)) {
    event.preventDefault()
    event.stopPropagation()
    const items = [...event.currentTarget.closest('.el-menu').querySelectorAll('[role="menuitem"]')]
      .filter((item) => item.getClientRects().length)
    const current = items.indexOf(event.currentTarget)
    const next = event.key === 'Home' ? 0 : event.key === 'End' ? items.length - 1
      : (current + (event.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length
    items[next]?.focus()
  } else if (event.key === 'Escape' && event.currentTarget.closest('.el-sub-menu, .user-publish-popup')) {
    event.preventDefault()
    event.stopPropagation()
    closePublishMenu()
  }
}

const handlePublishKeydown = async (event) => {
  if (event.target !== event.currentTarget) return
  if (['Enter', ' ', 'ArrowRight', 'ArrowDown'].includes(event.key)) {
    event.preventDefault()
    event.stopPropagation()
    const opening = ['ArrowRight', 'ArrowDown'].includes(event.key) || !event.currentTarget.classList.contains('is-opened')
    navigationMenu.value?.[opening ? 'open' : 'close']('/publish')
    if (opening && (props.collapsed || ['ArrowRight', 'ArrowDown'].includes(event.key))) {
      await nextTick()
      const container = props.collapsed ? document.querySelector('.user-publish-popup') : navigationMenu.value?.$el.querySelector('.el-sub-menu')
      container?.querySelector('.el-menu-item')?.focus()
    }
  } else if (['Escape', 'ArrowLeft'].includes(event.key) && event.currentTarget.classList.contains('is-opened')) {
    event.preventDefault()
    event.stopPropagation()
    closePublishMenu()
  } else if (['ArrowUp', 'Home', 'End'].includes(event.key)) {
    handleItemKeydown(event)
  }
}

const menuGroups = [
  {
    title: '寻物与招领',
    items: [
      { path: '/', title: '首页', icon: House },
      { path: '/found', title: '招领大厅', icon: Box },
      { path: '/lost', title: '寻物大厅', icon: Search },
      { path: '/thanks-wall', title: '感谢墙', icon: Present }
    ]
  },
  {
    title: '我的事务',
    items: [
      {
        path: '/publish', title: '发布中心', icon: EditPen,
        children: [
          { path: '/publish/found', title: '拾获招领' },
          { path: '/publish/lost', title: '寻物启事' }
        ]
      },
      { path: '/match', title: '我的匹配', icon: Aim },
      { path: '/claim', title: '认领中心', icon: Stamp },
      { path: '/message', title: '消息中心', icon: Bell },
      { path: '/profile', title: '个人中心', icon: User }
    ]
  },
  {
    title: '校园服务',
    items: [
      { path: '/assistant', title: '寻物智能体', icon: ChatDotRound },
      { path: '/notice', title: '公告与通知', icon: Notification },
      { path: '/guide', title: '办事指南', icon: Reading }
    ]
  }
]

const activeMenu = computed(() => {
  const path = route.path
  return ['/found', '/lost', '/profile', '/notice'].find(
    (parent) => path === parent || path.startsWith(parent + '/')
  ) || path
})

const openMenus = computed(() => route.path.startsWith('/publish/') ? ['/publish'] : [])
</script>

<style scoped>
.user-navigation {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  background: #fff;
}

.navigation-brand {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 72px;
  flex-shrink: 0;
  padding: 0 20px;
  border-bottom: 1px solid var(--lf-border-light);
}

.brand-link {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  text-decoration: none;
  color: var(--lf-text);
}

.brand-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  width: 32px;
  height: 32px;
}

.brand-copy {
  display: flex;
  flex-direction: column;
  white-space: nowrap;
  line-height: 1.5;
}
.brand-copy strong { font-size: 18px; font-weight: 650; }
.brand-copy small { font-size: 11px; color: var(--lf-text-muted); }

.close-navigation {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  margin-left: auto;
  flex-shrink: 0;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  color: var(--lf-text-secondary);
  cursor: pointer;
}
.close-navigation:hover { background: var(--lf-bg); }

.navigation-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 16px 10px;
  scrollbar-width: thin;
}

.sidebar-menu {
  width: 100%;
  border-right: none;
  --el-menu-item-height: 40px;
  --el-menu-sub-item-height: 38px;
  --el-menu-base-level-padding: 12px;
  --el-menu-text-color: var(--lf-text-secondary);
  --el-menu-active-color: var(--lf-primary);
  --el-menu-hover-bg-color: var(--lf-bg);
}
.sidebar-menu :deep(.el-menu-item-group + .el-menu-item-group) { margin-top: 18px; }
.sidebar-menu :deep(.el-menu-item-group__title) {
  padding: 0 12px 8px;
  font-size: 11px;
  color: var(--lf-text-muted);
  letter-spacing: 1px;
  line-height: 20px;
}
.sidebar-menu :deep(.el-menu-item),
.sidebar-menu :deep(.el-sub-menu__title) {
  border-radius: var(--lf-radius);
  margin-bottom: 4px;
  transition: color var(--lf-transition), background-color var(--lf-transition);
}
.sidebar-menu :deep(.el-icon) { font-size: 18px; }
.sidebar-menu :deep(.el-menu-item.is-active) {
  background: var(--lf-primary-bg);
  font-weight: 600;
}
.sidebar-menu :deep(.el-sub-menu.is-active > .el-sub-menu__title) { color: var(--lf-primary); }
.sidebar-menu :deep(.el-sub-menu .el-menu-item) { min-width: 0; }

.navigation-footer {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  flex-shrink: 0;
  min-height: 52px;
  padding: 12px;
  border-top: 1px solid var(--lf-border-light);
  font-size: 11px;
  color: var(--lf-text-muted);
  white-space: nowrap;
}
.footer-dot { width: 5px; height: 5px; border-radius: 50%; background: var(--lf-primary); }
.is-collapsed .navigation-brand { padding: 0 16px; }
.is-collapsed .navigation-scroll { padding: 16px 6px; }
.is-collapsed .sidebar-menu :deep(.el-menu-item-group__title) { display: none; }
.is-collapsed .sidebar-menu :deep(.el-menu-item-group + .el-menu-item-group) {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--lf-border-light);
}
.is-collapsed .sidebar-menu :deep(.el-menu-item),
.is-collapsed .sidebar-menu :deep(.el-sub-menu__title),
.is-collapsed .sidebar-menu :deep(.el-menu-tooltip__trigger) {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
}
.is-collapsed .sidebar-menu :deep(.el-icon) { margin-right: 0; }
.brand-link:focus-visible,
.close-navigation:focus-visible { outline: 2px solid var(--lf-primary); outline-offset: 3px; }
.sidebar-menu :deep(.el-menu-item:focus-visible),
.sidebar-menu :deep(.el-sub-menu:focus-visible > .el-sub-menu__title) {
  outline: 2px solid var(--lf-primary);
  outline-offset: -2px;
}
.sidebar-menu :deep(.el-sub-menu:focus-visible) { outline: none; }
</style>

<style>
.user-publish-popup .el-menu-item:focus-visible {
  outline: 2px solid var(--lf-primary);
  outline-offset: -2px;
}
</style>
