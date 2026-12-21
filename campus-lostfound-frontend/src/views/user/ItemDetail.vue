<template>
  <div class="item-detail">
    <!-- 加载骨架 -->
    <template v-if="loading">
      <div class="dt-skeleton">
        <div class="dt-skeleton-crumbs" />
        <div class="dt-skeleton-grid">
          <div class="dt-skeleton-main">
            <div class="dt-skeleton-gallery" />
            <div class="dt-skeleton-line is-w40" />
            <div class="dt-skeleton-line is-w90" />
            <div class="dt-skeleton-line is-w75" />
          </div>
          <div class="dt-skeleton-side">
            <div class="dt-skeleton-line is-w60" />
            <div class="dt-skeleton-line is-w90" />
            <div class="dt-skeleton-line is-w80" />
            <div class="dt-skeleton-line is-w50" />
          </div>
        </div>
      </div>
    </template>

    <!-- 加载失败 / 信息不可见 -->
    <EmptyState
      v-else-if="error"
      :icon="Box"
      :title="errorTitle"
      :description="error"
      :action-text="'返回' + hallName"
      @action="backHall"
    />

    <template v-else-if="detail">
      <!-- 面包屑 -->
      <nav class="dt-crumbs">
        <span class="dt-crumb" @click="backHall">{{ hallName }}</span>
        <span class="dt-crumb-sep">/</span>
        <span class="dt-crumb" @click="goHallWithCategory">{{ detail.categoryName || '未分类' }}</span>
        <span class="dt-crumb-sep">/</span>
        <span class="dt-crumb is-current">{{ detail.title }}</span>
      </nav>

      <!-- 页头 -->
      <header class="dt-head">
        <div class="dt-head-main">
          <div class="dt-chips">
            <span class="lf-status" :class="'tone-' + statusMeta.tone">
              <span class="dot" />{{ detail.statusLabel }}
            </span>
            <span v-if="detail.sensitive" class="chip">证件卡类</span>
            <span v-if="isDepotManaged" class="chip">招领处代管</span>
            <span v-if="isOwner" class="chip chip-primary">我发布的</span>
          </div>
          <h1 class="dt-title">{{ detail.title }}</h1>
          <div class="dt-meta">
            <span class="dt-meta-item">编号 #{{ detail.id }}</span>
            <span class="dt-meta-item">
              <el-icon><Clock /></el-icon>{{ isFound ? '拾获于' : '丢失于' }}{{ eventTime || '—' }}
            </span>
            <span class="dt-meta-item">
              <el-icon><View /></el-icon>{{ detail.viewCount || 0 }} 次浏览
            </span>
            <span class="dt-meta-item">
              <el-icon><EditPen /></el-icon>发布于 {{ publishTime }}
            </span>
          </div>
        </div>
      </header>

      <!-- 状态横幅与提示条 -->
      <div v-if="banner" class="dt-banner" :class="'is-' + banner.tone">
        <el-icon class="dt-banner-icon"><component :is="banner.icon" /></el-icon>
        <div class="dt-banner-body">
          <p class="dt-banner-text">
            {{ banner.text }}
            <span v-if="banner.reason" class="dt-banner-reason">原因：{{ banner.reason }}</span>
          </p>
          <el-button
            v-if="banner.action"
            text type="primary" size="small" class="dt-banner-action"
            @click="banner.action.handler"
          >
            {{ banner.action.label }}<el-icon class="dt-banner-action-icon"><Right /></el-icon>
          </el-button>
        </div>
      </div>
      <div v-if="detail.sensitive" class="dt-notice">
        <el-icon><Warning /></el-icon>
        证件类物品的卡号与姓名已脱敏展示，认领需失主本人到失物招领处人工核验。
      </div>

      <!-- 主体双栏 -->
      <div class="dt-grid">
        <main class="dt-main">
          <ItemGallery
            :images="detail.images || []"
            :category-name="detail.categoryName"
            :title="detail.title"
            :empty-text="detail.sensitive ? '证件照片仅供授权核验人员查看' : '暂无物品照片'"
          />

          <section class="dt-desc">
            <h2 class="dt-section-title">
              <el-icon><Document /></el-icon>详细描述
            </h2>
            <p class="dt-desc-text">{{ detail.description || '发布者未填写补充描述，请以图片与识别特征为准。' }}</p>
          </section>
        </main>

        <aside class="dt-side">
          <div class="dt-panel">
            <FeatureCard :features="detail.aiFeatures" />

            <div class="dt-divider" />

            <!-- 时间与地点 -->
            <section class="dt-facts">
              <h2 class="dt-section-title">
                <el-icon><Compass /></el-icon>{{ isFound ? '拾获信息' : '丢失信息' }}
              </h2>
              <div class="dt-fact">
                <span class="dt-fact-label"><el-icon><Clock /></el-icon>{{ isFound ? '拾获时间' : '丢失时间' }}</span>
                <span class="dt-fact-value">{{ eventTime || '—' }}</span>
              </div>
              <div class="dt-fact">
                <span class="dt-fact-label">
                  <el-icon><Location /></el-icon>{{ isFound ? '拾获地点' : '最后出现地点' }}
                </span>
                <span class="dt-fact-value">
                  {{ detail.locationName || '未填写' }}
                  <span v-if="detail.locationDetail" class="dt-fact-sub">{{ detail.locationDetail }}</span>
                </span>
              </div>
              <div class="dt-fact">
                <span class="dt-fact-label"><el-icon><EditPen /></el-icon>信息发布</span>
                <span class="dt-fact-value">{{ publishTime }}</span>
              </div>
            </section>

            <div class="dt-divider" />

            <PublisherCard
              :publisher="detail.publisher"
              :source="detail.source || 'user'"
              :depot="detail.depot"
              :create-time="publishTime"
              :type="type"
            />

            <div class="dt-divider" />

            <!-- 状态进度与操作 -->
            <section class="dt-progress">
              <h2 class="dt-section-title">
                <el-icon><Promotion /></el-icon>流程进度
              </h2>
              <StatusSteps :status="detail.status" :type="type" />
              <p v-if="isFound && detail.status === 2" class="dt-progress-tip">
                已有失主通过特征验证，双方确认归还后流程结束。
              </p>
            </section>

            <div class="dt-divider" />

            <section class="dt-actions">
              <!-- 招领：申请认领 / 编辑 -->
              <template v-if="isFound">
                <template v-if="claimable">
                  <el-button v-if="!isLoggedIn" type="primary" class="dt-action-main" @click="goLogin">
                    登录后申请认领
                  </el-button>
                  <el-button v-else type="primary" class="dt-action-main" :icon="Stamp" @click="startClaim">
                    申请认领
                  </el-button>
                </template>
                <!-- 自己发布的招领禁止自认领：按钮置灰 + 提示（后端同口径校验） -->
                <el-tooltip
                  v-else-if="isOwner && [1, 2].includes(detail.status)"
                  content="不能认领自己发布的招领物品"
                  placement="top"
                >
                  <span class="dt-action-wrap">
                    <el-button type="primary" class="dt-action-main" :icon="Stamp" disabled>
                      申请认领
                    </el-button>
                  </span>
                </el-tooltip>
                <el-button
                  v-if="isOwner && isEditable"
                  class="dt-action-main"
                  :icon="EditPen"
                  @click="goEdit"
                >
                  编辑信息
                </el-button>
              </template>

              <!-- 寻物：发布招领 / 编辑 -->
              <template v-else>
                <el-button
                  v-if="detail.status === 1"
                  type="primary"
                  class="dt-action-main"
                  :icon="Box"
                  @click="publishFound"
                >
                  我捡到了，去发布招领
                </el-button>
                <el-button
                  v-if="isOwner && isEditable"
                  class="dt-action-main"
                  :icon="EditPen"
                  @click="goEdit"
                >
                  编辑信息
                </el-button>
              </template>

              <!-- AI 匹配分析按钮位（TASK010 接入抽屉） -->
              <el-button
                v-if="isLoggedIn"
                class="dt-action-ai"
                :icon="MagicStick"
                @click="analyzeMatch"
              >
                AI 匹配分析
              </el-button>

              <p class="dt-action-note">
                <template v-if="isFound">
                  {{ isDepotManaged
                    ? '实物由失物招领处保管，请按流程申请认领后到店核验领取。'
                    : '线下联系方式已隐藏，认领与归还通过平台流程完成更安全。' }}
                </template>
                <template v-else>
                  若你在校园里发现了相似物品，发布拾获招领后 AI 将自动为双方匹配提醒。
                </template>
              </p>
            </section>
          </div>
        </aside>
      </div>

      <!-- 相似推荐 -->
      <SimilarStrip :items="detail.similarItems || []" :type="type" :loading="false" />
    </template>

    <!-- 移动端底部操作条 -->
    <div v-if="!loading && !error && detail && mobileBarVisible" class="dt-mobile-bar">
      <div class="dt-mobile-meta">
        <span class="dt-mobile-status" :class="'tone-' + statusMeta.tone">{{ detail.statusLabel }}</span>
        <span class="text-muted">{{ detail.viewCount || 0 }} 次浏览</span>
      </div>
      <el-button
        v-if="isFound && claimable && !isLoggedIn"
        type="primary"
        round
        @click="goLogin"
      >
        登录后认领
      </el-button>
      <el-button v-else-if="isFound && claimable" type="primary" round @click="startClaim">
        申请认领
      </el-button>
      <el-button v-else-if="isOwner && isEditable" round @click="goEdit">编辑信息</el-button>
      <el-button v-else-if="!isFound && detail.status === 1" type="primary" round @click="publishFound">
        我捡到了
      </el-button>
    </div>

    <!-- AI 匹配分析抽屉（SSE 分阶段，登录后可用） -->
    <MatchAnalyzeDrawer
      v-model="matchVisible"
      :item-id="itemId"
      :item-type="type"
      :anchor="matchAnchor"
    />

    <!-- 申请认领对话框（独有特征描述必填；证件卡类提示现场核验） -->
    <ClaimApplyDialog
      v-model="claimVisible"
      :found="claimFoundBrief"
      :preset-lost-id="claimPresetLostId"
    />
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Box, CircleCheck, Clock, Compass, Document, EditPen, Location, MagicStick,
  Promotion, Right, Stamp, View, Warning
} from '@element-plus/icons-vue'
import ItemGallery from '@/components/item/ItemGallery.vue'
import FeatureCard from '@/components/item/FeatureCard.vue'
import PublisherCard from '@/components/item/PublisherCard.vue'
import StatusSteps from '@/components/item/StatusSteps.vue'
import SimilarStrip from '@/components/item/SimilarStrip.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import MatchAnalyzeDrawer from '@/components/match/MatchAnalyzeDrawer.vue'
import ClaimApplyDialog from '@/components/claim/ClaimApplyDialog.vue'
import { getFoundDetailApi } from '@/api/found'
import { getLostDetailApi } from '@/api/lost'
import { foundStatusMeta, lostStatusMeta, isFoundEditable, isLostEditable } from '@/utils/itemStatus'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const itemId = computed(() => Number(route.params.id))
// /found/:id 与 /lost/:id 共用本页，按路由名区分信息类型（:id 正则保证为数字）
const type = computed(() => (route.name === 'lost-detail' ? 'lost' : 'found'))
const isFound = computed(() => type.value === 'found')

