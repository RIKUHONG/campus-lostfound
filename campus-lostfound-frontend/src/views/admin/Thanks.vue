<template>
  <div class="thx-page">
    <header class="page-head">
      <div>
        <h2 class="page-head__title">感谢墙运营</h2>
        <p class="page-head__sub">
          归还完成后的双向感谢内容审核与运营：精选优质感谢联动首页与感谢墙精选区，
          隐藏违规内容并通知发表人
        </p>
      </div>
      <el-button :icon="RefreshIcon" @click="reload">刷新</el-button>
    </header>

    <div class="thx-grid">
      <!-- 主列：筛选 + 行式列表 -->
      <div class="thx-main">
        <div class="card thx-filters">
          <el-input
            v-model="keyword"
            placeholder="搜索感谢内容关键词"
            :prefix-icon="SearchIcon"
            clearable
            class="thx-filters__keyword"
            @input="debouncedReload"
          />
          <div class="thx-filters__segs">
            <div class="thx-seg">
              <button
                v-for="option in DIRECTIONS"
                :key="String(option.value)"
                type="button"
                class="thx-seg__btn"
                :class="{ 'is-active': direction === option.value }"
                @click="switchDirection(option.value)"
              >
                {{ option.label }}
              </button>
            </div>
            <div class="thx-seg">
              <button
                v-for="option in SCOPES"
                :key="option.label"
                type="button"
                class="thx-seg__btn"
                :class="{ 'is-active': scope === option.value }"
                @click="switchScope(option.value)"
              >
                {{ option.label }}
                <em v-if="option.count !== undefined">{{ option.count }}</em>
              </button>
            </div>
          </div>
        </div>

        <div class="card thx-list" v-loading="loading">
          <template v-if="rows.length">
            <article
              v-for="row in rows"
              :key="row.id"
              class="thx-row"
              :class="{ 'is-hidden': row.hidden, 'is-featured': row.featured }"
            >
              <div class="thx-row__head">
                <el-avatar :size="26" :src="formatAvatarUrl(row.fromUser?.avatar)">
                  <el-icon :size="12"><User /></el-icon>
                </el-avatar>
                <span class="thx-row__name">{{ displayName(row.fromUser, '爱心同学') }}</span>
                <el-icon class="thx-row__arrow"><Right /></el-icon>
                <span class="thx-row__name">{{ displayName(row.toUser, '拾获人') }}</span>
                <span class="chip">{{ row.directionLabel || '感谢' }}</span>
                <span v-if="row.featured" class="thx-row__featured"><el-icon><Star /></el-icon>精选</span>
                <span v-if="row.hidden" class="lf-status tone-danger">已隐藏</span>
                <span class="thx-row__time text-muted">{{ timeText(row.createTime) }}</span>
              </div>

              <p class="thx-row__content">{{ row.content }}</p>

              <div class="thx-row__foot">
                <el-rate
                  :model-value="row.rating"
                  disabled
                  size="small"
                  void-color="rgba(31, 35, 41, 0.16)"
                />
                <span
                  v-if="row.claim?.foundTitle"
                  class="thx-row__item"
                  :title="row.claim.foundTitle"
                  @click="openFound(row.claim.foundItemId)"
                >
                  <el-icon><Box /></el-icon>{{ row.claim.foundTitle }}
                </span>
                <span class="thx-row__claim text-muted">{{ row.claim?.claimNo || '' }}</span>
                <span class="thx-row__actions">
                  <el-button
                    v-if="!row.hidden"
                    text
                    size="small"
                    :type="row.featured ? 'primary' : ''"
                    :icon="Star"
                    :loading="actingId === row.id"
                    @click="toggleFeatured(row)"
                  >
                    {{ row.featured ? '取消精选' : '精选' }}
                  </el-button>
                  <el-button
                    text
                    size="small"
                    :type="row.hidden ? 'primary' : 'danger'"
                    :loading="actingId === row.id"
                    @click="toggleHidden(row)"
                  >
                    {{ row.hidden ? '恢复展示' : '隐藏' }}
                  </el-button>
                </span>
              </div>
            </article>
          </template>

          <EmptyState
            v-else-if="!loading"
            icon="ChatDotRound"
            title="暂无符合条件的感谢"
            description="调整关键词或筛选条件后重试；感谢在归还完成后由双方互评产生"
          />

          <div v-if="total > pageSize" class="thx-pagination">
            <el-pagination
              v-model:current-page="pageNum"
              :page-size="pageSize"
              :total="total"
              layout="prev, pager, next"
              background
              @current-change="load"
            />
          </div>
        </div>
      </div>

      <!-- 侧栏：运营概览（文本行指标，非色块卡片）+ 运营口径说明 -->
      <aside class="thx-side">
        <section class="card thx-panel">
          <h4 class="thx-panel__title">运营概览</h4>
          <div class="thx-panel__rows">
            <div class="thx-metric">
              <span class="text-muted">前台可见</span>
              <em>{{ stats.visibleCount }}</em>
            </div>
            <div class="thx-metric">
              <span class="text-muted">精选中</span>
              <em>{{ stats.featuredCount }}</em>
            </div>
            <div class="thx-metric">
              <span class="text-muted">已隐藏</span>
              <em>{{ stats.hiddenCount }}</em>
            </div>
            <div class="thx-metric">
              <span class="text-muted">全部感谢</span>
              <em>{{ stats.totalCount }}</em>
            </div>
            <div class="thx-metric">
              <span class="text-muted">平均星级</span>
              <em>{{ stats.avgRating != null ? stats.avgRating.toFixed(1) : '—' }}</em>
            </div>
          </div>
          <p class="thx-panel__note text-muted">统计为全量口径，不随列表筛选变化</p>
        </section>

        <section class="card thx-panel">
          <h4 class="thx-panel__title">运营口径</h4>
          <ul class="thx-tips">
            <li>精选后立即进入首页精选区与感谢墙精选位，并站内信通知发表人</li>
            <li>隐藏用于违规内容处置：前台即刻不可见，连带取消精选并通知发表人</li>
            <li>隐藏中的记录不可精选，恢复展示后可重新精选</li>
            <li>列表默认精选优先、时间倒序；点击物品标题可回看招领详情</li>
          </ul>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Box,
  Refresh as RefreshIcon,
  Right,
  Search as SearchIcon,
  Star,
  User
} from '@element-plus/icons-vue'
import { getAdminThanksApi, setThanksFeaturedApi, setThanksHiddenApi } from '@/api/thanks'
import { formatAvatarUrl } from '@/utils/url'
import EmptyState from '@/components/common/EmptyState.vue'

