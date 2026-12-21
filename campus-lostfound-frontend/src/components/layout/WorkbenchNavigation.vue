<template>
  <div class="workbench-navigation" :class="{ 'is-collapsed': collapsed }">
    <div class="navigation-brand">
      <router-link :to="homePath" class="brand-link" :aria-label="roleTitle + '首页'" @click="emit('navigate')">
        <span class="brand-icon">
          <BrandLogo :size="32" />
        </span>
        <span v-if="!collapsed" class="brand-copy">
          <strong>拾光寻物</strong>
          <small>{{ roleTitle }}</small>
        </span>
      </router-link>
      <button v-if="closable" type="button" class="close-navigation" aria-label="关闭导航" @click="emit('close')">
        <el-icon :size="19"><Close /></el-icon>
      </button>
    </div>

    <nav class="navigation-scroll" :aria-label="roleTitle + '导航'">
      <section v-for="group in menuGroups" :key="group.title" class="navigation-group">
        <h2 v-if="!collapsed" class="navigation-group-title">{{ group.title }}</h2>
        <el-tooltip
          v-for="item in group.items"
          :key="item.path"
          :content="item.title"
          :disabled="!collapsed"
          :trigger="['hover', 'focus']"
          :trigger-keys="[]"
          placement="right"
        >
          <router-link
            :to="item.path"
            class="workbench-nav-item"
            :class="{ 'is-active': isActive(item.path) }"
            :aria-label="item.title"
            :aria-current="isActive(item.path) ? 'page' : undefined"
            @click="emit('navigate')"
          >
            <el-icon :size="18"><component :is="item.icon" /></el-icon>
            <span v-if="!collapsed">{{ item.title }}</span>
          </router-link>
        </el-tooltip>
      </section>
    </nav>

    <div class="navigation-footer" :aria-label="role === 'staff' ? '工作人员' : '管理员'">
      <span class="role-icon"><el-icon :size="17"><User /></el-icon></span>
      <div v-if="!collapsed" class="role-copy">
        <span>{{ role === 'staff' ? '工作人员' : '管理员' }}</span>
        <small>校园失物招领服务</small>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import BrandLogo from '@/components/common/BrandLogo.vue'
import {
  Avatar, Box, ChatDotRound, Close, Collection, DataAnalysis, DocumentChecked,
  Notification, Odometer, Operation, Postcard, Promotion, Stamp, Tickets, User
} from '@element-plus/icons-vue'

const props = defineProps({
  role: { type: String, required: true, validator: (value) => ['staff', 'admin'].includes(value) },
  collapsed: { type: Boolean, default: false },
  closable: { type: Boolean, default: false }
})
const emit = defineEmits(['navigate', 'close'])
const route = useRoute()
const roleTitle = computed(() => props.role === 'staff' ? '招领处工作台' : '平台管理端')
const homePath = computed(() => '/' + props.role + '/dashboard')

const navigation = {
  staff: [
    { title: '工作概览', items: [
      { path: '/staff/dashboard', title: '招领处看板', icon: Odometer }
    ] },
    { title: '实物管理', items: [
      { path: '/staff/inbound', title: '实物入库', icon: Box },
      { path: '/staff/depot', title: '物品台账', icon: Collection },
      { path: '/staff/found', title: '招领信息管理', icon: Tickets }
    ] },
    { title: '认领与核验', items: [
      { path: '/staff/claim-audit', title: '认领审核', icon: Stamp },
      { path: '/staff/credential', title: '证件核验记录', icon: Postcard }
    ] },
    { title: '工作服务', items: [
      { path: '/staff/notice', title: '招领处通知', icon: Promotion },
      { path: '/staff/profile', title: '个人资料', icon: User }
    ] }
  ],
  admin: [
    { title: '工作概览', items: [
      { path: '/admin/dashboard', title: '数据看板', icon: Odometer }
    ] },
    { title: '审核与运营', items: [
      { path: '/admin/audit', title: '内容审核', icon: DocumentChecked },
      { path: '/admin/arbitration', title: '认领仲裁', icon: Stamp },
      { path: '/admin/notice', title: '公告管理', icon: Notification },
      { path: '/admin/thanks', title: '感谢墙运营', icon: ChatDotRound },
      { path: '/admin/recognition', title: 'AI 识别统计', icon: DataAnalysis }
    ] },
    { title: '系统管理', items: [
      { path: '/admin/users', title: '用户管理', icon: User },
      { path: '/admin/dict', title: '字典与参数', icon: Operation },
      { path: '/admin/profile', title: '个人资料', icon: Avatar }
    ] }
  ]
}
const menuGroups = computed(() => navigation[props.role])
const isActive = (path) => route.path === path || route.path.startsWith(path + '/')
</script>

<style scoped>
.workbench-navigation {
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
  color: var(--lf-text);
  text-decoration: none;
}
.brand-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  flex-shrink: 0;
}
.brand-copy { display: flex; flex-direction: column; line-height: 1.5; white-space: nowrap; }
.brand-copy strong { font-size: 18px; font-weight: 650; }
.brand-copy small { font-size: 11px; color: var(--lf-text-muted); }

.close-navigation {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  width: 32px;
  height: 32px;
  margin-left: auto;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  color: var(--lf-text-secondary);
  cursor: pointer;
}
.close-navigation:hover { background: var(--lf-bg); }
.navigation-scroll { flex: 1; min-height: 0; overflow-y: auto; padding: 16px 10px; scrollbar-width: thin; }
.navigation-group + .navigation-group { margin-top: 18px; }
.navigation-group-title {
  padding: 0 12px 8px;
  font-size: 11px;
  font-weight: 400;
  line-height: 20px;
  letter-spacing: 1px;
  color: var(--lf-text-muted);
}
.workbench-nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 40px;
  margin-bottom: 4px;
  padding: 8px 12px;
  border-radius: var(--lf-radius);
  color: var(--lf-text-secondary);
  font-size: 14px;
  line-height: 24px;
  text-decoration: none;
  white-space: nowrap;
  transition: color var(--lf-transition), background-color var(--lf-transition);
}
.workbench-nav-item .el-icon { flex-shrink: 0; }
.workbench-nav-item:hover { color: var(--lf-primary); background: var(--lf-bg); }
.workbench-nav-item.is-active { color: var(--lf-primary); background: var(--lf-primary-bg); font-weight: 600; }
.navigation-footer {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 72px;
  flex-shrink: 0;
  padding: 14px 20px;
  border-top: 1px solid var(--lf-border-light);
}
.role-icon { display: flex; align-items: center; justify-content: center; width: 32px; height: 32px; flex-shrink: 0; background: var(--lf-bg); border-radius: var(--lf-radius); color: var(--lf-text-muted); }
.role-copy { display: flex; flex-direction: column; font-size: 12px; line-height: 1.6; color: var(--lf-text-secondary); }
.role-copy small { font-size: 11px; color: var(--lf-text-muted); }
.is-collapsed .navigation-brand { padding: 0 15px; }
.is-collapsed .navigation-scroll { padding: 16px 6px; }
.is-collapsed .navigation-group + .navigation-group { margin-top: 12px; padding-top: 12px; border-top: 1px solid var(--lf-border-light); }
.is-collapsed .workbench-nav-item { justify-content: center; padding: 8px 0; }
.is-collapsed .navigation-footer { padding: 14px 15px; }
.brand-link:focus-visible,
.close-navigation:focus-visible,
.workbench-nav-item:focus-visible { outline: 2px solid var(--lf-primary); outline-offset: 2px; }
</style>