/* ---------- 数据加载 ---------- */

const detail = ref(null)
const loading = ref(false)
const error = ref('')

const load = async () => {
  if (!Number.isFinite(itemId.value) || itemId.value <= 0) {
    error.value = '信息不存在或已被删除'
    return
  }
  loading.value = true
  error.value = ''
  detail.value = null
  try {
    const res = isFound.value
      ? await getFoundDetailApi(itemId.value)
      : await getLostDetailApi(itemId.value)
    if (res.success && res.data) {
      detail.value = res.data
      applyClaimIntent()
    } else {
      error.value = res.message || '信息加载失败，请稍后重试'
    }
  } catch (e) {
    error.value = '信息加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

watch([itemId, type], load, { immediate: true })

/* ---------- 展示口径 ---------- */

const statusMeta = computed(() =>
  isFound.value ? foundStatusMeta(detail.value?.status) : lostStatusMeta(detail.value?.status)
)

const errorTitle = computed(() =>
  error.value.includes('审核中') ? '信息暂不可见' : isFound.value ? '招领信息不存在' : '寻物信息不存在'
)

const hallName = computed(() => (isFound.value ? '招领大厅' : '寻物大厅'))

const eventTime = computed(() => {
  const value = isFound.value ? detail.value?.pickupTime : detail.value?.lostTime
  return value ? String(value) : ''
})

const publishTime = computed(() =>
  detail.value?.createTime ? String(detail.value.createTime) : '—'
)

const isLoggedIn = computed(() => userStore.isLoggedIn)
const isOwner = computed(() =>
  isLoggedIn.value && !!detail.value?.publisher?.userId
  && detail.value.publisher.userId === userStore.user?.id
)

// staff 入库代管：source=staff 或已关联实物台账
const isDepotManaged = computed(() =>
  isFound.value && (detail.value?.source === 'staff' || !!detail.value?.depot)
)

// 可申请认领：招领中 / 待认领；本人发布与已归还、已关闭不出现入口
const claimable = computed(() =>
  isFound.value && [1, 2].includes(detail.value?.status) && !isOwner.value
)

const isEditable = computed(() =>
  isFound.value
    ? isFoundEditable(detail.value?.status ?? -1)
    : isLostEditable(detail.value?.status ?? -1)
)

/* ---------- 状态横幅 ---------- */

const banner = computed(() => {
  if (!detail.value) return null
  const item = detail.value

  if (isFound.value && item.status === 3) {
    return { tone: 'returned', icon: CircleCheck, text: '该物品已归还失主，感谢拾获者的善意与失主的配合。' }
  }
  if (isFound.value && item.status === 4) {
    return {
      tone: 'closed',
      icon: Warning,
      text: '该招领信息已关闭，不再接受认领申请。',
      reason: item.closeReason || item.rejectReason
    }
  }
  if (!isFound.value && item.status === 2 && item.matchedFoundId) {
    return {
      tone: 'returned',
      icon: CircleCheck,
      text: '失物已找回，关联拾获招领信息。',
      action: { label: '查看关联招领', handler: () => router.push(`/found/${item.matchedFoundId}`) }
    }
  }
  if (!isFound.value && item.status === 3) {
    return {
      tone: 'closed',
      icon: Warning,
      text: '该寻物启事已关闭。',
      reason: item.closeReason || item.rejectReason
    }
  }
  if (item.status === 0) {
    return {
      tone: 'auditing',
      icon: Clock,
      text: '信息正在平台审核中，审核通过后将在大厅公开展示。'
    }
  }
  return null
})

/* ---------- 操作 ---------- */

const backHall = () => router.push(isFound.value ? '/found' : '/lost')

const goHallWithCategory = () => router.push({
  path: isFound.value ? '/found' : '/lost',
  query: { categoryId: detail.value?.categoryId || undefined }
})

const goLogin = () => router.push('/login')

const goEdit = () => router.push({
  path: isFound.value ? '/publish/found' : '/publish/lost',
  query: { id: detail.value?.id }
})

const publishFound = () => router.push('/publish/found')

/* ---------- 申请认领 ---------- */

const claimVisible = ref(false)
const claimPresetLostId = ref(null)

const claimFoundBrief = computed(() => {
  const item = detail.value
  if (!item) return null
  return {
    id: item.id,
    title: item.title,
    categoryName: item.categoryName,
    sensitive: !!item.sensitive
  }
})

const startClaim = () => {
  claimPresetLostId.value = null
  claimVisible.value = true
}

// 从匹配报告跳转携带 ?claim=1&lostItemId=xx：详情就绪后自动打开申请对话框
const applyClaimIntent = () => {
  if (route.query.claim !== '1' || !claimable.value) return
  claimPresetLostId.value = route.query.lostItemId ? Number(route.query.lostItemId) : null
  claimVisible.value = true
  const { claim, lostItemId, ...rest } = route.query
  router.replace({ query: rest })
}

/* ---------- AI 匹配分析抽屉 ---------- */

const matchVisible = ref(false)

// 抽屉头部锚点摘要（标题/分类/时间/地点）
const matchAnchor = computed(() => {
  const item = detail.value
  if (!item) return null
  return {
    title: item.title,
    categoryName: item.categoryName,
    pickupTime: item.pickupTime,
    lostTime: item.lostTime,
    locationName: item.locationName
  }
})

const analyzeMatch = () => {
  matchVisible.value = true
}

/* ---------- 移动端底部操作条 ---------- */

const mobileBarVisible = computed(() =>
  (isFound.value && claimable.value)
  || (isOwner.value && isEditable.value)
  || (!isFound.value && detail.value?.status === 1)
)
</script>

<style scoped>
.item-detail {
  padding: 4px 2px 36px;
}

/* ---------- 骨架 ---------- */

.dt-skeleton-crumbs {
  width: 320px;
  height: 14px;
  border-radius: 6px;
  background: rgba(31, 35, 41, 0.06);
  animation: dt-pulse 1.4s ease-in-out infinite;
}

.dt-skeleton-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(320px, 1fr);
  gap: 18px;
  margin-top: 16px;
}

.dt-skeleton-main,
.dt-skeleton-side {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: #fff;
}

.dt-skeleton-gallery {
  aspect-ratio: 4 / 3;
  border-radius: var(--lf-radius);
  background: rgba(31, 35, 41, 0.06);
}

.dt-skeleton-line {
  height: 14px;
  border-radius: 6px;
  background: rgba(31, 35, 41, 0.06);
  animation: dt-pulse 1.4s ease-in-out infinite;
}

.dt-skeleton-line.is-w40 { width: 40%; }
.dt-skeleton-line.is-w50 { width: 50%; }
.dt-skeleton-line.is-w60 { width: 60%; }
.dt-skeleton-line.is-w75 { width: 75%; }
.dt-skeleton-line.is-w80 { width: 80%; }
.dt-skeleton-line.is-w90 { width: 90%; }

@keyframes dt-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.55; }
}