const DIRECTIONS = [
  { value: null, label: '全部方向' },
  { value: 'thanks_to_finder', label: '致拾获方' },
  { value: 'thanks_to_owner', label: '致失主' }
]

const keyword = ref('')
const direction = ref(null)
/** scope: null 全部 / featured 精选中 / hidden 已隐藏 */
const scope = ref(null)

const rows = ref([])
const stats = ref({})
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const loading = ref(false)
const actingId = ref(null)

const SCOPES = computed(() => [
  { label: '全部', value: null, count: Number(stats.value.totalCount || 0) },
  { label: '精选中', value: 'featured', count: Number(stats.value.featuredCount || 0) },
  { label: '已隐藏', value: 'hidden', count: Number(stats.value.hiddenCount || 0) }
])

const displayName = (user, fallback) => {
  if (!user?.nickname) return fallback
  return user.role === 'staff' ? '失物招领处' : user.nickname
}

const timeText = (value) => (value ? String(value).replace('T', ' ').slice(0, 19) : '—')

const load = async () => {
  loading.value = true
  try {
    const res = await getAdminThanksApi({
      pageNum: pageNum.value,
      pageSize,
      keyword: keyword.value.trim() || undefined,
      direction: direction.value || undefined,
      featured: scope.value === 'featured' ? true : undefined,
      hidden: scope.value === 'hidden' ? true : undefined
    })
    if (res.success) {
      rows.value = res.data?.page?.records || []
      total.value = Number(res.data?.page?.total || 0)
      stats.value = {
        totalCount: res.data?.totalCount,
        visibleCount: res.data?.visibleCount,
        featuredCount: res.data?.featuredCount,
        hiddenCount: res.data?.hiddenCount,
        avgRating: res.data?.avgRating
      }
    }
  } finally {
    loading.value = false
  }
}

const reload = () => {
  pageNum.value = 1
  load()
}

let debounceTimer = null
const debouncedReload = () => {
  clearTimeout(debounceTimer)
  debounceTimer = setTimeout(reload, 300)
}

const switchDirection = (value) => {
  if (direction.value === value) return
  direction.value = value
  reload()
}

const switchScope = (value) => {
  if (scope.value === value) return
  scope.value = value
  reload()
}

const toggleFeatured = async (row) => {
  actingId.value = row.id
  try {
    if (row.featured) {
      await ElMessageBox.confirm('取消后该感谢将退出首页精选区与感谢墙精选位，确认取消？', '取消精选', {
        confirmButtonText: '确认取消精选',
        cancelButtonText: '再想想'
      })
    }
    const res = await setThanksFeaturedApi(row.id, !row.featured)
    if (res.success) {
      ElMessage.success(res.message || '操作成功')
      load()
    }
  } catch {
    /* 用户取消确认 */
  } finally {
    actingId.value = null
  }
}

const toggleHidden = async (row) => {
  if (row.hidden) {
    actingId.value = row.id
    try {
      const res = await setThanksHiddenApi(row.id, false)
      if (res.success) {
        ElMessage.success(res.message || '已恢复展示')
        load()
      }
    } finally {
      actingId.value = null
    }
    return
  }
  try {
    await ElMessageBox.confirm(
      '隐藏后该感谢前台即刻不可见（连带取消精选），并站内信通知发表人。用于违规内容处置，确认隐藏？',
      '隐藏确认',
      { confirmButtonText: '确认隐藏', cancelButtonText: '再想想', type: 'warning' }
    )
  } catch {
    return
  }
  actingId.value = row.id
  try {
    const res = await setThanksHiddenApi(row.id, true)
    if (res.success) {
      ElMessage.success(res.message || '已隐藏')
      load()
    }
  } finally {
    actingId.value = null
  }
}

