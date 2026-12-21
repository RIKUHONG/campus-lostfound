<template>
  <div class="auth-page" :class="{ 'is-register': isRegister }">
    <div class="auth-layout">
      <aside class="auth-story">
        <picture>
          <source media="(min-width: 901px)" :srcset="isRegister ? registerScene : loginScene" />
          <img class="story-image" src="data:image/gif;base64,R0lGODlhAQABAAD/ACwAAAAAAQABAAACADs=" alt="" aria-hidden="true" />
        </picture>
        <div class="story-content">
          <router-link to="/" class="auth-logo" aria-label="拾光寻物首页">
            <img class="auth-logo-mark" :src="brandMark" alt="" />
            <span class="auth-logo-copy"><strong>拾光寻物</strong><small>校园失物招领平台</small></span>
          </router-link>

          <div class="story-copy">
            <h2 v-if="isRegister">校园善意相连，<br />失物有处可归。</h2>
            <h2 v-else>寻物线索在此汇聚，<br />校园善意由此相连。</h2>
            <p v-if="isRegister">在这里发布遗失与拾获信息，<br />共同营造互助、友善的校园环境。</p>
            <p v-else>连接校园师生与失物招领，<br />让遗失的物品更快回到主人身边。</p>
          </div>
        </div>
      </aside>

      <main class="auth-main">
        <header class="auth-toolbar">
          <router-link to="/" class="auth-logo mobile-logo" aria-label="拾光寻物首页">
            <img class="auth-logo-mark" :src="brandMark" alt="" />
            <span class="auth-logo-copy"><strong>拾光寻物</strong><small>校园失物招领平台</small></span>
          </router-link>
          <router-link to="/" class="back-home"><el-icon :size="15"><House /></el-icon>返回首页</router-link>
        </header>

        <div class="auth-form-wrap">
          <div class="auth-panel"><slot /></div>
          <p class="auth-copyright">© 2026 拾光寻物 · 校园善意在这里传递</p>
        </div>
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { House } from '@element-plus/icons-vue'
import brandMark from '@/assets/auth/brand-mark-128.png'
import loginScene from '@/assets/auth/login-scene.png'
import registerScene from '@/assets/auth/register-scene.png'

const props = defineProps({
  variant: { type: String, default: 'login', validator: (value) => ['login', 'register'].includes(value) }
})
const isRegister = computed(() => props.variant === 'register')
</script>

