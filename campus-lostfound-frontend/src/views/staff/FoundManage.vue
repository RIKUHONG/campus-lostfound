<template>
  <div class="found-manage">
    <!-- 页头 -->
    <header class="fm-header">
      <div class="fm-header-main">
        <div class="fm-title-row">
          <el-icon class="fm-title-icon"><Tickets /></el-icon>
          <h1 class="fm-title">招领信息管理</h1>
        </div>
        <p class="fm-subtitle text-muted">
          招领处发布与实物入库生成的招领信息统一在此追踪，可编辑重新提交或主动下架
        </p>
      </div>
      <div class="fm-header-actions">
        <el-button :icon="Box" @click="router.push('/staff/inbound')">去入库</el-button>
        <el-button :icon="Refresh" :loading="loading" @click="reload">刷新</el-button>
      </div>
    </header>

    <!-- 状态筛选 -->
    <div class="fm-toolbar">
      <div class="fm-filters">
        <button
          v-for="option in STATUS_FILTERS"
          :key="String(option.value)"
          type="button"
          class="fm-filter"
          :class="{ 'is-active': status === option.value }"
          @click="setStatus(option.value)"
        >
          {{ option.label }}
        </button>
      </div>
      <span class="fm-total text-muted">共 {{ total }} 条 · 台账入库的招领同样在此审核后上架</span>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="fm-list">
      <div v-if="!loading && !rows.length" class="fm-empty">
        <EmptyState
          :icon="Tickets"
          title="暂无招领信息"
          description="在实物入库页登记拾获物品后，招领信息会自动生成并出现在这里"
        />
      </div>

      <article v-for="item in rows" :key="item.id" class="fm-row">
        <el-image
          :src="formatImageUrl(item.coverImage)"
          fit="cover"
          class="fm-cover"
          :preview-src-list="item.coverImage ? [formatImageUrl(item.coverImage)] : []"
          hide-on-click-modal
        >
          <template #error>
            <div class="fm-cover fm-cover-fallback"><el-icon><Picture /></el-icon></div>
          </template>
        </el-image>

        <div class="fm-main">
          <div class="fm-title-line">
            <span class="fm-item-title">{{ item.title }}</span>
            <span v-if="item.source === 'staff'" class="chip">招领处代管</span>
            <span class="lf-status" :class="'tone-' + foundStatusMeta(item.status).tone">
              {{ item.statusLabel }}
            </span>
          </div>
          <div class="fm-meta">
            <span class="chip">{{ item.categoryName || '未分类' }}</span>
            <span class="fm-meta-item text-muted">
              <el-icon><Clock /></el-icon>拾获于 {{ shortTime(item.pickupTime) }}
            </span>
            <span class="fm-meta-item text-muted">
              <el-icon><Location /></el-icon>{{ item.locationName || '未填写地点' }}
            </span>
            <span v-if="item.sensitive" class="text-muted">证件卡类 · 已脱敏</span>
          </div>
          <div v-if="reasonText(item)" class="fm-reason">
            <el-icon><WarningFilled /></el-icon>{{ reasonText(item) }}
          </div>
        </div>

        <div class="fm-side">
          <div class="fm-stats text-muted">
            <span><el-icon><View /></el-icon>{{ item.viewCount || 0 }} 浏览</span>
            <span><el-icon><Picture /></el-icon>{{ item.imageCount || 0 }} 张</span>
          </div>
          <div class="fm-actions">
            <el-button size="small" text :icon="TopRight" @click="viewItem(item)">查看</el-button>
            <el-button v-if="isFoundEditable(item.status)" size="small" :icon="EditPen" @click="openEdit(item)">
              编辑
            </el-button>
            <el-button v-if="isFoundClosable(item.status)" size="small" text :icon="CircleClose" @click="openClose(item)">
              关闭
            </el-button>
          </div>
        </div>
      </article>
    </div>

    <div v-if="total > pageSize" class="fm-pagination">
      <el-pagination
        v-model:current-page="pageNum"
        :page-size="pageSize"
        :total="total"
        layout="prev, pager, next"
        background
        @current-change="load"
      />
    </div>

    <!-- 编辑抽屉：复用发布表单组件，重新提交后回待审核 -->
    <el-drawer
      v-model="editVisible"
      title="编辑招领信息"
      size="560px"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <div class="fm-edit">
        <div v-if="editDetailLoading" class="fm-edit-loading" v-loading="true" />
        <template v-else>
          <RecognizePanel
            ref="panelRef"
            type="found"
            label="编辑招领"
            class="fm-edit-recognize"
            @success="onRecognizeSuccess"
            @image-added="(url) => formRef?.addImage(url)"
          />
          <PublishForm
            ref="formRef"
            type="found"
            :category-options="categoryTree"
            :location-options="locationTree"
            :initial-data="editDetail"
            :submitting="saving"
            :recognizing-url="recognizingUrl"
            :recognized-urls="recognizedUrls"
            @submit="onEditSubmit"
            @recognize="onRecognize"
          />
        </template>
      </div>
    </el-drawer>

    <!-- 主动关闭对话框 -->
    <el-dialog v-model="closeVisible" title="下架招领信息" width="440px" append-to-body>
      <div class="fm-close-body">
        <p class="text-muted">
          关闭后「<span class="fm-close-title">{{ closeTarget?.title }}</span>」将从招领大厅下架且不再参与匹配；
          若实物已领出请改在台账页办理领出登记。
        </p>
        <el-input
          v-model="closeReason"
          type="textarea"
          :rows="3"
          maxlength="200"
          show-word-limit
          resize="none"
          placeholder="请填写关闭原因（2-200 字），如：实物逾期上交线下处理"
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
import { ref, onMounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Tickets, Box, Refresh, Picture, Clock, Location, View, EditPen, CircleClose, WarningFilled, TopRight
} from '@element-plus/icons-vue'
import EmptyState from '@/components/common/EmptyState.vue'
import PublishForm from '@/components/publish/PublishForm.vue'
import RecognizePanel from '@/components/publish/RecognizePanel.vue'
import { getCategoryTreeApi, getLocationTreeApi } from '@/api/dict'
import { getFoundMineApi, getFoundDetailApi, updateFoundApi, closeFoundApi } from '@/api/found'
import { formatImageUrl } from '@/utils/url'
import { foundStatusMeta, isFoundEditable, isFoundClosable } from '@/utils/itemStatus'

