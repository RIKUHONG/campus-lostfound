<template>
  <div class="publish-page">
    <header class="pp-header">
      <div class="pp-header-main">
        <div class="pp-title-row">
          <el-icon class="pp-title-icon"><EditPen /></el-icon>
          <h1 class="pp-title">{{ pageTitle }}</h1>
          <span v-if="isEdit" class="chip chip-primary">重新编辑</span>
        </div>
        <p class="pp-subtitle text-muted">{{ texts.pageSub }}</p>
      </div>
      <div class="pp-header-side">
        <el-segmented :model-value="type" :options="TYPE_OPTIONS" @change="switchType" />
        <el-button text :icon="Tickets" @click="goMine">我的发布</el-button>
      </div>
    </header>

    <!-- 编辑态信息条：当前状态 / 驳回原因 -->
    <div v-if="isEdit && detail" class="pp-edit-banner">
      <span class="pp-edit-status" :class="'tone-' + statusMeta.tone">{{ statusMeta.label }}</span>
      <span class="pp-edit-text text-muted">重新提交后信息将重新进入审核队列</span>
      <span v-if="detail.rejectReason" class="pp-edit-reason">驳回原因：{{ detail.rejectReason }}</span>
      <span v-else-if="detail.closeReason" class="pp-edit-reason">关闭原因：{{ detail.closeReason }}</span>
    </div>

    <div class="pp-layout">
      <main ref="formAnchor" class="pp-main">
        <PublishForm
          ref="formRef"
          :type="type"
          :category-options="categoryTree"
          :location-options="locationTree"
          :initial-data="detail"
          :submitting="submitting"
          :loading-detail="loadingDetail"
          :recognizing-url="recognizingUrl"
          :recognized-urls="recognizedUrls"
          @submit="onSubmit"
          @recognize="onRecognize"
        />
      </main>

      <aside class="pp-side">
        <RecognizePanel
          ref="panelRef"
          :type="type"
          @success="onRecognizeSuccess"
          @error="onRecognizeError"
          @image-added="onImageAdded"
          @manual="locateForm"
        />
        <PublishGuide :type="type" />
      </aside>
    </div>

    <!-- 发布成功对话框 -->
    <el-dialog v-model="successVisible" width="430px" :show-close="true" append-to-body>
      <div class="pp-success">
        <el-icon class="pp-success-icon"><CircleCheck /></el-icon>
        <div class="pp-success-title">
          {{ isEdit ? texts.resubmitSuccessTitle : texts.successTitle }}
        </div>
        <p class="pp-success-desc text-muted">
          信息已进入审核队列（状态：待审核），审核通过后将在{{ texts.hallText }}展示；
          审核结果与匹配动态将通过站内消息通知你。
        </p>
        <div v-if="successResult?.sensitiveTip" class="pp-success-sensitive">
          <el-icon><WarningFilled /></el-icon>
          <span>{{ successResult.sensitiveTip }}</span>
        </div>
        <div class="pp-success-actions">
          <el-button v-if="!isEdit" @click="continuePublish">再发一条</el-button>
          <el-button type="primary" @click="goMine">查看我的发布</el-button>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { EditPen, Tickets, CircleCheck, WarningFilled } from '@element-plus/icons-vue'
import PublishForm from './PublishForm.vue'
import RecognizePanel from './RecognizePanel.vue'
import PublishGuide from './PublishGuide.vue'
import { publishTexts } from './publishTexts'
import { getCategoryTreeApi, getLocationTreeApi } from '@/api/dict'
import { createFoundApi, updateFoundApi, getFoundDetailApi } from '@/api/found'
import { createLostApi, updateLostApi, getLostDetailApi } from '@/api/lost'
import { foundStatusMeta, lostStatusMeta } from '@/utils/itemStatus'
import { useUserStore } from '@/stores/user'

const props = defineProps({
  type: { type: String, default: 'found' }
})

const TYPE_OPTIONS = [
  { label: '拾获招领', value: 'found' },
  { label: '寻物启事', value: 'lost' }
]

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const texts = computed(() => publishTexts(props.type))
const isFound = computed(() => props.type === 'found')
const editId = computed(() => {
  const id = Number(route.query.id)
  return Number.isFinite(id) && id > 0 ? id : null
})
const isEdit = computed(() => !!editId.value)
const pageTitle = computed(() => (isEdit.value ? `编辑${texts.value.noun}信息` : texts.value.pageTitle))

const formRef = ref(null)
const panelRef = ref(null)
const formAnchor = ref(null)

const categoryTree = ref([])
const locationTree = ref([])
const detail = ref(null)
const loadingDetail = ref(false)
const submitting = ref(false)
const recognizingUrl = ref('')
const recognizedUrls = ref([])
const successVisible = ref(false)
const successResult = ref(null)

const statusMeta = computed(() =>
  isFound.value ? foundStatusMeta(detail.value?.status) : lostStatusMeta(detail.value?.status)
)

/* ---------- 字典加载 ---------- */

const normalizeTree = (nodes) =>
  (nodes || []).map((node) => ({
    ...node,
    children: node.children?.length ? normalizeTree(node.children) : undefined
  }))

const loadDicts = async () => {
  const [categoryRes, locationRes] = await Promise.all([getCategoryTreeApi(), getLocationTreeApi()])
  if (categoryRes.success) {
    categoryTree.value = normalizeTree(categoryRes.data || [])
  }
  if (locationRes.success) {
    locationTree.value = normalizeTree(locationRes.data || [])
  }
}

/* ---------- 编辑回填 ---------- */

const goMine = () => router.push('/publish/mine')

