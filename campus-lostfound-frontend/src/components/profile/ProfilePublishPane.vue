<template>
  <div class="pp-pane">
    <header class="pane-head">
      <div class="pane-head__main">
        <h2 class="pane-head__title">我的发布</h2>
        <p class="pane-head__sub text-muted">管理拾获招领与寻物启事：编辑重新提交、主动关闭下架，已关闭信息可再次编辑上架</p>
      </div>
      <div class="pane-head__actions">
        <el-button :icon="Plus" @click="goPublish('found')">发布招领</el-button>
        <el-button type="primary" :icon="Plus" @click="goPublish('lost')">发布寻物</el-button>
      </div>
    </header>

    <div class="pp-card">
    <div class="pp-toolbar">
      <el-segmented v-model="tab" :options="TAB_OPTIONS" @change="switchTab" />
      <div class="pp-filters">
        <button
          v-for="option in statusOptions"
          :key="String(option.value)"
          type="button"
          class="pp-filter"
          :class="{ 'is-active': status === option.value }"
          @click="setStatus(option.value)"
        >
          {{ option.label }}
        </button>
      </div>
      <span class="pp-total text-muted">共 {{ total }} 条</span>
    </div>

    <div v-loading="loading" class="pp-list">
      <div v-if="!loading && !rows.length" class="pp-empty">
        <el-icon class="pp-empty-icon"><Box /></el-icon>
        <div class="pp-empty-text text-muted">
          {{ status === null ? '还没有发布过' + tabLabel + '信息，去发布第一条吧' : '该状态下暂无信息' }}
        </div>
        <el-button v-if="status === null" type="primary" :icon="Plus" @click="goPublish(tab)">
          发布{{ tab === 'found' ? '招领' : '寻物' }}
        </el-button>
      </div>

      <article v-for="item in rows" :key="item.id" class="pp-row">
        <el-image
          :src="formatImageUrl(item.coverImage)"
          fit="cover"
          class="pp-cover"
          :preview-src-list="item.coverImage ? [formatImageUrl(item.coverImage)] : []"
          hide-on-click-modal
        >
          <template #error>
            <div class="pp-cover pp-cover-fallback"><el-icon><Picture /></el-icon></div>
          </template>
        </el-image>

        <div class="pp-main">
          <div class="pp-title-line">
            <router-link :to="detailPath(item)" class="pp-item-title">{{ item.title }}</router-link>
            <span class="lf-status" :class="'tone-' + statusMeta(item).tone">{{ statusMeta(item).label }}</span>
          </div>
          <div class="pp-meta">
            <span class="chip">{{ item.categoryName || '未分类' }}</span>
            <span class="pp-meta-item text-muted">
              <el-icon><Clock /></el-icon>{{ timeText(item) }}{{ shortTime(item) }}
            </span>
            <span class="pp-meta-item text-muted">
              <el-icon><Location /></el-icon>{{ item.locationName || '未填写地点' }}{{ item.locationDetail ? ' · ' + item.locationDetail : '' }}
            </span>
            <span v-if="item.sensitive" class="pp-mask text-muted">证件卡类 · 标题已脱敏</span>
          </div>
          <div v-if="reasonText(item)" class="pp-reason">
            <el-icon><WarningFilled /></el-icon>{{ reasonText(item) }}
          </div>
        </div>

        <div class="pp-side">
          <div class="pp-stats text-muted">
            <span><el-icon><View /></el-icon>{{ item.viewCount || 0 }}</span>
            <span><el-icon><Picture /></el-icon>{{ item.imageCount || 0 }} 张</span>
            <span>发布于 {{ shortDate(item.createTime) }}</span>
          </div>
          <div class="pp-actions">
            <el-button
              v-if="isFoundTab && (item.status === 1 || item.status === 2)"
              size="small"
              text
              :icon="Stamp"
              @click="goClaims"
            >认领</el-button>
            <el-button v-if="isEditable(item)" size="small" :icon="EditPen" @click="editItem(item)">编辑</el-button>
            <el-button v-else-if="isRelistable(item)" size="small" :icon="RefreshRight" @click="editItem(item)">重新上架</el-button>
            <el-button v-if="isClosable(item)" size="small" text :icon="CircleClose" @click="openClose(item)">关闭</el-button>
          </div>
        </div>
      </article>
    </div>

    <div v-if="total > pageSize" class="pp-pagination">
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

    <!-- 主动关闭（下架）对话框 -->
    <el-dialog v-model="closeVisible" title="关闭并下架信息" width="440px" append-to-body>
      <div class="pp-close-body">
        <p class="text-muted">
          关闭后「<span class="pp-close-title">{{ closeTarget?.title }}</span>」将从大厅下架且不再被匹配，
          如物品已找回或信息不再有效可执行关闭；后续仍可编辑重新上架。
        </p>
        <el-input
          v-model="closeReason"
          type="textarea"
          :rows="3"
          maxlength="200"
          show-word-limit
          resize="none"
          placeholder="请填写关闭原因（2-200 字），如：物品已自行找回"
        />
      </div>
      <template #footer>
        <el-button @click="closeVisible = false">取消</el-button>
        <el-button type="primary" :loading="closing" :disabled="closeReason.trim().length < 2" @click="submitClose">
          确认关闭
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Plus, Picture, Clock, Location, View, EditPen, CircleClose, WarningFilled, Box, Stamp, RefreshRight
} from '@element-plus/icons-vue'
import { getFoundMineApi, closeFoundApi } from '@/api/found'
import { getLostMineApi, closeLostApi } from '@/api/lost'
import { formatImageUrl } from '@/utils/url'
import { foundStatusMeta, lostStatusMeta, isFoundEditable, isLostEditable, isFoundClosable, isLostClosable } from '@/utils/itemStatus'