<style scoped>
.auth-page {
  --auth-font: "Segoe UI", "Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", sans-serif;
  --auth-ink: #17243b;
  --auth-muted: #64748b;
  --auth-border: #dce4ef;
  min-height: 100vh;
  min-height: 100dvh;
  background: #fff;
  color: var(--auth-ink);
  font-family: var(--auth-font);
  font-size: 14px;
  line-height: 1.6;
  -webkit-font-smoothing: antialiased;
}
.auth-page :deep(button),
.auth-page :deep(input),
.auth-page :deep(.el-form-item__label),
.auth-page :deep(.el-button),
.auth-page :deep(.el-link) { font-family: var(--auth-font); }
.auth-layout {
  display: grid;
  grid-template-columns: 46% minmax(0, 1fr);
  min-height: 100vh;
  min-height: 100dvh;
  max-width: 1800px;
  margin: 0 auto;
}
.auth-story {
  position: relative;
  min-height: 650px;
  margin: 24px 0 24px 24px;
  overflow: hidden;
  border-radius: 10px;
  background: #edf3fb;
}
.story-image { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; object-position: center bottom; }
.story-content { position: relative; z-index: 1; padding: 44px 48px; }
.auth-logo { display: inline-flex; align-items: center; gap: 12px; color: var(--auth-ink); text-decoration: none; }
.auth-logo-mark {
  display: block;
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 10px;
  object-fit: contain;
}
.auth-logo-copy { display: flex; flex-direction: column; line-height: 1.45; }
.auth-logo-copy strong { font-size: 22px; font-weight: 700; letter-spacing: -0.5px; }
.auth-logo-copy small { font-size: 11px; color: #66768e; letter-spacing: 0.3px; }
.story-copy { margin-top: clamp(72px, 10vh, 110px); }
.story-copy h2 { margin: 0; color: #11223e; font-size: clamp(36px, 3.15vw, 48px); line-height: 1.35; font-weight: 700; letter-spacing: -0.8px; }
.story-copy p { margin-top: 24px; color: #5d6d84; font-size: 15px; line-height: 1.9; }
.auth-main { display: flex; flex-direction: column; min-width: 0; padding: 0 clamp(40px, 5.2vw, 88px); }
.auth-toolbar { display: flex; align-items: center; justify-content: flex-end; gap: 16px; min-height: 88px; flex-shrink: 0; }
.mobile-logo { display: none; }
.back-home { display: inline-flex; align-items: center; gap: 7px; padding: 8px 0 8px 8px; font-size: 13px; color: var(--auth-muted); text-decoration: none; white-space: nowrap; }
.back-home:hover { color: #2563eb; }
.auth-form-wrap { display: flex; flex: 1; flex-direction: column; justify-content: center; align-items: center; padding: 24px 0 40px; }
.auth-panel { width: 100%; max-width: 460px; }
.auth-copyright { margin-top: 32px; font-size: 11px; color: #64748b; text-align: center; letter-spacing: 0.2px; }
.auth-page :deep(.auth-header) { margin-bottom: 30px; }
.auth-page :deep(.auth-header)::before { content: ""; display: block; width: 30px; margin-bottom: 20px; border-top: 3px solid #2563eb; border-radius: 2px; }
.auth-page :deep(.auth-title) { margin: 0; color: var(--auth-ink); font-size: 32px; font-weight: 700; line-height: 1.4; letter-spacing: -0.7px; }
.auth-page :deep(.auth-subtitle) { margin-top: 8px; font-size: 13px; line-height: 1.8; color: var(--auth-muted); }
.auth-page :deep(.el-form-item) { margin-bottom: 23px; }
.auth-page :deep(.el-form-item__label) { height: auto; margin-bottom: 9px; padding: 0; line-height: 21px; font-size: 13px; font-weight: 600; color: #33425a; }
.auth-page :deep(.el-input) { --el-input-height: 48px; --el-input-placeholder-color: #64748b; font-size: 14px; }
.auth-page :deep(.el-input__wrapper) { min-height: 48px; padding: 1px 14px; border-radius: 8px; background: #fff; box-shadow: inset 0 0 0 1px var(--auth-border); transition: box-shadow 180ms ease-out; }
.auth-page :deep(.el-input__wrapper:hover) { box-shadow: inset 0 0 0 1px #aebed5; }
.auth-page :deep(.el-input__wrapper.is-focus) { box-shadow: inset 0 0 0 1.5px #2563eb; }
.auth-page :deep(.el-form-item.is-error .el-input__wrapper) { box-shadow: inset 0 0 0 1px #e46767; }
.auth-page :deep(.el-input__inner) { min-width: 0; color: #24334b; font-size: 14px; letter-spacing: 0; }
.auth-page :deep(.el-input__prefix-inner) { color: #8d9bb0; }
.auth-page :deep(.el-input__prefix-inner > :last-child) { margin-right: 10px; }
.auth-page :deep(.el-input__suffix) { color: #8d9bb0; }
.auth-page :deep(.el-form-item__error) { padding-top: 4px; color: #b93838; font-size: 11px; line-height: 1.35; }
.auth-page :deep(.auth-btn) {
  width: 100%;
  height: 48px;
  margin-top: 3px;
  border: 1px solid #2563eb;
  border-radius: 8px;
  background: #2563eb;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 2px;
  box-shadow: none;
}
.auth-page :deep(.auth-btn:hover),
.auth-page :deep(.auth-btn:focus-visible) { background: #1d4ed8; border-color: #1d4ed8; }
.auth-page :deep(.auth-footer) { display: flex; align-items: center; justify-content: center; gap: 7px; margin-top: 20px; font-size: 13px; color: var(--auth-muted); }
.auth-page :deep(.auth-footer .el-link) { font-size: 13px; font-weight: 600; color: #2563eb; }
.auth-logo:focus-visible,
.back-home:focus-visible { outline: 2px solid #2563eb; outline-offset: 4px; border-radius: 4px; }

.is-register .auth-layout { grid-template-columns: 32% minmax(0, 1fr); }
.is-register .auth-main { padding: 0 clamp(40px, 5vw, 80px); }
.is-register .auth-panel { max-width: 760px; }
.is-register .auth-toolbar { min-height: 76px; }
.is-register .auth-form-wrap { padding-top: 0; padding-bottom: 24px; }
.is-register .story-content { padding: 44px 40px; }
.is-register .story-copy { margin-top: clamp(72px, 10vh, 110px); }
.is-register .story-copy h2 { font-size: clamp(30px, 2.6vw, 40px); }
.is-register .story-copy p { font-size: 14px; }
.is-register .auth-copyright { margin-top: 24px; }
.is-register :deep(.auth-header) { margin-bottom: 24px; }
.is-register :deep(.el-form-item) { margin-bottom: 20px; }

@media (max-height: 820px) and (min-width: 901px) {
  .auth-toolbar,
  .is-register .auth-toolbar { min-height: 64px; }
  .auth-form-wrap { padding: 20px 0 28px; }
  .auth-copyright { margin-top: 24px; }
  .is-register .auth-form-wrap { padding: 0 0 20px; }
  .is-register :deep(.auth-header) { margin-bottom: 18px; }
  .is-register :deep(.auth-header)::before { margin-bottom: 14px; }
  .is-register :deep(.el-form-item) { margin-bottom: 16px; }
  .is-register :deep(.el-input) { --el-input-height: 44px; }
  .is-register :deep(.el-input__wrapper) { min-height: 44px; }
  .is-register :deep(.el-form-item__label) { margin-bottom: 7px; }
}

@media (min-width: 1800px) {
  .auth-story { margin-left: 0; }
}
@media (max-width: 1100px) {
  .auth-story { margin: 18px 0 18px 18px; }
  .story-content { padding: 36px 30px; }
  .story-copy h2 { font-size: 36px; }
  .story-copy p { font-size: 14px; }
  .auth-main,
  .is-register .auth-main { padding-right: 36px; padding-left: 36px; }
  .is-register .story-content { padding: 36px 26px; }
  .is-register .story-copy h2 { font-size: 30px; }
}
@media (max-width: 900px) {
  .auth-layout,
  .is-register .auth-layout { display: block; }
  .auth-story { display: none; }
  .auth-main,
  .is-register .auth-main { min-height: 100vh; min-height: 100dvh; width: 100%; max-width: 660px; margin: 0 auto; padding: 0 32px; }
  .auth-toolbar { justify-content: space-between; min-height: 92px; }
  .mobile-logo { display: inline-flex; }
  .auth-form-wrap,
  .is-register .auth-form-wrap { justify-content: flex-start; padding: 36px 0 32px; }
  .auth-panel { max-width: 440px; }
  .is-register .auth-panel { max-width: 100%; }
  .auth-copyright { margin-top: 44px; }
}
@media (max-width: 480px) {
  .auth-main,
  .is-register .auth-main { padding: 0 24px; }
  .auth-toolbar { min-height: 84px; }
  .auth-logo { gap: 9px; }
  .auth-logo-mark { width: 34px; height: 34px; border-radius: 8px; }
  .auth-logo-copy strong { font-size: 19px; }
  .auth-logo-copy small { font-size: 10px; }
  .back-home { font-size: 12px; gap: 5px; }
  .auth-form-wrap,
  .is-register .auth-form-wrap { padding-top: 30px; }
  .auth-page :deep(.auth-title) { font-size: 28px; }
  .auth-page :deep(.auth-header) { margin-bottom: 26px; }
  .auth-page :deep(.auth-subtitle) { font-size: 12px; }
}
@media (prefers-reduced-motion: reduce) {
  .auth-page :deep(.el-input__wrapper) { transition: none; }
}
</style>
