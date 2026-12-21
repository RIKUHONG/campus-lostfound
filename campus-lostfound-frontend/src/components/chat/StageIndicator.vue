<template>
  <div class="stage">
    <span class="stage-dots" aria-hidden="true"><i /><i /><i /></span>
    <span class="stage-text">{{ stageText }}</span>
    <span v-if="hint" class="stage-hint">{{ hint }}</span>
  </div>
</template>

<script setup>
/**
 * 助手回复分阶段等待态：随 SSE stage 事件推进
 * 检索平台失物数据中 → AI 思考中（附检索命中摘要）→ 正文开始后由调用方隐藏
 */
import { computed } from 'vue'

const props = defineProps({
  // retrieve 检索中 / retrieved 检索完成思考中 / generating 生成通道建立
  phase: { type: String, default: 'retrieve' },
  // 第二条 retrieval stage 事件的命中统计
  retrieval: { type: Object, default: null }
})

const stageText = computed(() =>
  props.phase === 'retrieve' ? '检索平台失物数据中' : 'AI 思考中'
)

const hint = computed(() => {
  if (props.phase !== 'retrieved' || !props.retrieval) return ''
  const { foundCount = 0, lostCount = 0, guideCount = 0, webCount = 0 } = props.retrieval
  const total = foundCount + lostCount + guideCount
  if (total > 0) {
    const parts = []
    if (foundCount) parts.push(`招领 ${foundCount}`)
    if (lostCount) parts.push(`寻物 ${lostCount}`)
    if (guideCount) parts.push(`指南 ${guideCount}`)
    return `已命中 ${total} 条（${parts.join(' · ')}）`
  }
  return webCount > 0 ? '站内未命中，已联网补充' : '站内未检索到相关数据'
})
</script>

<style scoped>
.stage {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 13.5px;
  color: var(--lf-text-secondary);
  padding: 4px 0 6px;
}

.stage-dots {
  display: inline-flex;
  gap: 3px;
}

.stage-dots i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--lf-primary);
  opacity: 0.35;
  animation: stage-pulse 1.2s ease-out infinite;
}

.stage-dots i:nth-child(2) {
  animation-delay: 0.18s;
}

.stage-dots i:nth-child(3) {
  animation-delay: 0.36s;
}

@keyframes stage-pulse {
  0%, 100% { opacity: 0.25; }
  45% { opacity: 0.9; }
}

.stage-hint {
  font-size: 12px;
  color: var(--lf-text-muted);
  padding: 1px 9px;
  border: 1px solid var(--lf-border-light);
  border-radius: 999px;
  line-height: 1.6;
}
</style>