const STATUS_FILTERS = [
  { label: '全部', value: null },
  { label: '待审核', value: 0 },
  { label: '招领中', value: 1 },
  { label: '待认领', value: 2 },
  { label: '已归还', value: 3 },
  { label: '已关闭', value: 4 }
]

const router = useRouter()

const pageSize = 8
const status = ref(null)
const pageNum = ref(1)
const rows = ref([])
const total = ref(0)
const loading = ref(false)

const categoryTree = ref([])
const locationTree = ref([])

const editVisible = ref(false)
const editDetail = ref(null)
const editDetailLoading = ref(false)
const editId = ref(null)
const saving = ref(false)
const formRef = ref(null)
const panelRef = ref(null)
const recognizingUrl = ref('')
const recognizedUrls = ref([])

const closeVisible = ref(false)
const closeTarget = ref(null)
const closeReason = ref('')
const closing = ref(false)

const shortTime = (value) => (value ? String(value).replace('T', ' ').slice(5, 16) : '—')

const reasonText = (item) => {
  if (item.rejectReason) return `驳回原因：${item.rejectReason}`
  if (item.closeReason) return `关闭原因：${item.closeReason}`
  return ''
}

/* ---------- 列表 ---------- */

const load = async () => {
  loading.value = true
  try {
    const res = await getFoundMineApi({ pageNum: pageNum.value, pageSize, status: status.value })
    if (res.success) {
      rows.value = res.data?.records || []
      total.value = Number(res.data?.total || 0)
    }
  } finally {
    loading.value = false
  }
}

const reload = () => {
  pageNum.value = 1
  load()
}

const setStatus = (value) => {
  if (status.value === value) return
  status.value = value
  reload()
}

const viewItem = (item) => window.open(`/found/${item.id}`, '_blank')

/* ---------- 编辑（抽屉复用发布表单） ---------- */

const openEdit = async (item) => {
  editId.value = item.id
  editVisible.value = true
  editDetailLoading.value = true
  editDetail.value = null
  recognizedUrls.value = []
  try {
    const res = await getFoundDetailApi(item.id, { track: false })
    if (!res.success || !res.data) {
      ElMessage.error(res.message || '信息不存在或已被删除')
      editVisible.value = false
      return
    }
    editDetail.value = res.data
  } catch {
    editVisible.value = false
  } finally {
    editDetailLoading.value = false
  }
  // 加载态结束后 PublishForm 才会挂载，随后再回填详情。
  if (editVisible.value && editDetail.value) {
    await nextTick()
    formRef.value?.applyDetail(editDetail.value)
  }
}

const onRecognize = (url) => {
  recognizingUrl.value = url
  panelRef.value?.recognize(url)
}

const onRecognizeSuccess = (recognition) => {
  recognizingUrl.value = ''
  if (recognition.imageUrl && !recognizedUrls.value.includes(recognition.imageUrl)) {
    recognizedUrls.value = [...recognizedUrls.value, recognition.imageUrl]
  }
  formRef.value?.applyRecognition(recognition)
}

