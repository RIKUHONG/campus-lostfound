<template>
  <div class="pa-pane">
    <header class="pane-head">
      <div class="pane-head__main">
        <h2 class="pane-head__title">资料与密码</h2>
        <p class="pane-head__sub text-muted">
          基本资料与师生身份档案合并维护，档案信息用于认领核验与归还约定；修改密码需验证当前密码
        </p>
      </div>
    </header>

    <SharedProfile embedded />
  </div>
</template>

<script setup>
import SharedProfile from '@/views/common/Profile.vue'

/**
 * 个人中心 - 资料与密码：复用三端共用的资料页（embedded 模式隐藏页头）
 */
</script>

<style scoped>
.pa-pane {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.pane-head {
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.pane-head__title {
  font-size: 18px;
  font-weight: 600;
  color: var(--lf-text);
}

.pane-head__sub {
  margin-top: 4px;
  font-size: 12.5px;
  max-width: 620px;
}

@media (max-width: 768px) {
  .pane-head__sub {
    max-width: none;
  }
}
</style>