/* ---------- 面包屑 ---------- */

.dt-crumbs {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  margin-bottom: 12px;
  overflow: hidden;
  white-space: nowrap;
}

.dt-crumb {
  cursor: pointer;
  transition: color var(--lf-transition);
}

.dt-crumb:hover {
  color: var(--lf-primary);
}

.dt-crumb.is-current {
  color: var(--lf-text-secondary);
  cursor: default;
  overflow: hidden;
  text-overflow: ellipsis;
  min-width: 0;
  flex-shrink: 1;
}

.dt-crumb-sep {
  opacity: 0.5;
}

/* ---------- 页头 ---------- */

.dt-head {
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-bottom: 14px;
}

.dt-chips {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.dt-chips .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.85;
}

.dt-title {
  font-size: 22px;
  font-weight: 600;
  line-height: 1.4;
  color: var(--lf-text);
}

.dt-meta {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  margin-top: 10px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
}

.dt-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.dt-meta-item .el-icon {
  font-size: 13px;
  opacity: 0.65;
}

/* ---------- 横幅与提示 ---------- */

.dt-banner {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 14px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  margin-bottom: 10px;
}

.dt-banner.is-returned {
  background: rgba(47, 125, 81, 0.05);
  border-color: rgba(47, 125, 81, 0.22);
}

