<template>
  <span class="sensitive-highlight">
    <template v-for="(seg, index) in segments" :key="index">
      <mark v-if="seg.hit" class="sensitive-hit">{{ seg.text }}</mark>
      <template v-else>{{ seg.text }}</template>
    </template>
  </span>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 敏感词命中高亮文本：命中词以柔和红底呈现（审核场景复用）
 * words 来自后端 sensitiveHits，词表与 utils/SensitiveWords 同源
 */
const props = defineProps({
  text: { type: String, default: '' },
  words: { type: Array, default: () => [] }
})

const segments = computed(() => {
  const text = props.text || ''
  const words = [...new Set((props.words || []).filter(Boolean))].sort((a, b) => b.length - a.length)
  if (!text || !words.length) {
    return [{ text, hit: false }]
  }
  const pattern = new RegExp(`(${words.map((w) => w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')).join('|')})`, 'g')
  return text
    .split(pattern)
    .filter((part) => part !== '')
    .map((part) => ({ text: part, hit: words.includes(part) }))
})
</script>

<style scoped>
.sensitive-highlight {
  white-space: pre-wrap;
  word-break: break-word;
}

.sensitive-hit {
  background: rgba(220, 38, 38, 0.1);
  color: #b91c1c;
  border-radius: 3px;
  padding: 0 2px;
  font-weight: 600;
}
</style>
