<template>
  <section class="psec" :class="{ 'is-plain': plain }">
    <header class="psec-head">
      <div class="psec-title-wrap">
        <h2 class="psec-title">{{ title }}</h2>
        <span v-if="hint" class="psec-hint text-muted">{{ hint }}</span>
      </div>
      <el-button
        v-if="moreTo"
        text
        type="primary"
        size="small"
        :icon="ArrowRight"
        class="psec-more"
        @click="goMore"
      >
        {{ moreText }}
      </el-button>
    </header>
    <div class="psec-body" :class="{ 'is-card': !plain }">
      <slot />
    </div>
  </section>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'

/**
 * 门户首页区块容器：统一标题行（标题 + 弱化说明 + 更多入口）
 * plain 模式内容直接长在底色上（行式列表），默认模式内容为淡卡片
 */
const props = defineProps({
  title: { type: String, required: true },
  hint: { type: String, default: '' },
  moreText: { type: String, default: '更多' },
  moreTo: { type: [String, Object], default: '' },
  plain: { type: Boolean, default: false }
})

const router = useRouter()

const goMore = () => {
  if (!props.moreTo) return
  router.push(props.moreTo)
}
</script>

<style scoped>
.psec {
  min-width: 0;
}

.psec-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.psec-title-wrap {
  display: flex;
  align-items: baseline;
  gap: 10px;
  min-width: 0;
  flex-wrap: wrap;
}

.psec-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--lf-text);
}

.psec-hint {
  font-size: 12px;
}

.psec-more {
  flex-shrink: 0;
}

.psec-body.is-card {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 16px;
}

@media (max-width: 768px) {
  .psec-title {
    font-size: 15px;
  }

  .psec-body.is-card {
    padding: 13px 14px;
  }
}
</style>
