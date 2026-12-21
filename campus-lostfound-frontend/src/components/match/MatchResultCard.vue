<template>
  <article v-if="failed" class="mrc is-failed">
    <div class="mrc-fail-head">
      <el-icon class="mrc-fail-icon"><CircleCloseFilled /></el-icon>
      <div class="mrc-fail-main">
        <p class="mrc-fail-title">{{ counterpartTitle }} · 该候选打分失败</p>
        <p class="mrc-fail-msg">{{ record.errorMsg || 'AI 打分未能完成，可稍后重新分析' }}</p>
      </div>
    </div>
    <div class="mrc-foot">
      <el-button v-if="counterpart" size="small" text type="primary" :icon="Right" @click="goCounterpart">
        查看对方详情
      </el-button>
      <span class="mrc-note text-muted">匹配记录已留痕，重新分析将自动重试该候选</span>
    </div>
  </article>

  <article v-else class="mrc" :class="{ 'is-hit': isHit }">
    <!-- 对方信息 + 总分 -->
    <div class="mrc-head">
      <el-image
        v-if="counterpart"
        :src="coverUrl"
        fit="cover"
        class="mrc-cover"
      >
        <template #error>
          <div class="mrc-cover mrc-cover-fallback"><el-icon><Picture /></el-icon></div>
        </template>
      </el-image>

      <div class="mrc-head-main">
        <div class="mrc-title-line">
          <span class="mrc-title">{{ counterpartTitle }}</span>
          <span v-if="isHit" class="mrc-hit">
            <el-icon><Bell /></el-icon>命中提醒已推送
          </span>
        </div>
        <div class="mrc-meta">
          <span v-if="counterpart?.categoryName" class="chip mrc-chip">{{ counterpart.categoryName }}</span>
          <span v-if="counterpart" class="lf-status" :class="'tone-' + counterpartTone.tone">
            <span class="dot" />{{ counterpart.statusLabel }}
          </span>
          <span v-if="counterpart?.ended" class="mrc-ended">流程已结束</span>
        </div>
        <div v-if="counterpart" class="mrc-facts">
          <span class="mrc-fact">
            <el-icon><Clock /></el-icon>{{ counterpart.timeLabel }} {{ shortTime(counterpart.itemTime) }}
          </span>
          <span class="mrc-fact is-ellipsis">
            <el-icon><Location /></el-icon>{{ counterpart.locationName || '地点未填写' }}
            <template v-if="counterpart.locationDetail"> · {{ counterpart.locationDetail }}</template>
          </span>
        </div>
      </div>

      <div class="mrc-score">
        <div class="mrc-score-num" :class="'is-' + level.tone">{{ record.totalScore ?? '—' }}</div>
        <div class="mrc-score-label">匹配指数</div>
        <div class="mrc-score-level">{{ level.label }}</div>
      </div>
    </div>

    <!-- 雷达图 + 四维依据 -->
    <div class="mrc-body">
      <div class="mrc-radar">
        <RadarChart :scores="record.dimensionScores || {}" :height="168" />
      </div>
      <div class="mrc-reasons">
        <div v-for="dim in dimensionsWithScore" :key="dim.key" class="mrc-reason">
          <div class="mrc-reason-head">
            <span class="mrc-reason-name">{{ dim.label }}</span>
            <span class="mrc-reason-score" :class="dim.scoreClass">{{ dim.score }}分</span>
          </div>
          <p class="mrc-reason-text">{{ dim.reason }}</p>
        </div>
      </div>
    </div>

    <!-- 疑点（仅 doubts 非空时出现） -->
    <div v-if="doubts.length" class="mrc-doubts">
      <div class="mrc-doubts-head">
        <el-icon><WarningFilled /></el-icon>疑点提示 · 建议线下核验
      </div>
      <ul class="mrc-doubt-list">
        <li v-for="(doubt, index) in doubts" :key="index">{{ doubt }}</li>
      </ul>
    </div>

    <div class="mrc-foot">
      <div class="mrc-actions">
        <el-button v-if="counterpart" size="small" :icon="Right" @click="goCounterpart">查看对方详情</el-button>
        <el-button
          v-if="canClaim"
          size="small"
          type="primary"
          :icon="Stamp"
          @click="startClaim"
        >
          发起认领
        </el-button>
        <span v-else-if="counterpart?.ended" class="mrc-note text-muted">
          {{ counterpart.itemType === 'found' ? '该物品流程已结束，仅可回看报告' : '该寻物已结束，仅可回看报告' }}
        </span>
        <span v-else-if="anchorType === 'found'" class="mrc-note text-muted">
          对方为失主，等待其核对特征并发起认领
        </span>
        <span v-else-if="counterpart?.sensitive" class="mrc-note text-muted">
          证件卡类物品请到失物招领处人工核验认领
        </span>
      </div>
      <span class="mrc-note text-muted">
        <el-icon><MagicStick /></el-icon>
        {{ record.model || 'AI 模型' }} · {{ durationText }} · {{ shortTime(record.analyzeTime) }}
      </span>
    </div>
  </article>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import {
  Bell, CircleCloseFilled, Clock, Location, MagicStick, Picture, Right, Stamp, WarningFilled
} from '@element-plus/icons-vue'
import RadarChart from '@/components/charts/RadarChart.vue'
import { formatImageUrl } from '@/utils/url'
import { getCategoryFallbackImage } from '@/utils/categoryImages'
import { foundStatusMeta, lostStatusMeta } from '@/utils/itemStatus'
import { MATCH_DIMENSIONS, scoreLevel } from '@/utils/matchDimensions'

