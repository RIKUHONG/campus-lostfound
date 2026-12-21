<template>
  <div class="profile-center">
    <!-- 左侧：用户摘要 + 导航（移动端折叠为顶部横向 tab） -->
    <aside class="pc-aside">
      <div class="pc-user">
        <el-avatar :size="46" :src="avatarUrl">
          <el-icon :size="20"><User /></el-icon>
        </el-avatar>
        <div class="pc-user__main">
          <span class="pc-user__name">{{ userStore.user?.nickname || userStore.user?.username }}</span>
          <span class="pc-user__role" :style="{ color: meta.color, background: meta.bg, borderColor: meta.border }">
            {{ meta.label }}
          </span>
        </div>
      </div>

      <nav class="pc-nav">
        <router-link
          v-for="item in navItems"
          :key="item.to"
          :to="item.to"
          class="pc-nav__item"
          :class="{ 'is-active': isActive(item) }"
        >
          <el-icon :size="16"><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="pc-foot">
        <router-link to="/message" class="pc-foot__link">
          <el-icon :size="14"><Bell /></el-icon>消息中心
        </router-link>
        <router-link to="/thanks-wall" class="pc-foot__link">
          <el-icon :size="14"><Present /></el-icon>感谢墙
        </router-link>
        <button type="button" class="pc-foot__link is-logout" @click="handleLogout">
          <el-icon :size="14"><SwitchButton /></el-icon>退出登录
        </button>
      </div>
    </aside>

    <!-- 右侧：子页内容 -->
    <div class="pc-body">
      <router-view v-slot="{ Component, route }">
        <transition name="pc-fade" mode="out-in">
          <component :is="Component" :key="route.path" />
        </transition>
      </router-view>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import {
  Bell,
  Present,
  SwitchButton,
  Tickets,
  User,
  LocationInformation
} from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { roleMeta } from '@/utils/role'
import { formatAvatarUrl } from '@/utils/url'

/**
 * 个人中心（用户端）：左侧摘要导航 + 右侧内容的双栏布局
 * 子页：我的发布 / 我的感谢 / 资料与密码 / 领取地址
 */
const router = useRouter()
const userStore = useUserStore()

const navItems = [
  { to: '/profile/publish', label: '我的发布', icon: Tickets, prefix: '/profile/publish' },
  { to: '/profile/thanks', label: '我的感谢', icon: Present, prefix: '/profile/thanks' },
  { to: '/profile/account', label: '资料与密码', icon: User, prefix: '/profile/account' },
  { to: '/profile/address', label: '领取地址', icon: LocationInformation, prefix: '/profile/address' }
]

const meta = computed(() => roleMeta(userStore.user?.role))
const avatarUrl = computed(() => formatAvatarUrl(userStore.user?.avatar))

const isActive = (item) => router.currentRoute.value.path.startsWith(item.prefix)

const handleLogout = async () => {
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped>
.profile-center {
  display: grid;
  grid-template-columns: 228px minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}

/* 左侧栏 */
.pc-aside {
  position: sticky;
  top: 12px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 16px 12px;
}

.pc-user {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 2px 6px 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.pc-user__main {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 0;
}

.pc-user__name {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pc-user__role {
  width: fit-content;
  padding: 0 9px;
  border: 1px solid;
  border-radius: 999px;
  font-size: 11.5px;
  line-height: 19px;
}

.pc-nav {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.pc-nav__item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 10px;
  border-radius: var(--lf-radius);
  font-size: 14px;
  color: var(--lf-text-secondary);
  text-decoration: none;
  transition: background-color var(--lf-transition), color var(--lf-transition);
}

.pc-nav__item:hover {
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
}

.pc-nav__item.is-active {
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
  font-weight: 600;
}

.pc-foot {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding-top: 12px;
  border-top: 1px solid var(--lf-border-light);
}

.pc-foot__link {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 10px;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  font-size: 13px;
  color: var(--lf-text-muted);
  text-decoration: none;
  cursor: pointer;
  text-align: left;
  transition: background-color var(--lf-transition), color var(--lf-transition);
}

.pc-foot__link:hover {
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
}

.pc-foot__link.is-logout:hover {
  color: #c0402f;
  background: rgba(192, 64, 47, 0.06);
}

/* 内容切换动效 */
.pc-fade-enter-active,
.pc-fade-leave-active {
  transition: opacity 0.18s ease-out;
}

.pc-fade-enter-from,
.pc-fade-leave-to {
  opacity: 0;
}

/* 移动端：左栏折叠为顶部横向 tab，摘要信息内联 */
@media (max-width: 768px) {
  .profile-center {
    grid-template-columns: 1fr;
    gap: 12px;
  }

  .pc-aside {
    position: sticky;
    top: 0;
    z-index: 10;
    flex-direction: column;
    gap: 0;
    padding: 10px 12px;
  }

  .pc-user {
    padding: 0 2px 10px;
  }

  .pc-nav {
    flex-direction: row;
    overflow-x: auto;
    padding-bottom: 2px;
    scrollbar-width: none;
  }

  .pc-nav::-webkit-scrollbar {
    display: none;
  }

  .pc-nav__item {
    flex-shrink: 0;
    padding: 7px 13px;
    font-size: 13.5px;
    border: 1px solid var(--lf-border-light);
    border-radius: 999px;
  }

  .pc-nav__item.is-active {
    border-color: rgba(37, 99, 235, 0.35);
  }

  .pc-foot {
    display: none;
  }
}
</style>
