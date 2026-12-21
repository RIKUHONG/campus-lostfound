<template>
  <div class="admin-audit">
    <header class="page-head">
      <div>
        <h2 class="page-head__title">内容审核</h2>
        <p class="page-head__sub">拾获招领与寻物启事的审核、违规下架与全生命周期管理；审核通过后信息立即进入大厅并触发 AI 智能匹配</p>
      </div>
      <div class="page-head__side">
        <div class="head-stats">
          <span class="head-stat"><em :class="{ 'is-hot': foundPending > 0 }">{{ foundPending }}</em>招领待审</span>
          <span class="head-stat"><em :class="{ 'is-hot': lostPending > 0 }">{{ lostPending }}</em>寻物待审</span>
          <span class="head-divider"></span>
          <span class="head-stat"><em>{{ foundOnShelf }}</em>招领在架</span>
          <span class="head-stat"><em>{{ lostSearching }}</em>寻物寻找中</span>
        </div>
        <el-button :icon="RefreshIcon" @click="refreshCounts">刷新</el-button>
      </div>
    </header>

    <nav class="audit-segments">
      <button
        v-for="seg in segments"
        :key="seg.key"
        type="button"
        class="audit-segment"
        :class="{ 'is-active': activeTab === seg.key }"
        @click="switchTab(seg.key)"
      >
        <el-icon :size="15"><component :is="seg.icon" /></el-icon>
        {{ seg.label }}
        <em>{{ seg.hint }}</em>
        <span v-if="seg.key === 'workbench' && totalPending > 0" class="audit-segment__badge">{{ totalPending }}</span>
      </button>
    </nav>

    <KeepAlive>
      <component :is="activeComponent" :counts="counts" @changed="loadCounts" />
    </KeepAlive>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Refresh, DocumentChecked, Histogram } from '@element-plus/icons-vue'
import { getAuditCountsApi } from '@/api/audit'
import AuditWorkbench from '@/components/admin/audit/AuditWorkbench.vue'
import LifecyclePanel from '@/components/admin/audit/LifecyclePanel.vue'

const RefreshIcon = Refresh
const route = useRoute()
const router = useRouter()

const segments = [
  { key: 'workbench', label: '审核工作台', hint: '队列 · 预览 · 操作', icon: DocumentChecked, comp: AuditWorkbench },
  { key: 'lifecycle', label: '全生命周期', hint: '状态总览 · 筛选 · 下架', icon: Histogram, comp: LifecyclePanel }
]

const activeTab = computed(() => {
  return segments.some((s) => s.key === route.query.tab) ? route.query.tab : 'workbench'
})

const activeComponent = computed(() => segments.find((s) => s.key === activeTab.value).comp)

const switchTab = (key) => {
  if (key !== activeTab.value) {
    router.replace({ query: { ...route.query, tab: key } })
  }
}

// ==================== 状态计数（页头统计与子组件角标共用同源数据） ====================

const counts = ref({ found: {}, lost: {} })

const foundPending = computed(() => counts.value.found[0] || 0)
const lostPending = computed(() => counts.value.lost[0] || 0)
const totalPending = computed(() => foundPending.value + lostPending.value)
const foundOnShelf = computed(() => (counts.value.found[1] || 0) + (counts.value.found[2] || 0))
const lostSearching = computed(() => counts.value.lost[1] || 0)

const loadCounts = async () => {
  const res = await getAuditCountsApi()
  if (res.success) {
    const normalize = (list) => {
      const map = {}
      for (const row of res.data?.[list] || []) {
        map[row.status] = Number(row.count || 0)
      }
      return map
    }
    counts.value = { found: normalize('found'), lost: normalize('lost') }
  }
}

const refreshCounts = () => loadCounts()

loadCounts()
</script>

<style scoped>
.admin-audit {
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
  max-width: 620px;
}

.page-head__side {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

/* 页头统计：次级内容（行内文本），不占大卡片 */
.head-stats {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  white-space: nowrap;
}

.head-stat em {
  font-style: normal;
  font-size: 17px;
  font-weight: 600;
  color: var(--lf-text-secondary);
  margin-right: 5px;
}

.head-stat em.is-hot {
  color: #b45309;
}

.head-divider {
  width: 1px;
  height: 14px;
  background: var(--lf-border);
}

.audit-segments {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: var(--lf-bg-soft);
  width: fit-content;
  max-width: 100%;
  overflow-x: auto;
}

.audit-segment {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 7px 16px;
  border: none;
  border-radius: var(--lf-radius);
  background: transparent;
  font-size: 14px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  white-space: nowrap;
  transition: background-color var(--lf-transition), color var(--lf-transition);
}

.audit-segment:hover {
  color: var(--lf-primary);
}

.audit-segment.is-active {
  background: #fff;
  color: var(--lf-primary);
  font-weight: 600;
  box-shadow: 0 1px 2px rgba(31, 35, 41, 0.06);
}

.audit-segment em {
  font-style: normal;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.audit-segment.is-active em {
  color: rgba(37, 99, 235, 0.72);
}

.audit-segment__badge {
  min-width: 18px;
  height: 18px;
  border-radius: 999px;
  background: rgba(180, 83, 9, 0.12);
  color: #b45309;
  font-size: 11.5px;
  font-weight: 600;
  line-height: 18px;
  text-align: center;
  padding: 0 5px;
}

@media (max-width: 768px) {
  .page-head {
    flex-direction: column;
    align-items: stretch;
  }

  .page-head__side {
    justify-content: space-between;
  }

  .head-stats {
    gap: 10px;
    flex-wrap: wrap;
    white-space: normal;
  }

  .audit-segments {
    width: 100%;
  }

  .audit-segment {
    flex: 1;
    justify-content: center;
    padding: 7px 8px;
  }

  .audit-segment em {
    display: none;
  }
}
</style>
