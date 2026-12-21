<template>
  <div class="mmi" :class="isUser ? 'is-user' : 'is-bot'">
    <span v-if="!isUser" class="mmi-mark">
      <AssistantLogo :size="14" />
    </span>

    <div class="mmi-body">
      <!-- 迷你卡片行：标题 + 状态行，点击跳详情并收起面板 -->
      <div v-if="!isUser && message.cards?.length" class="mmi-cards">
        <button
          v-for="card in message.cards"
          :key="`${card.type}-${card.item?.id ?? card.item?.no}`"
          type="button"
          class="mmi-card"
          @click="activateCard(card)"
        >
          <span class="mmi-card-icon">
            <el-icon :size="13"><component :is="meta(card).icon" /></el-icon>
          </span>
          <span class="mmi-card-main">
            <span class="mmi-card-line">
              <span class="mmi-card-type">{{ meta(card).label }}<template v-if="card.item?.no"> #{{ card.item.no }}</template></span>
              <span
                v-if="card.type !== 'guide' && card.item?.statusLabel"
                class="lf-status mmi-status"
                :class="statusTone(card)"
              >
                {{ card.item.statusLabel }}
              </span>
            </span>
            <span class="mmi-card-title">{{ card.item?.title }}</span>
            <span v-if="card.item?.locationName || card.item?.time" class="mmi-card-meta">
              <span v-if="card.item?.locationName">{{ card.item.locationName }}</span>
              <span v-if="card.item?.locationName && card.item?.time"> · </span>
              <span v-if="card.item?.time">{{ shortTime(card.item.time) }}</span>
            </span>
          </span>
          <el-icon class="mmi-card-arrow" :size="12"><ArrowRight /></el-icon>
        </button>
      </div>

      <div v-if="isUser" class="mmi-bubble">{{ message.content }}</div>

      <template v-else>
        <p
          v-if="message.content"
          ref="textRef"
          class="mmi-text"
          :class="{ 'is-clamp': !expanded && !message.streaming }"
        >{{ plainText }}</p>
        <button v-if="overflow" type="button" class="mmi-toggle" @click="expanded = !expanded">
          {{ expanded ? '收起' : '展开全部' }}
          <el-icon :size="11"><ArrowDown :class="{ 'is-flip': expanded }" /></el-icon>
        </button>
        <span v-if="message.streaming && message.content" class="mmi-caret" />

        <StageIndicator
          v-if="message.streaming && !message.content"
          class="mmi-stage"
          :phase="message.phase"
          :retrieval="message.retrieval"
        />

        <div v-if="message.error" class="mmi-error">
          <el-icon :size="13"><WarningFilled /></el-icon>
          <span class="mmi-error-text">{{ message.error }}</span>
          <button type="button" class="mmi-error-retry" @click="$emit('regenerate')">
            重试
            <el-icon :size="11"><RefreshRight /></el-icon>
          </button>
        </div>
        <p v-else-if="message.stopped && !message.streaming" class="mmi-stopped">已停止生成，完整回答可在对话页重新生成</p>
      </template>

      <div v-if="!isUser && message.followups?.length && !message.streaming && !message.error" class="mmi-followups">
        <button
          v-for="question in message.followups"
          :key="question"
          type="button"
          class="chip mmi-followup"
          :disabled="busy"
          @click="$emit('ask', question)"
        >
          {{ question }}
        </button>
      </div>

      <div v-if="!message.streaming" class="mmi-ops" :class="{ 'is-self-end': isUser }">
        <span v-if="timeText" class="mmi-time">{{ timeText }}</span>
        <button
          v-if="!isUser && canRegenerate && !message.error && message.content"
          type="button"
          class="mmi-op"
          title="重新生成"
          @click="$emit('regenerate')"
        >
          <el-icon :size="12.5"><RefreshRight /></el-icon>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
/**
 * 迷你面板消息行（悬浮助手精简渲染）：
 * 正文 markdown 纯文本化 + 折叠展开；卡片降为"标题 + 状态行"可点击行，点击跳详情并收起面板
 */
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowDown, ArrowRight, RefreshRight, WarningFilled } from '@element-plus/icons-vue'
import AssistantLogo from '@/components/chat/AssistantLogo.vue'
import StageIndicator from '@/components/chat/StageIndicator.vue'
import { ASSISTANT_CARD_META } from '@/utils/assistantCards'
import { foundStatusMeta, lostStatusMeta } from '@/utils/itemStatus'
import { plainMarkdown } from '@/utils/markdown'

const props = defineProps({
  message: { type: Object, required: true },
  busy: { type: Boolean, default: false },
  canRegenerate: { type: Boolean, default: false }
})

const emit = defineEmits(['ask', 'regenerate', 'close-panel'])

const router = useRouter()
const isUser = computed(() => props.message.role === 'user')
const plainText = computed(() => plainMarkdown(props.message.content))

const timeText = computed(() => {
  const time = props.message.createTime
  if (!time) return ''
  return String(time).replace('T', ' ').slice(11, 16)
})

const meta = (card) => ASSISTANT_CARD_META[card.type] || { label: '条目', icon: ArrowRight }
const shortTime = (time) => (time ? String(time).slice(5, 16) : '')
const statusTone = (card) =>
  card.type === 'found'
    ? `tone-${foundStatusMeta(card.item?.status).tone}`
    : `tone-${lostStatusMeta(card.item?.status).tone}`