.dt-banner.is-closed {
  background: var(--lf-bg-soft);
}

.dt-banner.is-auditing {
  background: rgba(180, 83, 9, 0.05);
  border-color: rgba(180, 83, 9, 0.22);
}

.dt-banner-icon {
  font-size: 17px;
  margin-top: 3px;
  flex-shrink: 0;
}

.is-returned .dt-banner-icon {
  color: #2f7d51;
}

.is-closed .dt-banner-icon {
  color: var(--lf-text-muted);
}

.is-auditing .dt-banner-icon {
  color: #b45309;
}

.dt-banner-body {
  display: flex;
  align-items: center;
  gap: 14px;
  justify-content: space-between;
  flex: 1;
  min-width: 0;
  flex-wrap: wrap;
}

.dt-banner-text {
  font-size: 13px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
  margin: 0;
}

.dt-banner-reason {
  color: var(--lf-text-muted);
}

.dt-banner-action {
  padding: 0;
  flex-shrink: 0;
}

.dt-banner-action-icon {
  margin-left: 2px;
}

.dt-notice {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: #b45309;
  background: rgba(180, 83, 9, 0.05);
  border: 1px solid rgba(180, 83, 9, 0.2);
  border-radius: var(--lf-radius);
  padding: 8px 14px;
  margin-bottom: 10px;
}