/**
 * 匹配结果卡：SSE 分析抽屉与"我的匹配"列表共用同一渲染口径
 * record 为后端 MatchRecordVO（四维得分 / 依据 / 疑点 / 对方摘要卡片）
 */
const props = defineProps({
  record: { type: Object, required: true },
  // 锚点类型：lost=我方为寻物（对方是招领，可发起认领）；found=我方为招领（对方是寻物）
  anchorType: { type: String, default: 'found' },
  // 推送阈值：总分 ≥ 阈值高亮为"命中"
  threshold: { type: Number, default: 75 }
})

const emit = defineEmits(['navigate'])

const router = useRouter()

const counterpart = computed(() => props.record.counterpart)
const failed = computed(() => props.record.status === 0 && !props.record.totalScore && props.record.errorMsg)
const doubts = computed(() => props.record.doubts || [])

const counterpartTitle = computed(() => {
  const title = counterpart.value?.title
  return title || '对方信息已失效'
})

const counterpartTone = computed(() => {
  const item = counterpart.value
  if (!item) return { tone: 'closed' }
  return item.itemType === 'found'
    ? foundStatusMeta(item.status)
    : lostStatusMeta(item.status)
})

const coverUrl = computed(() =>
  counterpart.value?.coverImage
    ? formatImageUrl(counterpart.value.coverImage)
    : getCategoryFallbackImage(counterpart.value?.categoryName)
)

const isHit = computed(() =>
  !failed.value && props.record.totalScore != null && props.record.totalScore >= props.threshold
)

const level = computed(() => scoreLevel(props.record.totalScore ?? 0))

// 雷达图与依据列表同序；分数缺失维度降级为 0 分且依据显示占位
const dimensionsWithScore = computed(() =>
  MATCH_DIMENSIONS.map((dim) => {
    const score = Number(props.record.dimensionScores?.[dim.key] ?? 0)
    return {
      ...dim,
      score,
      reason: props.record.reasons?.[dim.key] || '双方该维度信息不足，未形成有效依据',
      scoreClass: score >= 70 ? 'is-high' : score >= 40 ? 'is-mid' : 'is-low'
    }
  })
)

const canClaim = computed(() =>
  props.anchorType === 'lost'
  && counterpart.value?.itemType === 'found'
  && [1, 2].includes(counterpart.value?.status)
)

const shortTime = (value) => (value ? String(value).slice(5, 16) : '—')

const durationText = computed(() => {
  const ms = props.record.duration
  if (!ms) return '耗时 —'
  return ms >= 1000 ? `耗时 ${(ms / 1000).toFixed(1)}s` : `耗时 ${ms}ms`
})

const goCounterpart = () => {
  if (!counterpart.value) return
  router.push(`/${counterpart.value.itemType}/${counterpart.value.id}`)
  emit('navigate')
}

// 发起认领：跳到招领详情并自动打开申请对话框，携带本条寻物作为预选关联
const startClaim = () => {
  const item = counterpart.value
  if (!item) return
  router.push({
    path: `/found/${item.id}`,
    query: { claim: 1, lostItemId: props.record.lostItemId }
  })
  emit('navigate')
}
</script>

<style scoped>
.mrc {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 14px 16px 12px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  transition: border-color var(--lf-transition);
}

.mrc.is-hit {
  border-color: rgba(37, 99, 235, 0.45);
}

/* ---------- 头部：对方摘要 + 总分 ---------- */