const activateCard = (card) => {
  const target = ASSISTANT_CARD_META[card.type]
  const id = card.item?.id
  if (!target || !id) return
  emit('close-panel')
  router.push(target.route(id))
}

/* 长回复折叠（默认 6 行）：按真实溢出决定是否显示"展开全部" */
const textRef = ref(null)
const expanded = ref(false)
const overflow = ref(false)

const checkOverflow = () => {
  if (expanded.value) return
  const el = textRef.value
  overflow.value = !!el && el.scrollHeight > el.clientHeight + 2
}

watch(
  () => [props.message.content, props.message.streaming, expanded.value],
  () => nextTick(checkOverflow)
)
onMounted(checkOverflow)
</script>

<style scoped>
.mmi {
  display: flex;
  gap: 8px;
  align-items: flex-start;
}

.mmi-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--lf-primary-bg);
  border: 1px solid rgba(37, 99, 235, 0.18);
  color: var(--lf-primary);
  flex-shrink: 0;
  margin-top: 1px;
}

.mmi-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

/* 用户消息：浅品牌蓝小气泡右对齐 */
.is-user {
  flex-direction: row-reverse;
}

.is-user .mmi-body {
  align-items: flex-end;
}

.mmi-bubble {
  max-width: 88%;
  background: rgba(37, 99, 235, 0.07);
  border-radius: 9px;
  padding: 7px 11px;
  font-size: 13.5px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}

/* 助手正文：纯文本，默认 6 行折叠 */
.mmi-text {
  font-size: 13.5px;
  line-height: 1.68;
  color: var(--lf-text);
  white-space: pre-wrap;
  word-break: break-word;
}

.mmi-text.is-clamp {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 6;
  overflow: hidden;
}

.mmi-toggle {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  align-self: flex-start;
  border: none;
  background: transparent;
  padding: 0;
  font-size: 12px;
  color: var(--lf-primary);
  cursor: pointer;
}

.mmi-toggle :deep(.is-flip) {
  transform: rotate(180deg);
}

.mmi-caret {
  display: inline-block;
  width: 2px;
  height: 13px;
  background: var(--lf-primary);
  animation: mmi-blink 0.9s steps(2) infinite;
}

@keyframes mmi-blink {
  50% { opacity: 0; }
}

.mmi-stage {
  padding: 2px 0;
}

.mmi-stage :deep(.stage) {
  font-size: 12.5px;
}

.mmi-error {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  color: #b45309;
  flex-wrap: wrap;
}

.mmi-error-retry {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  border: none;
  background: transparent;
  color: var(--lf-primary);
  font-size: 12.5px;
  cursor: pointer;
  padding: 0;
}

.mmi-error-retry:hover {
  text-decoration: underline;
}

.mmi-stopped {
  font-size: 11.5px;
  color: var(--lf-text-muted);
}

/* 迷你卡片行 */
.mmi-cards {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.mmi-card {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  text-align: left;
  padding: 7px 9px;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  cursor: pointer;
  transition: border-color var(--lf-transition), background-color var(--lf-transition);
}

.mmi-card:hover {
  border-color: rgba(37, 99, 235, 0.28);
  background: var(--lf-bg-soft);
}

.mmi-card-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 6px;
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
  flex-shrink: 0;
}

.mmi-card-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.mmi-card-line {
  display: flex;
  align-items: center;
  gap: 6px;
}

.mmi-card-type {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--lf-primary);
}

.mmi-status {
  font-size: 11px;
  line-height: 17px;
  padding: 0 7px;
}

.mmi-card-title {
  font-size: 13px;
  font-weight: 500;
  color: var(--lf-text);
  line-height: 1.45;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.mmi-card-meta {
  font-size: 11.5px;
  color: var(--lf-text-muted);
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.mmi-card-arrow {
  color: var(--lf-text-muted);
  opacity: 0.4;
  flex-shrink: 0;
  transition: opacity var(--lf-transition), color var(--lf-transition);
}

.mmi-card:hover .mmi-card-arrow {
  opacity: 1;
  color: var(--lf-primary);
}

/* 追问 chips */
.mmi-followups {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.mmi-followup {
  cursor: pointer;
  font-size: 11.5px;
  padding: 1px 9px;
  background: transparent;
  transition: border-color var(--lf-transition), color var(--lf-transition);
}

.mmi-followup:hover:not(:disabled) {
  border-color: rgba(37, 99, 235, 0.4);
  color: var(--lf-primary);
}

.mmi-followup:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

/* 操作行 */
.mmi-ops {
  display: flex;
  align-items: center;
  gap: 4px;
  opacity: 0.4;
  transition: opacity var(--lf-transition);
}

.mmi:hover .mmi-ops {
  opacity: 1;
}

.mmi-ops.is-self-end {
  justify-content: flex-end;
}

.mmi-time {
  font-size: 11px;
  color: var(--lf-text-muted);
}

.mmi-op {
  border: none;
  background: transparent;
  color: var(--lf-text-muted);
  width: 22px;
  height: 22px;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: color var(--lf-transition), background-color var(--lf-transition);
}

.mmi-op:hover {
  color: var(--lf-primary);
  background: var(--lf-primary-bg);
}
</style>