/**
 * 个人中心 - 我的发布：招领/寻物双 tab + 状态筛选
 * 操作：查看详情 / 编辑（重新提交回待审核）/ 关闭下架 / 已关闭后重新上架（走编辑再提交）/ 关联认领队列
 */
const TAB_OPTIONS = [
  { label: '拾获招领', value: 'found' },
  { label: '寻物启事', value: 'lost' }
]

const FOUND_FILTERS = [
  { label: '全部', value: null },
  { label: '待审核', value: 0 },
  { label: '招领中', value: 1 },
  { label: '待认领', value: 2 },
  { label: '已归还', value: 3 },
  { label: '已关闭', value: 4 }
]

const LOST_FILTERS = [
  { label: '全部', value: null },
  { label: '待审核', value: 0 },
  { label: '寻找中', value: 1 },
  { label: '已找到', value: 2 },
  { label: '已关闭', value: 3 }
]

const router = useRouter()

const tab = ref('found')
const status = ref(null)
const pageNum = ref(1)
const pageSize = 8
const rows = ref([])
const total = ref(0)
const loading = ref(false)

const closeVisible = ref(false)
const closeTarget = ref(null)
const closeReason = ref('')
const closing = ref(false)

const isFoundTab = computed(() => tab.value === 'found')
const tabLabel = computed(() => (isFoundTab.value ? '招领' : '寻物'))
const statusOptions = computed(() => (isFoundTab.value ? FOUND_FILTERS : LOST_FILTERS))

const statusMeta = (item) => (isFoundTab.value ? foundStatusMeta(item.status) : lostStatusMeta(item.status))
const timeText = () => (isFoundTab.value ? '拾获于 ' : '丢失于 ')
const shortTime = (item) => {
  const value = isFoundTab.value ? item.pickupTime : item.lostTime
  return value ? String(value).slice(5, 16) : '—'
}
const shortDate = (value) => (value ? String(value).slice(5, 16) : '')
const detailPath = (item) => (isFoundTab.value ? `/found/${item.id}` : `/lost/${item.id}`)

const isEditable = (item) => (isFoundTab.value ? isFoundEditable(item.status) : isLostEditable(item.status))
const isClosable = (item) => (isFoundTab.value ? isFoundClosable(item.status) : isLostClosable(item.status))
// 已关闭且可再编辑（编辑重新提交即回待审核，即"重新上架"）
const isRelistable = (item) => !isEditable(item) && (isFoundTab.value ? item.status === 4 : item.status === 3)

const reasonText = (item) => {
  if (item.rejectReason) return `驳回原因：${item.rejectReason}`
  if (item.closeReason) return `关闭原因：${item.closeReason}`
  return ''
}

const load = async () => {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize, status: status.value }
    const res = isFoundTab.value ? await getFoundMineApi(params) : await getLostMineApi(params)
    if (res.success) {
      rows.value = res.data?.records || []
      total.value = Number(res.data?.total || 0)
    }
  } finally {
    loading.value = false
  }
}

const switchTab = () => {
  status.value = null
  pageNum.value = 1
  load()
}

