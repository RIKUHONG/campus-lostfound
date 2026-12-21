<template>
  <div class="sc-cards">
    <div v-if="showHeader" class="sc-header">
      <el-icon :size="13"><DataLine /></el-icon>
      <span>平台实时检索 · 命中 {{ cards.length }} 条</span>
    </div>

    <div
      v-for="card in cards"
      :key="`${card.type}-${card.item?.id ?? card.item?.no}`"
      class="sc-card"
      :class="`is-${card.type}`"
      role="button"
      tabindex="0"
      @click="activate(card)"
      @keydown.enter="activate(card)"
    >
      <span class="sc-icon">
        <el-icon :size="15"><component :is="TYPE_META[card.type]?.icon" /></el-icon>
      </span>

      <div class="sc-main">
        <div class="sc-line">
          <span class="sc-type">{{ TYPE_META[card.type]?.label || '条目' }}<template v-if="card.item?.no"> #{{ card.item.no }}</template></span>
          <span v-if="card.type !== 'guide' && card.item?.statusLabel" class="lf-status" :class="statusTone(card)">
            {{ card.item.statusLabel }}
          </span>
          <span v-if="card.item?.source === 'staff'" class="chip chip-primary sc-staff">招领处代管</span>
        </div>

        <p class="sc-title">{{ card.item?.title }}</p>

        <p v-if="card.type === 'guide'" class="sc-meta">
          <span>办事指南 · {{ card.item?.categoryName || '其他' }}</span>
        </p>
        <p v-else class="sc-meta">
          <span v-if="card.item?.categoryName">{{ card.item.categoryName }}</span>
          <i v-if="card.item?.categoryName && card.item?.locationName" class="sc-dot" />
          <span v-if="card.item?.locationName">{{ card.item.locationName }}</span>
          <i v-if="card.item?.time && (card.item?.categoryName || card.item?.locationName)" class="sc-dot" />
          <span v-if="card.item?.time">{{ shortTime(card.item.time) }}</span>
        </p>

        <p
          v-if="card.item?.summary"
          class="sc-summary"
          :class="{ 'is-clamp': card.type !== 'guide', 'is-open': expanded.has(cardKey(card)) }"
        >
          {{ card.item.summary }}
        </p>
        <p v-if="card.type === 'guide'" class="sc-guide-link" @click.stop="goGuide(card)">
          查看完整指南
          <el-icon :size="12"><ArrowRight /></el-icon>
        </p>
      </div>

      <el-icon v-if="card.type !== 'guide'" class="sc-arrow" :size="14"><ArrowRight /></el-icon>
      <el-icon v-else class="sc-arrow" :size="14">
        <ArrowDown :class="{ 'is-flip': expanded.has(cardKey(card)) }" />
      </el-icon>
    </div>
  </div>
</template>

<script setup>
/**
 * 助手检索命中结构化卡片（招领卡 / 寻物卡 / 流程卡）
 * SSE card 事件实时推送与历史消息 cards 字段回放共用同一数据结构：
 * { type: found|lost|guide, item: { id, no, title, categoryName, locationName, time, status, statusLabel, source, summary } }
 */
import { ArrowRight, ArrowDown, DataLine } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import { ref } from 'vue'
import { ASSISTANT_CARD_META as TYPE_META } from '@/utils/assistantCards'
import { foundStatusMeta, lostStatusMeta } from '@/utils/itemStatus'

const props = defineProps({
  cards: { type: Array, default: () => [] },
  showHeader: { type: Boolean, default: true }
})

const router = useRouter()
const expanded = ref(new Set())

const cardKey = (card) => `${card.type}-${card.item?.id ?? card.item?.no}`

const shortTime = (time) => (time ? String(time).slice(5, 16) : '')

const statusTone = (card) =>
  card.type === 'found'
    ? `tone-${foundStatusMeta(card.item?.status).tone}`
    : `tone-${lostStatusMeta(card.item?.status).tone}`

// 招领/寻物卡整卡跳详情；指南卡就地展开答案摘要，链接行跳指南页
const activate = (card) => {
  const id = card.item?.id
  if (!id) return
  if (card.type === 'guide') {
    const key = cardKey(card)
    const next = new Set(expanded.value)
    if (next.has(key)) {
      next.delete(key)
    } else {
      next.add(key)
    }
    expanded.value = next
    return
  }
  router.push(TYPE_META[card.type].route(id))
}

const goGuide = (card) => {
  if (card.item?.id) {
    router.push(TYPE_META.guide.route(card.item.id))
  }
}
</script>

<style scoped>
.sc-cards {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.sc-header {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--lf-text-muted);
  margin-bottom: 1px;
}

/* 淡卡片：1px 浅边框、无阴影、紧凑内边距（结构化卡片允许的形态） */
.sc-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 12px;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  cursor: pointer;
  transition: border-color var(--lf-transition), background-color var(--lf-transition);
}

.sc-card:hover {
  border-color: rgba(37, 99, 235, 0.28);
  background: var(--lf-bg-soft);
}

.sc-card:focus-visible {
  outline: 1px solid rgba(37, 99, 235, 0.4);
  outline-offset: 1px;
}

.sc-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
  flex-shrink: 0;
  margin-top: 1px;
}

.sc-main {
  flex: 1;
  min-width: 0;
}

.sc-line {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.sc-type {
  font-size: 12px;
  font-weight: 600;
  color: var(--lf-primary);
  letter-spacing: 0.02em;
}

.sc-line .lf-status {
  transform: scale(0.92);
  transform-origin: left center;
}

.sc-staff {
  transform: scale(0.92);
  transform-origin: left center;
}

.sc-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--lf-text);
  line-height: 1.5;
  margin-top: 3px;
  word-break: break-all;
}

.sc-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  margin-top: 3px;
  line-height: 1.5;
}

.sc-dot {
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: var(--lf-text-muted);
  flex-shrink: 0;
}

.sc-summary {
  font-size: 12.5px;
  color: var(--lf-text-muted);
  line-height: 1.6;
  margin-top: 5px;
}

.sc-summary.is-clamp {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.sc-guide-link {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 12.5px;
  color: var(--lf-primary);
  margin-top: 6px;
}

.sc-arrow {
  color: var(--lf-text-muted);
  opacity: 0.4;
  margin-top: 7px;
  transition: opacity var(--lf-transition), transform var(--lf-transition);
  flex-shrink: 0;
}

.sc-card:hover .sc-arrow {
  opacity: 1;
  color: var(--lf-primary);
}

.sc-arrow :deep(.is-flip) {
  transform: rotate(180deg);
}
</style>