.mrc-head {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.mrc-cover {
  width: 64px;
  height: 64px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
  background: var(--lf-bg-soft);
}

.mrc-cover-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: rgba(31, 35, 41, 0.3);
  font-size: 20px;
}

.mrc-head-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.mrc-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.mrc-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--lf-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mrc-hit {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
  font-size: 11.5px;
  line-height: 20px;
  padding: 0 9px;
  border-radius: 999px;
  color: var(--lf-primary);
  border: 1px solid rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
}

.mrc-hit .el-icon {
  font-size: 12px;
}

.mrc-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.mrc-meta .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.85;
}

.mrc-chip {
  font-size: 11.5px;
  padding: 1px 8px;
}

.mrc-ended {
  font-size: 11.5px;
  color: var(--lf-text-muted);
}

.mrc-facts {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.mrc-fact {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
}

.mrc-fact.is-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mrc-fact .el-icon {
  font-size: 12.5px;
  opacity: 0.65;
  flex-shrink: 0;
}

.mrc-score {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1px;
  min-width: 64px;
  padding: 4px 0 2px;
}

.mrc-score-num {
  font-size: 30px;
  font-weight: 700;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}

.mrc-score-num.is-hit { color: var(--lf-primary); }
.mrc-score-num.is-good { color: var(--lf-primary); opacity: 0.85; }
.mrc-score-num.is-mid { color: var(--lf-text-secondary); }
.mrc-score-num.is-low { color: var(--lf-text-muted); }

.mrc-score-label {
  font-size: 11px;
  color: var(--lf-text-muted);
}

.mrc-score-level {
  font-size: 11.5px;
  color: var(--lf-text-secondary);
}

/* ---------- 中部：雷达图 + 依据 ---------- */

.mrc-body {
  display: flex;
  gap: 6px;
  align-items: stretch;
}

.mrc-radar {
  flex: 0 0 172px;
  min-width: 0;
}

.mrc-reasons {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  justify-content: center;
}

.mrc-reason {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.mrc-reason-head {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.mrc-reason-name {
  font-size: 12px;
  font-weight: 500;
  color: var(--lf-text);
}

.mrc-reason-score {
  font-size: 11.5px;
  font-variant-numeric: tabular-nums;
}

.mrc-reason-score.is-high { color: var(--lf-primary); }
.mrc-reason-score.is-mid { color: var(--lf-text-secondary); }
.mrc-reason-score.is-low { color: var(--lf-text-muted); }

.mrc-reason-text {
  font-size: 12px;
  line-height: 1.6;
  color: var(--lf-text-muted);
  margin: 0;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

/* ---------- 疑点 ---------- */

.mrc-doubts {
  border: 1px solid rgba(180, 83, 9, 0.22);
  background: rgba(180, 83, 9, 0.04);
  border-radius: var(--lf-radius);
  padding: 8px 12px;
}

.mrc-doubts-head {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 500;
  color: #b45309;
}

.mrc-doubts-head .el-icon {
  font-size: 13px;
}

.mrc-doubt-list {
  margin: 5px 0 0;
  padding-left: 17px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.mrc-doubt-list li {
  font-size: 12px;
  line-height: 1.65;
  color: var(--lf-text-secondary);
}

/* ---------- 底部动作 ---------- */

.mrc-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  border-top: 1px solid var(--lf-border-light);
  padding-top: 10px;
}

.mrc-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.mrc-note {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
}

.mrc-note .el-icon {
  font-size: 12px;
  opacity: 0.65;
}

/* ---------- 打分失败态 ---------- */

.mrc.is-failed {
  background: var(--lf-bg-soft);
}

.mrc-fail-head {
  display: flex;
  gap: 9px;
  align-items: flex-start;
}

.mrc-fail-icon {
  font-size: 17px;
  color: rgba(180, 83, 9, 0.8);
  margin-top: 2px;
  flex-shrink: 0;
}

.mrc-fail-title {
  font-size: 13px;
  font-weight: 500;
  color: var(--lf-text);
  margin: 0;
}

.mrc-fail-msg {
  font-size: 12px;
  line-height: 1.6;
  color: var(--lf-text-muted);
  margin: 3px 0 0;
}

/* ---------- 响应式 ---------- */

@media (max-width: 768px) {
  .mrc {
    padding: 12px 13px 10px;
  }

  .mrc-body {
    flex-direction: column;
    gap: 2px;
  }

  .mrc-radar {
    flex: none;
  }

  .mrc-foot {
    flex-direction: column;
    align-items: stretch;
  }

  .mrc-note {
    justify-content: flex-start;
  }
}
</style>