const onEditSubmit = async (payload) => {
  saving.value = true
  try {
    const res = await updateFoundApi(editId.value, payload)
    if (!res.success) {
      ElMessage.error(res.message || '提交失败，请稍后重试')
      return
    }
    ElMessage.success('已重新提交，招领信息回到待审核')
    editVisible.value = false
    load()
  } catch {
    /* 拦截器已提示 */
  } finally {
    saving.value = false
  }
}

/* ---------- 关闭 ---------- */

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
    const res = await closeFoundApi(closeTarget.value.id, reason)
    if (res.success) {
      ElMessage.success('招领信息已关闭')
      closeVisible.value = false
      load()
    } else {
      ElMessage.error(res.message || '关闭失败，请稍后重试')
    }
  } finally {
    closing.value = false
  }
}

/* ---------- 字典 ---------- */

const normalizeTree = (nodes) =>
  (nodes || []).map((node) => ({
    ...node,
    children: node.children?.length ? normalizeTree(node.children) : undefined
  }))

onMounted(async () => {
  load()
  const [categoryRes, locationRes] = await Promise.all([getCategoryTreeApi(), getLocationTreeApi()])
  if (categoryRes.success) categoryTree.value = normalizeTree(categoryRes.data || [])
  if (locationRes.success) locationTree.value = normalizeTree(locationRes.data || [])
})
</script>

<style scoped>
.found-manage {
  display: flex;
  flex-direction: column;
}

/* ---------- 页头 ---------- */

.fm-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.fm-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.fm-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
}

.fm-title {
  font-size: 21px;
  font-weight: 600;
}

.fm-subtitle {
  font-size: 13px;
  margin-top: 5px;
}

.fm-header-actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

/* ---------- 工具行 ---------- */

.fm-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  padding: 14px 0;
  border-bottom: 1px solid var(--lf-border-light);
  margin-bottom: 4px;
}

.fm-filters {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.fm-filter {
  border: 1px solid transparent;
  background: transparent;
  border-radius: 999px;
  padding: 2px 12px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.fm-filter:hover {
  color: var(--lf-primary);
}

.fm-filter.is-active {
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
}

.fm-total {
  font-size: 12px;
}

/* ---------- 列表行（反卡片：直接长在底色上） ---------- */

.fm-list {
  min-height: 240px;
}

.fm-empty {
  padding: 30px 0;
}

.fm-row {
  display: flex;
  gap: 14px;
  padding: 15px 2px;
  border-bottom: 1px solid var(--lf-border-light);
}

.fm-cover {
  width: 72px;
  height: 72px;
  border-radius: var(--lf-radius);
  border: 1px solid var(--lf-border-light);
  flex-shrink: 0;
}

.fm-cover-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--lf-text-muted);
  font-size: 19px;
  background: var(--lf-bg-soft);
  cursor: default;
}

.fm-main {
  flex: 1;
  min-width: 0;
}

.fm-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.fm-item-title {
  font-size: 14.5px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 60%;
}

.fm-meta {
  display: flex;
  align-items: center;
  gap: 13px;
  flex-wrap: wrap;
  margin-top: 7px;
  font-size: 12.5px;
}

.fm-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.fm-meta-item .el-icon {
  font-size: 13px;
  opacity: 0.65;
}

.fm-reason {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: #b45309;
  margin-top: 6px;
}

.fm-reason .el-icon {
  font-size: 13px;
  flex-shrink: 0;
}

.fm-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
  flex-shrink: 0;
}

.fm-stats {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12px;
}

.fm-stats span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.fm-stats .el-icon {
  font-size: 13px;
  opacity: 0.65;
}

.fm-actions {
  display: flex;
  gap: 6px;
}

.fm-pagination {
  display: flex;
  justify-content: center;
  padding-top: 16px;
}

/* ---------- 编辑抽屉 ---------- */

.fm-edit {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.fm-edit-loading {
  min-height: 320px;
}

.fm-edit-recognize {
  flex-shrink: 0;
}

/* 抽屉内复用发布表单：去卡片外框，避免卡片套卡片 */
.fm-edit :deep(.publish-form) {
  background: transparent;
  border: none;
  padding: 0;
}

/* ---------- 关闭对话框 ---------- */

.fm-close-body p {
  font-size: 13px;
  line-height: 1.7;
  margin-bottom: 12px;
}

.fm-close-title {
  color: var(--lf-text);
  font-weight: 500;
}

/* ---------- 响应式 ---------- */

@media (max-width: 768px) {
  .fm-header {
    flex-direction: column;
    align-items: stretch;
  }

  .fm-header-actions {
    justify-content: flex-end;
  }

  .fm-total {
    width: 100%;
  }

  .fm-row {
    flex-wrap: wrap;
  }

  .fm-side {
    flex-direction: row;
    align-items: center;
    width: 100%;
    justify-content: space-between;
  }

  .fm-item-title {
    max-width: 100%;
    white-space: normal;
  }

  .fm-cover {
    width: 62px;
    height: 62px;
  }
}
</style>
