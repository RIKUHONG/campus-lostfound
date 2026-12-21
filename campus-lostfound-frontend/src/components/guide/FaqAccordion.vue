<template>
  <div class="faq-list">
    <div
      v-for="(item, index) in guides"
      :key="item.id"
      :ref="(el) => setItemRef(item.id, el)"
      class="faq-item"
      :class="{ 'is-open': expandedId === item.id }"
    >
      <button type="button" class="faq-q" @click="$emit('toggle', item.id)">
        <span class="faq-q__no text-muted">{{ String(index + 1).padStart(2, '0') }}</span>
        <span class="faq-q__text">{{ item.question }}</span>
        <span class="chip faq-q__cat">{{ item.categoryLabel }}</span>
        <el-icon class="faq-q__arrow" :size="14"><ArrowRight /></el-icon>
      </button>

      <transition name="faq-expand">
        <div v-show="expandedId === item.id" class="faq-a">
          <div class="faq-a__body">
            <template v-for="(block, i) in answerBlocks(item)" :key="i">
              <p v-if="block.type === 'p'" class="faq-a__p">{{ block.lines.join(' ') }}</p>
              <ul v-else class="faq-a__list">
                <li v-for="(line, j) in block.lines" :key="j">{{ line }}</li>
              </ul>
            </template>
          </div>
          <div class="faq-a__foot">
            <span class="text-muted">更新于 {{ formatTime(item.updateTime || item.createTime) }}</span>
            <button type="button" class="faq-ask" @click="$emit('ask', item)">
              <el-icon :size="13"><ChatDotRound /></el-icon>
              问 寻物智能体
            </button>
          </div>
        </div>
      </transition>
    </div>

    <div v-if="!guides.length" class="faq-empty text-muted">
      {{ emptyText || '该分类下暂无指南，可换分类查看或直接咨询 寻物智能体' }}
    </div>
  </div>
</template>

<script setup>
import { ArrowRight, ChatDotRound } from '@element-plus/icons-vue'
import DOMPurify from 'dompurify'

/**
 * 指南手风琴：自绘实现（展开动画与样式完全可控），答案按段落/要点渲染
 * "- " 开头的连续行渲染为要点列表，其余按段落合并展示
 */
const props = defineProps({
  guides: { type: Array, default: () => [] },
  expandedId: { type: [Number, String], default: null },
  emptyText: { type: String, default: '' }
})

defineEmits(['toggle', 'ask'])

const itemRefs = new Map()
const setItemRef = (id, el) => {
  if (el) itemRefs.set(id, el)
}

const scrollToItem = (id) => {
  const el = itemRefs.get(Number(id))
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'center' })
}

defineExpose({ scrollToItem })

const answerBlocks = (item) => {
  const lines = String(item.answer || '').split('\n').map((line) => line.trim()).filter(Boolean)
  const blocks = []
  for (const line of lines) {
    const isBullet = /^[-•]\s+/.test(line)
    const text = DOMPurify.sanitize(isBullet ? line.replace(/^[-•]\s+/, '') : line, { ALLOWED_TAGS: [] })
    const last = blocks[blocks.length - 1]
    if (isBullet && last?.type === 'list') {
      last.lines.push(text)
    } else {
      blocks.push({ type: isBullet ? 'list' : 'p', lines: [text] })
    }
  }
  return blocks.length ? blocks : [{ type: 'p', lines: ['暂无详细说明'] }]
}

const formatTime = (value) => (value ? String(value).replace('T', ' ').slice(0, 10) : '')

// 供模板访问 props（避免 lint 误报未使用）
void props
</script>

<style scoped>
.faq-list {
  display: flex;
  flex-direction: column;
}

.faq-item {
  border-bottom: 1px solid var(--lf-border-light);
}

.faq-item:last-child {
  border-bottom: none;
}

.faq-item.is-open {
  background: var(--lf-bg-soft);
}

.faq-q {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  border: none;
  background: transparent;
  padding: 15px 10px;
  cursor: pointer;
  text-align: left;
  border-radius: var(--lf-radius);
  transition: background-color var(--lf-transition);
}

.faq-q:hover {
  background: var(--lf-primary-bg);
}

.faq-q__no {
  font-size: 12.5px;
  font-variant-numeric: tabular-nums;
  flex-shrink: 0;
  opacity: 0.8;
}

.faq-q__text {
  flex: 1;
  min-width: 0;
  font-size: 14.5px;
  font-weight: 500;
  color: var(--lf-text);
  transition: color var(--lf-transition);
}

.faq-item.is-open .faq-q__text {
  color: var(--lf-primary);
}

.faq-q__cat {
  flex-shrink: 0;
}

.faq-q__arrow {
  flex-shrink: 0;
  color: var(--lf-text-muted);
  transition: transform var(--lf-transition), color var(--lf-transition);
}

.faq-item.is-open .faq-q__arrow {
  transform: rotate(90deg);
  color: var(--lf-primary);
}

.faq-a {
  padding: 2px 10px 16px 44px;
}

.faq-a__p {
  font-size: 13.5px;
  line-height: 1.8;
  color: var(--lf-text-secondary);
}

.faq-a__p + .faq-a__p,
.faq-a__list + .faq-a__p,
.faq-a__p + .faq-a__list {
  margin-top: 8px;
}

.faq-a__list {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.faq-a__list li {
  position: relative;
  padding-left: 15px;
  font-size: 13.5px;
  line-height: 1.75;
  color: var(--lf-text-secondary);
}

.faq-a__list li::before {
  content: '';
  position: absolute;
  left: 2px;
  top: 9px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--lf-primary-light);
  opacity: 0.6;
}

.faq-a__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid var(--lf-border-light);
  font-size: 12px;
}

.faq-ask {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid rgba(37, 99, 235, 0.35);
  border-radius: 999px;
  background: transparent;
  padding: 3px 12px;
  font-size: 12.5px;
  color: var(--lf-primary);
  cursor: pointer;
  transition: background-color var(--lf-transition);
}

.faq-ask:hover {
  background: var(--lf-primary-bg);
}

.faq-empty {
  padding: 56px 20px;
  text-align: center;
  font-size: 13px;
}

/* 展开动效：高度自适应的轻量淡入 */
.faq-expand-enter-active,
.faq-expand-leave-active {
  transition: opacity 0.2s ease-out;
}

.faq-expand-enter-from,
.faq-expand-leave-to {
  opacity: 0;
}

@media (max-width: 768px) {
  .faq-q {
    flex-wrap: wrap;
    padding: 13px 6px;
  }

  .faq-q__no {
    display: none;
  }

  .faq-q__cat {
    order: 3;
  }

  .faq-a {
    padding: 2px 6px 14px 6px;
  }
}
</style>