.dt-notice .el-icon {
  font-size: 14px;
  flex-shrink: 0;
}

/* ---------- 主体双栏 ---------- */

.dt-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(320px, 1fr);
  gap: 18px;
  align-items: start;
}

.dt-main {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.dt-desc {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 18px 20px;
}

.dt-section-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
  margin: 0 0 12px;
}

.dt-section-title .el-icon {
  font-size: 15px;
  color: var(--lf-primary);
  opacity: 0.85;
}

.dt-desc-text {
  font-size: 14px;
  line-height: 1.8;
  color: var(--lf-text-secondary);
  white-space: pre-wrap;
  word-break: break-word;
  margin: 0;
}

/* ---------- 右侧信息面板 ---------- */

.dt-side {
  position: sticky;
  top: 12px;
  min-width: 0;
}

.dt-panel {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 18px 20px 20px;
}

.dt-divider {
  height: 1px;
  background: var(--lf-border-light);
  margin: 16px 0;
}

.dt-facts {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.dt-facts .dt-section-title {
  margin-bottom: 4px;
}

.dt-fact {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.dt-fact-label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.dt-fact-label .el-icon {
  font-size: 12.5px;
  opacity: 0.65;
}

.dt-fact-value {
  font-size: 13.5px;
  color: var(--lf-text);
  font-weight: 500;
  padding-left: 17px;
  line-height: 1.55;
}

.dt-fact-sub {
  display: block;
  font-size: 12.5px;
  font-weight: 400;
  color: var(--lf-text-muted);
}

.dt-progress-tip {
  font-size: 12px;
  color: var(--lf-text-muted);
  margin: 12px 0 0;
  line-height: 1.7;
}

/* ---------- 操作区 ---------- */

.dt-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.dt-actions .el-button {
  width: 100%;
  margin-left: 0;
}

/* 置灰的自认领按钮：tooltip 需要非 disabled 元素承接，包一层占满宽度 */
.dt-action-wrap {
  display: block;
  width: 100%;
}

.dt-action-note {
  font-size: 12px;
  line-height: 1.7;
  color: var(--lf-text-muted);
  margin: 2px 0 0;
}

/* ---------- 移动端底部操作条 ---------- */

.dt-mobile-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 90;
  display: none;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 16px calc(10px + env(safe-area-inset-bottom));
  background: rgba(255, 255, 255, 0.96);
  border-top: 1px solid var(--lf-border-light);
}

.dt-mobile-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  min-width: 0;
}

