<template>
  <el-drawer
    v-model="visible"
    :direction="isMobile ? 'btt' : 'rtl'"
    :size="drawerSize"
    :with-header="false"
    :append-to-body="true"
    class="match-drawer"
    @open="start"
    @close="stop"
  >
    <div class="mdrawer">
      <!-- 头部：锚点信息 -->
      <header class="md-head">
        <div class="md-head-main">
          <div class="md-title-line">
            <el-icon class="md-title-icon"><MagicStick /></el-icon>
            <h3 class="md-title">AI 匹配分析</h3>
            <span class="chip md-anchor-type">{{ isFoundAnchor ? '为招领寻找失主' : '为寻物寻找拾获物' }}</span>
          </div>
          <p v-if="anchor" class="md-anchor text-muted">
            {{ anchor.title }}
            <template v-if="anchor.categoryName"> · {{ anchor.categoryName }}</template>
            <template v-if="anchorTime"> · {{ isFoundAnchor ? '拾获于' : '丢失于' }}{{ shortTime(anchorTime) }}</template>
            <template v-if="anchor.locationName"> · {{ anchor.locationName }}</template>
          </p>
        </div>
        <button type="button" class="md-close" @click="visible = false">
          <el-icon><Close /></el-icon>
        </button>
      </header>

      <!-- 阶段条：随 SSE phase 事件点亮 -->
      <div class="md-stage">
        <MatchStageBar
          :stage="phase"
          :running="status === 'running'"
          :candidate-count="candidateCount"
          :compare="compare"
        />
      </div>

      <!-- 结果区 -->
      <div class="md-body">
        <!-- 运行中且尚无结果：过程提示 -->
        <div v-if="status === 'running' && !results.length" class="md-waiting">
          <el-icon class="md-waiting-icon is-spin"><Loading /></el-icon>
          <p class="md-waiting-text">{{ waitingText }}</p>
          <p class="md-waiting-sub text-muted">AI 正在逐对给出依据与疑点，结果将逐条呈现，无需刷新</p>
        </div>

        <!-- 错误态 -->
        <div v-else-if="status === 'error'" class="md-error">
          <el-icon class="md-error-icon"><CircleCloseFilled /></el-icon>
          <p class="md-error-title">分析未能完成</p>
          <p class="md-error-msg text-muted">{{ errorMessage }}</p>
          <el-button type="primary" size="small" :icon="RefreshRight" @click="start">重试</el-button>
        </div>

        <!-- 暂无候选 -->
        <div v-else-if="status === 'empty'" class="md-empty">
          <el-icon class="md-empty-icon"><Search /></el-icon>
          <p class="md-empty-title">暂无匹配候选</p>
          <p class="md-empty-sub text-muted">
            初筛规则：同分类、{{ isFoundAnchor ? '拾获时间在丢失时间前后合理窗口内' : '丢失时间与拾获时间窗口吻合' }}、
            同校区范围、排除本人发布的信息。可稍后在对方发布后重新分析。
          </p>
          <el-button size="small" :icon="Search" @click="goHall">
            去{{ isFoundAnchor ? '寻物大厅' : '招领大厅' }}看看
          </el-button>
        </div>

        <!-- 结果列表：result 事件逐条渐入 -->
        <template v-else>
          <TransitionGroup name="md-card" tag="div" class="md-list">
            <MatchResultCard
              v-for="record in results"
              :key="record.id || `${record.foundItemId}-${record.lostItemId}`"
              :record="record"
              :anchor-type="itemType"
              :threshold="threshold"
              @navigate="visible = false"
            />
          </TransitionGroup>

          <div v-if="status === 'running'" class="md-more text-muted">
            <el-icon class="is-spin"><Loading /></el-icon>
            已生成 {{ results.length }} 条报告，AI 继续比对中…
          </div>
          <div v-else-if="status === 'done'" class="md-summary text-muted">
            <el-icon><CircleCheck /></el-icon>
            分析完成：共 {{ results.length }} 条候选报告
            <template v-if="hitCount">，其中 {{ hitCount }} 条达到推送阈值（{{ threshold }} 分）</template>
          </div>
        </template>
      </div>
    </div>
  </el-drawer>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useMediaQuery } from '@vueuse/core'
import {
  CircleCheck, CircleCloseFilled, Close, Loading, MagicStick, RefreshRight, Search
} from '@element-plus/icons-vue'
import MatchStageBar from '@/components/match/MatchStageBar.vue'
import MatchResultCard from '@/components/match/MatchResultCard.vue'
import { createEventStream } from '@/utils/sse'
import { getMatchRecordsApi } from '@/api/match'

/**
 * AI 匹配分析抽屉：详情页"AI 匹配分析"按钮唤起
 * SSE 分阶段协议驱动阶段条点亮与结果卡逐条渐入；库中已有完整记录时后端秒回，
 * 阶段条快速通过，体验一致；断流/打分失败显示错误态并支持重试
 */
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  itemId: { type: [Number, String], default: null },
  // 锚点类型：found=以招领找寻物 / lost=以寻物找招领
  itemType: { type: String, default: 'found' },
  // 锚点摘要（详情页传入：title/categoryName/pickupTime|lostTime/locationName）
  anchor: { type: Object, default: null }
})

const emit = defineEmits(['update:modelValue'])