const openFound = (id) => {
  if (id) window.open(`/found/${id}`, '_blank')
}

onMounted(load)
</script>

<style scoped>
.thx-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-head__title {
  font-size: 20px;
  font-weight: 600;
  color: var(--lf-text);
}

.page-head__sub {
  margin-top: 4px;
  font-size: 13px;
  color: var(--lf-text-muted);
  max-width: 640px;
  line-height: 1.7;
}

/* 主列 + 侧栏双栏 */
.thx-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 272px;
  gap: 16px;
  align-items: start;
}

.thx-main {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.thx-filters {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 14px;
}

.thx-filters__keyword {
  width: 240px;
}

.thx-filters__segs {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.thx-seg {
  display: inline-flex;
  gap: 3px;
  padding: 3px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: var(--lf-bg-soft);
}

.thx-seg__btn {
  padding: 5px 12px;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  font-size: 12.5px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  white-space: nowrap;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  transition: background-color var(--lf-transition), color var(--lf-transition);
}

.thx-seg__btn:hover {
  color: var(--lf-primary);
}

.thx-seg__btn.is-active {
  background: #fff;
  color: var(--lf-primary);
  font-weight: 500;
  box-shadow: 0 1px 2px rgba(31, 35, 41, 0.06);
}

.thx-seg__btn em {
  font-style: normal;
  font-size: 11.5px;
  color: var(--lf-text-muted);
  font-variant-numeric: tabular-nums;
}

.thx-seg__btn.is-active em {
  color: var(--lf-primary);
}

/* 行式列表（非卡片套卡片） */
.thx-list {
  padding: 4px 16px;
  min-height: 240px;
}

.thx-row {
  display: flex;
  flex-direction: column;
  gap: 9px;
  padding: 15px 0;
}

.thx-row + .thx-row {
  border-top: 1px solid var(--lf-border-light);
}

.thx-row.is-hidden .thx-row__content {
  color: var(--lf-text-muted);
  text-decoration: line-through;
  text-decoration-color: rgba(31, 35, 41, 0.22);
}

.thx-row__head {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
  min-width: 0;
}

.thx-row__name {
  font-size: 13px;
  font-weight: 500;
  color: var(--lf-text);
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.thx-row__arrow {
  font-size: 12px;
  color: var(--lf-text-muted);
}

.thx-row__head .chip {
  font-size: 11px;
  padding: 0 8px;
  line-height: 18px;
}

.thx-row__featured {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 11px;
  color: #b45309;
  border: 1px solid rgba(180, 83, 9, 0.32);
  border-radius: 999px;
  padding: 0 8px;
  line-height: 18px;
}

.thx-row__featured .el-icon {
  font-size: 11px;
}

.thx-row__time {
  font-size: 11.5px;
  margin-left: auto;
}

.thx-row__content {
  font-size: 13.5px;
  line-height: 1.8;
  color: var(--lf-text-secondary);
  white-space: pre-wrap;
  word-break: break-word;
  margin: 0;
}

.thx-row__foot {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.thx-row__item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--lf-primary);
  max-width: 190px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
}

.thx-row__item .el-icon {
  font-size: 12px;
  opacity: 0.75;
  flex-shrink: 0;
}

.thx-row__item:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.thx-row__claim {
  font-size: 11.5px;
  font-variant-numeric: tabular-nums;
}

.thx-row__actions {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
}

.thx-pagination {
  display: flex;
  justify-content: flex-end;
  padding: 10px 0 8px;
}

/* 侧栏：文本行指标 + 口径说明 */
.thx-side {
  display: flex;
  flex-direction: column;
  gap: 12px;
  position: sticky;
  top: 16px;
}

.thx-panel {
  padding: 14px 16px;
}

.thx-panel__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lf-text);
  margin-bottom: 6px;
}

.thx-metric {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  padding: 8px 0;
  font-size: 12.5px;
  border-bottom: 1px solid var(--lf-border-light);
}

.thx-metric:last-of-type {
  border-bottom: none;
}

.thx-metric em {
  font-style: normal;
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text-secondary);
  font-variant-numeric: tabular-nums;
}

.thx-panel__note {
  font-size: 11.5px;
  margin-top: 8px;
}

.thx-tips {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.thx-tips li {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lf-text-secondary);
  padding-left: 12px;
  position: relative;
}

.thx-tips li::before {
  content: '';
  position: absolute;
  left: 0;
  top: 8px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--lf-border);
}

@media (max-width: 768px) {
  .page-head {
    flex-direction: column;
    align-items: stretch;
  }

  .thx-grid {
    grid-template-columns: 1fr;
  }

  .thx-side {
    position: static;
  }

  .thx-filters__keyword {
    width: 100%;
  }

  .thx-row__time {
    margin-left: 0;
    width: 100%;
  }

  .thx-row__actions {
    margin-left: 0;
  }
}
</style>
