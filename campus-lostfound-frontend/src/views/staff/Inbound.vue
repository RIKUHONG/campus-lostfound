<template>
  <div class="inbound-page">
    <header class="ib-header">
      <div class="ib-header-main">
        <div class="ib-title-row">
          <el-icon class="ib-title-icon"><Box /></el-icon>
          <h1 class="ib-title">实物入库</h1>
        </div>
        <p class="ib-subtitle text-muted">
          拾获实物登记入柜：入库后台账即时在库，招领信息同步生成并进入平台审核
        </p>
      </div>
      <div class="ib-header-side">
        <span class="ib-metric text-muted">今日已入库 <b>{{ todayCount }}</b> 件</span>
        <el-button :icon="Collection" @click="router.push('/staff/depot')">物品台账</el-button>
      </div>
    </header>

    <div class="ib-layout">
      <!-- 左侧流程轨（宽屏显示，点击可定位到对应分区） -->
      <nav class="ib-rail">
        <button
          v-for="(step, index) in STEPS"
          :key="step.key"
          type="button"
          class="ib-rail-step"
          :class="{ 'is-active': activeStep === index }"
          @click="locateStep(step.key)"
        >
          <span class="ib-rail-no">{{ String(index + 1).padStart(2, '0') }}</span>
          <span class="ib-rail-label">{{ step.label }}</span>
          <span v-if="index < STEPS.length - 1" class="ib-rail-line" />
        </button>
      </nav>

      <!-- 表单主体 -->
      <main class="ib-main" ref="formAnchor">
        <InboundForm
          ref="formRef"
          :category-options="categoryTree"
          :location-options="locationTree"
          :submitting="submitting"
          :recognizing-url="recognizingUrl"
          :recognized-urls="recognizedUrls"
          @submit="onSubmit"
          @recognize="onRecognize"
        />
      </main>

      <!-- 右侧：拍照识别 + 流程指引 -->
      <aside class="ib-side">
        <InboundSidePanel
          ref="panelRef"
          @success="onRecognizeSuccess"
          @error="recognizingUrl = ''"
          @image-added="(url) => formRef?.addImage(url)"
          @manual="locateForm"
        />
      </aside>
    </div>

    <!-- 入库成功对话框 -->
    <el-dialog v-model="successVisible" width="440px" append-to-body>
      <div class="ib-success">
        <el-icon class="ib-success-icon"><CircleCheck /></el-icon>
        <div class="ib-success-title">入库登记完成</div>
        <div class="ib-success-no">{{ successResult?.depotNo }}</div>
        <div class="ib-success-chips">
          <span class="lf-status tone-open">台账 · {{ successResult?.statusLabel }}</span>
          <span class="lf-status tone-auditing">招领 · {{ successResult?.foundStatusLabel }}</span>
        </div>
        <p class="ib-success-desc text-muted">
          实物已计入在库台账；关联招领信息已同步生成并提交平台审核，
          审核通过后将在招领大厅展示，并标注「失物招领处代管」。
        </p>
        <div class="ib-success-actions">
          <el-button @click="continueInbound">继续录入下一件</el-button>
          <el-button type="primary" @click="router.push('/staff/depot')">查看台账</el-button>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Box, Collection, CircleCheck } from '@element-plus/icons-vue'
import InboundForm from '@/components/depot/InboundForm.vue'
import InboundSidePanel from '@/components/depot/InboundSidePanel.vue'
import { getCategoryTreeApi, getLocationTreeApi } from '@/api/dict'
import { inboundDepotApi, getDepotPageApi } from '@/api/depot'

const STEPS = [
  { key: 'photo', label: '物品照片' },
  { key: 'info', label: '物品信息' },
  { key: 'storage', label: '保管位置' },
  { key: 'pickup', label: '拾获情况' },
  { key: 'desc', label: '详细描述' }
]

const router = useRouter()

const formRef = ref(null)
const panelRef = ref(null)
const formAnchor = ref(null)

const categoryTree = ref([])
const locationTree = ref([])
const submitting = ref(false)
const recognizingUrl = ref('')
const recognizedUrls = ref([])
const successVisible = ref(false)
const successResult = ref(null)
const todayCount = ref(0)
const activeStep = ref(0)

let observeTarget = null
let sectionObserver = null

/* ---------- 字典与今日指标 ---------- */

const normalizeTree = (nodes) =>
  (nodes || []).map((node) => ({
    ...node,
    children: node.children?.length ? normalizeTree(node.children) : undefined
  }))

const loadDicts = async () => {
  const [categoryRes, locationRes] = await Promise.all([getCategoryTreeApi(), getLocationTreeApi()])
  if (categoryRes.success) categoryTree.value = normalizeTree(categoryRes.data || [])
  if (locationRes.success) locationTree.value = normalizeTree(locationRes.data || [])
}

const loadTodayCount = async () => {
  const now = new Date()
  const pad = (value) => String(value).padStart(2, '0')
  const today = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
  const res = await getDepotPageApi({ pageNum: 1, pageSize: 1, beginDate: today, endDate: today })
  if (res.success) todayCount.value = Number(res.data?.page?.total || 0)
}