const router = useRouter()
const isMobile = useMediaQuery('(max-width: 768px)')
const isWide = useMediaQuery('(min-width: 1280px)')

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const drawerSize = computed(() => (isMobile.value ? '88%' : isWide.value ? '42%' : '56%'))
const isFoundAnchor = computed(() => props.itemType === 'found')
const anchorTime = computed(() => props.anchor?.pickupTime || props.anchor?.lostTime || '')

const shortTime = (value) => (value ? String(value).slice(5, 16) : '—')

/* ---------- 分析状态 ---------- */

const status = ref('idle') // idle | running | done | empty | error
const phase = ref('')      // '' | retrieve | compare | done
const candidateCount = ref(null)
const compare = ref(null)
const results = ref([])
const errorMessage = ref('')
const threshold = ref(75)

let stream = null

const hitCount = computed(() =>
  results.value.filter((r) => r.totalScore != null && r.totalScore >= threshold.value).length
)

const waitingText = computed(() => {
  if (phase.value === 'retrieve') return '正在检索候选信息'
  if (phase.value === 'compare') return 'AI 正在比对物品特征'
  return '正在建立分析通道'
})

const loadThreshold = async () => {
  try {
    const res = await getMatchRecordsApi()
    if (res.success && res.data?.pushThreshold) {
      threshold.value = Number(res.data.pushThreshold) || 75
    }
  } catch (e) {
    // 阈值读取失败时使用默认值，不影响分析主流程
  }
}

const start = () => {
  stop()
  status.value = 'running'
  phase.value = ''
  candidateCount.value = null
  compare.value = null
  results.value = []
  errorMessage.value = ''
  loadThreshold()

  const params = isFoundAnchor.value ? { foundItemId: props.itemId } : { lostItemId: props.itemId }
  stream = createEventStream({
    url: '/match/analyze-stream',
    params,
    handlers: {
      phase: (data) => {
        if (!data || !data.stage) return
        phase.value = data.stage
        if (data.stage === 'retrieve' && data.count !== undefined) {
          candidateCount.value = Number(data.count) || 0
        }
        if (data.stage === 'compare' && data.current !== undefined) {
          compare.value = { current: Number(data.current), total: Number(data.total) || 0 }
        }
      },
      result: (data) => {
        if (data && data.id) {
          results.value.push(data)
        }
      },
      error: (data) => {
        status.value = 'error'
        errorMessage.value = data?.message || '匹配分析失败，请稍后重试'
        stream?.close()
      }
    },
    onDone: () => {
      if (status.value === 'error') return
      phase.value = 'done'
      status.value = results.value.length ? 'done' : 'empty'
    },
    onError: (message) => {
      if (status.value !== 'running') return
      status.value = 'error'
      errorMessage.value = message || '连接中断，请重试'
    }
  })
}

const stop = () => {
  stream?.close()
  stream = null
}

const goHall = () => {
  visible.value = false
  router.push(isFoundAnchor.value ? '/lost' : '/found')
}
</script>

<style scoped>
.mdrawer {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

/* ---------- 头部 ---------- */

.md-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.md-head-main {
  flex: 1;
  min-width: 0;
}

.md-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.md-title-icon {
  font-size: 18px;
  color: var(--lf-primary);
}

.md-title {
  font-size: 16px;
  font-weight: 600;
  margin: 0;
}

.md-anchor-type {
  font-size: 11.5px;
  padding: 1px 9px;
}

.md-anchor {
  font-size: 12.5px;
  margin-top: 6px;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.md-close {
  border: none;
  background: transparent;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
  cursor: pointer;
  flex-shrink: 0;
  transition: background-color var(--lf-transition), color var(--lf-transition);
}

.md-close:hover {
  background: var(--lf-primary-bg);
  color: var(--lf-text);
}

/* ---------- 阶段条 ---------- */

.md-stage {
  padding: 16px 2px 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

/* ---------- 结果区 ---------- */

.md-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 14px 2px 20px;
}

.md-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.md-card-enter-active {
  transition: opacity 240ms ease-out, transform 240ms ease-out;
}

.md-card-enter-from {
  opacity: 0;
  transform: translateY(10px);
}

/* 运行中等待态 */

.md-waiting,
.md-error,
.md-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  text-align: center;
  padding: 46px 18px;
}

.md-waiting-icon,
.md-error-icon,
.md-empty-icon {
  font-size: 38px;
  color: rgba(37, 99, 235, 0.35);
}

.md-error-icon {
  color: rgba(180, 83, 9, 0.55);
}

.is-spin {
  animation: md-spin 1s linear infinite;
}

@keyframes md-spin {
  to { transform: rotate(360deg); }
}

.md-waiting-text,
.md-error-title,
.md-empty-title {
  font-size: 14px;
  font-weight: 500;
  color: var(--lf-text-secondary);
}

.md-waiting-sub,
.md-error-msg,
.md-empty-sub {
  font-size: 12.5px;
  line-height: 1.7;
  max-width: 360px;
}

.md-error .el-button,
.md-empty .el-button {
  margin-top: 6px;
}

/* 过程与汇总行 */

.md-more,
.md-summary {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  font-size: 12.5px;
  padding-top: 14px;
}

.md-more .el-icon {
  font-size: 13px;
}

.md-summary .el-icon {
  font-size: 14px;
  color: #2f7d51;
}

@media (max-width: 768px) {
  .mdrawer {
    padding: 0 2px;
  }

  .md-stage {
    padding: 12px 2px 10px;
  }
}
</style>

<style>
/* 抽屉容器去默认内边距，由内容自行控制留白（全局一次性定义） */
.match-drawer .el-drawer__body {
  padding: 18px 18px 0;
}
</style>