const loadDetail = async () => {
  if (!editId.value) {
    detail.value = null
    return
  }
  loadingDetail.value = true
  try {
    const res = isFound.value
      ? await getFoundDetailApi(editId.value, { track: false })
      : await getLostDetailApi(editId.value, { track: false })
    if (!res.success || !res.data) {
      ElMessage.error(res.message || '信息不存在或已被删除')
      goMine()
      return
    }
    if (res.data.publisher?.userId && res.data.publisher.userId !== userStore.user?.id) {
      ElMessage.warning('只能编辑自己发布的信息')
      goMine()
      return
    }
    const status = res.data.status
    const blocked = isFound.value ? status === 2 || status === 3 : status === 2
    if (blocked) {
      ElMessage.warning(`当前状态为「${res.data.statusLabel}」，不可编辑`)
      goMine()
      return
    }
    detail.value = res.data
  } catch {
    goMine()
  } finally {
    loadingDetail.value = false
  }
}

watch(editId, loadDetail)

/* ---------- 门户拍照寻物预填（sessionStorage，一次性消费） ---------- */

const PREFILL_KEY = 'lf:publish-prefill'

const applyPrefill = () => {
  if (editId.value || props.type !== 'lost') return
  let prefill = null
  try {
    prefill = JSON.parse(sessionStorage.getItem(PREFILL_KEY) || '')
  } catch {
    prefill = null
  }
  if (!prefill?.recognition) return
  sessionStorage.removeItem(PREFILL_KEY)
  if (prefill.image) {
    formRef.value?.addImage(prefill.image)
  }
  onRecognizeSuccess(prefill.recognition)
  ElMessage.success('已带入拍照识别结果，请补充丢失时间与地点')
}

/* ---------- AI 识别联动 ---------- */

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

const onRecognizeError = () => {
  recognizingUrl.value = ''
}

const onImageAdded = (url) => {
  formRef.value?.addImage(url)
}

const locateForm = () => {
  formAnchor.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  ElMessage.info('可在左侧表单中手动填写物品信息')
}

/* ---------- 提交 ---------- */

const onSubmit = async (payload) => {
  submitting.value = true
  try {
    const res = isEdit.value
      ? isFound.value
        ? await updateFoundApi(editId.value, payload)
        : await updateLostApi(editId.value, payload)
      : isFound.value
        ? await createFoundApi(payload)
        : await createLostApi(payload)
    if (!res.success) {
      ElMessage.error(res.message || '提交失败，请稍后重试')
      return
    }
    successResult.value = res.data
    successVisible.value = true
  } catch {
    /* 请求异常已由拦截器统一提示 */
  } finally {
    submitting.value = false
  }
}

const continuePublish = () => {
  successVisible.value = false
  formRef.value?.resetForm()
  detail.value = null
  recognizedUrls.value = []
  ElMessage.info('表单已清空，可继续发布')
}

const switchType = (value) => {
  if (value === props.type) return
  router.push(value === 'lost' ? '/publish/lost' : '/publish/found')
}

onMounted(() => {
  loadDicts()
  loadDetail()
  applyPrefill()
})
</script>

<style scoped>
.publish-page {
  padding: 6px 2px 30px;
}

/* 页头 */
.pp-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-bottom: 18px;
}

.pp-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.pp-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
}

.pp-title {
  font-size: 21px;
  font-weight: 600;
}

.pp-subtitle {
  font-size: 13px;
  margin-top: 5px;
}

.pp-header-side {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

/* 编辑态信息条 */
.pp-edit-banner {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 12.5px;
  background: var(--lf-bg-soft);
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius);
  padding: 8px 14px;
  margin-bottom: 16px;
}

.pp-edit-status {
  border: 1px solid var(--lf-border);
  border-radius: 999px;
  padding: 1px 10px;
  font-size: 12px;
}

.pp-edit-status.tone-auditing {
  color: #b45309;
  border-color: rgba(180, 83, 9, 0.3);
}

.pp-edit-status.tone-open {
  color: var(--lf-primary);
  border-color: rgba(37, 99, 235, 0.35);
}

.pp-edit-status.tone-claiming {
  color: #0e7490;
  border-color: rgba(14, 116, 144, 0.3);
}

.pp-edit-status.tone-returned {
  color: #2f7d51;
  border-color: rgba(47, 125, 81, 0.3);
}

.pp-edit-status.tone-closed {
  color: var(--lf-text-muted);
}

.pp-edit-reason {
  color: #b45309;
}

/* 双栏布局 */
.pp-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 368px;
  gap: 20px;
  align-items: start;
}

.pp-main {
  min-width: 0;
}

.pp-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
  position: sticky;
  top: 12px;
}

/* 成功对话框 */
.pp-success {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 8px 6px 4px;
}

.pp-success-icon {
  font-size: 44px;
  color: var(--lf-primary);
}

.pp-success-title {
  font-size: 17px;
  font-weight: 600;
  margin-top: 12px;
}

.pp-success-desc {
  font-size: 13px;
  line-height: 1.7;
  margin-top: 8px;
}

.pp-success-sensitive {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: #b45309;
  background: rgba(180, 83, 9, 0.06);
  border-radius: var(--lf-radius);
  padding: 7px 12px;
  margin-top: 12px;
}

.pp-success-sensitive .el-icon {
  flex-shrink: 0;
}

.pp-success-actions {
  display: flex;
  gap: 12px;
  margin-top: 18px;
}

@media (max-width: 1024px) {
  .pp-layout {
    grid-template-columns: 1fr;
  }

  .pp-side {
    position: static;
  }
}

@media (max-width: 768px) {
  .pp-header {
    flex-direction: column;
    align-items: stretch;
  }

  .pp-header-side {
    justify-content: space-between;
  }

  .pp-title {
    font-size: 19px;
  }
}
</style>
