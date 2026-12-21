<template>
  <section v-if="notice" class="b-notice">
    <div class="nb-bar">
      <button type="button" class="nb-main" @click="visible = true">
        <el-icon class="nb-horn"><BellFilled /></el-icon>
        <span class="chip chip-primary nb-chip">{{ notice.top ? '置顶公告' : '最新公告' }}</span>
        <span class="nb-title">{{ notice.title }}</span>
        <span class="nb-summary text-muted">{{ notice.summary }}</span>
        <span class="nb-time text-muted">{{ String(notice.publishTime || '').slice(0, 10) }}</span>
        <el-icon class="nb-arrow"><ArrowRight /></el-icon>
      </button>
      <router-link to="/notice" class="nb-more">全部公告</router-link>
    </div>

    <el-dialog v-model="visible" :title="notice.title" width="560px" align-center>
      <div class="nb-meta text-muted">
        <span>{{ notice.type === 'staff' ? '招领处通知' : '平台公告' }}</span>
        <span>发布于 {{ notice.publishTime }}</span>
      </div>
      <!-- 公告正文为后台富文本，渲染前经 DOMPurify 白名单清洗 -->
      <div class="nb-content" v-html="safeContent" />
      <template #footer>
        <el-button @click="visible = false">我知道了</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { ref, computed } from 'vue'
import DOMPurify from 'dompurify'
import { BellFilled, ArrowRight } from '@element-plus/icons-vue'

/**
 * 平台公告条：展示最新上线公告（置顶优先），点击弹窗查看清洗后的富文本详情
 */
const props = defineProps({
  notice: { type: Object, default: null }
})

const visible = ref(false)

const safeContent = computed(() =>
  props.notice?.content ? DOMPurify.sanitize(props.notice.content) : ''
)
</script>

<style scoped>
.nb-bar {
  display: flex;
  align-items: center;
  gap: 4px;
  width: 100%;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 8px 10px 8px 16px;
  transition: border-color var(--lf-transition);
}

.nb-bar:hover {
  border-color: rgba(37, 99, 235, 0.32);
}

.nb-main {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  padding: 4px 0;
  cursor: pointer;
  text-align: left;
}

.nb-more {
  flex-shrink: 0;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  text-decoration: none;
  padding: 4px 8px;
  border-left: 1px solid var(--lf-border-light);
  transition: color var(--lf-transition);
}

.nb-more:hover {
  color: var(--lf-primary);
}

.nb-horn {
  font-size: 16px;
  color: var(--lf-primary);
  opacity: 0.8;
  flex-shrink: 0;
}

.nb-chip {
  flex-shrink: 0;
}

.nb-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--lf-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  flex-shrink: 1;
  min-width: 0;
}

.nb-summary {
  flex: 1;
  min-width: 0;
  font-size: 12.5px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.nb-time {
  flex-shrink: 0;
  font-size: 12px;
}

.nb-arrow {
  flex-shrink: 0;
  font-size: 13px;
  color: var(--lf-text-muted);
}

.nb-meta {
  display: flex;
  gap: 16px;
  font-size: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-bottom: 14px;
}

.nb-content {
  font-size: 13.5px;
  line-height: 1.8;
  color: var(--lf-text-secondary);
  max-height: 52vh;
  overflow-y: auto;
}

.nb-content :deep(p) {
  margin: 0 0 10px;
}

@media (max-width: 768px) {
  .nb-summary,
  .nb-time {
    display: none;
  }

  .nb-bar {
    padding: 6px 8px 6px 12px;
  }

  .nb-main {
    gap: 8px;
  }
}
</style>