/* ---------- 分区定位与当前步高亮 ---------- */

const locateStep = (key) => {
  const section = formAnchor.value?.querySelector(`[data-section="${key}"]`)
  section?.scrollIntoView({ behavior: 'smooth', block: 'center' })
}

const locateForm = () => {
  formAnchor.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  ElMessage.info('可在表单中手动填写物品信息')
}

const observeSections = () => {
  observeTarget = formAnchor.value
  if (!observeTarget || typeof IntersectionObserver === 'undefined') return
  sectionObserver = new IntersectionObserver(
    (entries) => {
      const visible = entries
        .filter((entry) => entry.isIntersecting)
        .sort((a, b) => b.intersectionRatio - a.intersectionRatio)[0]
      const index = STEPS.findIndex((step) => step.key === visible?.target.dataset.section)
      if (index >= 0) activeStep.value = index
    },
    { root: null, rootMargin: '-15% 0px -50% 0px', threshold: [0, 0.2, 0.6] }
  )
  observeTarget.querySelectorAll('[data-section]').forEach((node) => sectionObserver.observe(node))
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

/* ---------- 提交 ---------- */

const onSubmit = async (payload) => {
  submitting.value = true
  try {
    const res = await inboundDepotApi(payload)
    if (!res.success) {
      ElMessage.error(res.message || '入库失败，请稍后重试')
      return
    }
    successResult.value = res.data
    successVisible.value = true
    todayCount.value += 1
  } catch {
    /* 请求异常已由拦截器统一提示 */
  } finally {
    submitting.value = false
  }
}

const continueInbound = () => {
  successVisible.value = false
  formRef.value?.resetForm()
  recognizedUrls.value = []
  ElMessage.info('表单已清空，可继续录入')
}

onMounted(async () => {
  await loadDicts()
  observeSections()
  loadTodayCount()
})

onBeforeUnmount(() => sectionObserver?.disconnect())
</script>

<style scoped>
.inbound-page {
  display: flex;
  flex-direction: column;
}

.ib-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--lf-border-light);
  margin-bottom: 18px;
}

.ib-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ib-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
}

.ib-title {
  font-size: 21px;
  font-weight: 600;
}

.ib-subtitle {
  font-size: 13px;
  margin-top: 5px;
}

.ib-header-side {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

.ib-metric {
  font-size: 12.5px;
}

.ib-metric b {
  font-size: 15px;
  color: var(--lf-text);
  margin: 0 2px;
}

/* 三栏：流程轨 + 表单 + 识别面板 */
.ib-layout {
  display: grid;
  grid-template-columns: 118px minmax(0, 1fr) 348px;
  gap: 20px;
  align-items: start;
}

.ib-rail {
  position: sticky;
  top: 12px;
  display: flex;
  flex-direction: column;
  padding: 4px 0;
}

.ib-rail-step {
  position: relative;
  display: flex;
  align-items: center;
  gap: 9px;
  border: none;
  background: transparent;
  padding: 9px 6px 9px 2px;
  cursor: pointer;
  text-align: left;
  transition: color var(--lf-transition);
  color: var(--lf-text-muted);
}

.ib-rail-step:hover {
  color: var(--lf-primary);
}

.ib-rail-step.is-active {
  color: var(--lf-primary);
}

.ib-rail-no {
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  opacity: 0.75;
}

.ib-rail-label {
  font-size: 12.5px;
}

.ib-rail-line {
  position: absolute;
  left: 9px;
  top: 32px;
  width: 1px;
  height: 14px;
  background: var(--lf-border);
}

.ib-main {
  min-width: 0;
}

.ib-side {
  min-width: 0;
  position: sticky;
  top: 12px;
}

/* 成功对话框 */
.ib-success {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 8px 6px 4px;
}

.ib-success-icon {
  font-size: 44px;
  color: var(--lf-primary);
}

.ib-success-title {
  font-size: 17px;
  font-weight: 600;
  margin-top: 12px;
}

.ib-success-no {
  margin-top: 10px;
  font-family: 'SF Mono', Consolas, monospace;
  font-size: 19px;
  letter-spacing: 0.6px;
  color: var(--lf-text);
}

.ib-success-chips {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}

.ib-success-desc {
  font-size: 13px;
  line-height: 1.7;
  margin-top: 12px;
}

.ib-success-actions {
  display: flex;
  gap: 12px;
  margin-top: 18px;
}

@media (max-width: 1280px) {
  .ib-layout {
    grid-template-columns: minmax(0, 1fr) 348px;
  }

  .ib-rail {
    display: none;
  }
}

@media (max-width: 1024px) {
  .ib-layout {
    grid-template-columns: 1fr;
  }

  .ib-side {
    position: static;
  }
}

@media (max-width: 768px) {
  .ib-header {
    flex-direction: column;
    align-items: stretch;
  }

  .ib-header-side {
    justify-content: space-between;
  }

  .ib-title {
    font-size: 19px;
  }
}
</style>