.dt-mobile-status {
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  padding: 0 9px;
  line-height: 20px;
  font-size: 12px;
  white-space: nowrap;
}

.dt-mobile-status.tone-open {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.dt-mobile-status.tone-claiming {
  color: #0e7490;
  border-color: rgba(14, 116, 144, 0.3);
}

.dt-mobile-status.tone-returned {
  color: #2f7d51;
  border-color: rgba(47, 125, 81, 0.3);
}

.dt-mobile-status.tone-auditing {
  color: #b45309;
  border-color: rgba(180, 83, 9, 0.3);
}

.dt-mobile-status.tone-closed {
  color: var(--lf-text-muted);
}

/* ---------- 响应式 ---------- */

@media (max-width: 1024px) {
  .dt-grid {
    grid-template-columns: 1fr;
  }

  .dt-side {
    position: static;
  }
}

@media (max-width: 768px) {
  .item-detail {
    padding-bottom: 84px;
  }

  /* 面包屑过长时隐藏中间层级，只留大厅与标题 */
  .dt-crumb:nth-child(3),
  .dt-crumb-sep:last-of-type {
    display: none;
  }

  .dt-title {
    font-size: 19px;
  }

  .dt-meta {
    gap: 10px 14px;
  }

  .dt-panel,
  .dt-desc {
    padding: 15px 16px 16px;
  }

  .dt-mobile-bar {
    display: flex;
  }
}
</style>