const setStatus = (value) => {
  if (status.value === value) return
  status.value = value
  pageNum.value = 1
  load()
}

const goPublish = (type) => router.push(type === 'lost' ? '/publish/lost' : '/publish/found')

const editItem = (item) => {
  router.push({ path: isFoundTab.value ? '/publish/found' : '/publish/lost', query: { id: item.id } })
}

const goClaims = () => router.push({ path: '/claim', query: { view: 'received' } })

const openClose = (item) => {
  closeTarget.value = item
  closeReason.value = ''
  closeVisible.value = true
}

const submitClose = async () => {
  if (!closeTarget.value) return
  const reason = closeReason.value.trim()
  if (reason.length < 2) {
    ElMessage.warning('关闭原因至少 2 个字')
    return
  }
  closing.value = true
  try {
    const res = isFoundTab.value
      ? await closeFoundApi(closeTarget.value.id, reason)
      : await closeLostApi(closeTarget.value.id, reason)
    if (res.success) {
      ElMessage.success('信息已关闭并下架')
      closeVisible.value = false
      load()
    } else {
      ElMessage.error(res.message || '关闭失败，请稍后重试')
    }
  } finally {
    closing.value = false
  }
}

load()
</script>

<style scoped>
.pp-pane {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.pane-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.pp-card {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 6px 22px 20px;
}

.pane-head__title {
  font-size: 18px;
  font-weight: 600;
  color: var(--lf-text);
}

.pane-head__sub {
  margin-top: 4px;
  font-size: 12.5px;
  max-width: 520px;
}

.pane-head__actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

.pp-toolbar {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  padding: 14px 0 4px;
}

.pp-filters {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.pp-filter {
  border: 1px solid transparent;
  background: transparent;
  border-radius: 999px;
  padding: 2px 12px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.pp-filter:hover {
  color: var(--lf-primary);
}

.pp-filter.is-active {
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
}

.pp-total {
  margin-left: auto;
  font-size: 12.5px;
}

.pp-list {
  min-height: 220px;
}

.pp-row {
  display: flex;
  gap: 14px;
  padding: 16px 2px;
  border-bottom: 1px solid var(--lf-border-light);
}

.pp-row:last-child {
  border-bottom: none;
}

.pp-cover {
  width: 76px;
  height: 76px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
}

.pp-cover-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
  font-size: 20px;
  background: var(--lf-bg-soft);
  cursor: default;
}

.pp-main {
  flex: 1;
  min-width: 0;
}

.pp-title-line {
  display: flex;
  align-items: center;
  gap: 10px;
}

.pp-item-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--lf-text);
  text-decoration: none;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color var(--lf-transition);
}

.pp-item-title:hover {
  color: var(--lf-primary);
}

.lf-status {
  flex-shrink: 0;
}

.pp-meta {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-top: 8px;
  font-size: 12.5px;
}

.pp-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.pp-meta-item .el-icon {
  font-size: 13px;
  opacity: 0.65;
}

.pp-mask {
  font-size: 12px;
}

.pp-reason {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: #b45309;
  margin-top: 7px;
}

.pp-reason .el-icon {
  font-size: 13px;
  flex-shrink: 0;
}

.pp-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
  flex-shrink: 0;
}

.pp-stats {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12px;
}

.pp-stats span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.pp-stats .el-icon {
  font-size: 13px;
  opacity: 0.65;
}

.pp-actions {
  display: flex;
  gap: 8px;
}

.pp-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 56px 20px;
}

.pp-empty-icon {
  font-size: 44px;
  color: rgba(37, 99, 235, 0.35);
}

.pp-empty-text {
  font-size: 13px;
}

.pp-pagination {
  display: flex;
  justify-content: center;
  padding-top: 18px;
}

.pp-close-body p {
  font-size: 13px;
  line-height: 1.7;
  margin-bottom: 12px;
}

.pp-close-title {
  color: var(--lf-text);
  font-weight: 500;
}

@media (max-width: 768px) {
  .pp-card {
    padding: 4px 14px 16px;
  }

  .pane-head {
    flex-direction: column;
    align-items: stretch;
  }

  .pane-head__actions {
    justify-content: flex-end;
  }

  .pp-total {
    margin-left: 0;
    width: 100%;
  }

  .pp-row {
    flex-wrap: wrap;
  }

  .pp-side {
    flex-direction: row;
    align-items: center;
    width: 100%;
    justify-content: space-between;
  }

  .pp-cover {
    width: 64px;
    height: 64px;
  }
}
</style>
