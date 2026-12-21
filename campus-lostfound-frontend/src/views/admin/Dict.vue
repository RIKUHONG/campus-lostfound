<template>
  <div class="admin-dict">
    <header class="page-head">
      <div>
        <h2 class="page-head__title">字典与参数</h2>
        <p class="page-head__sub">物品分类、校园地点两级字典、平台运行参数与办事指南；前台发布表单、大厅筛选和指南页实时共用字典数据</p>
      </div>
      <div class="page-head__actions">
        <el-button :icon="RefreshIcon" @click="refreshActive">刷新</el-button>
      </div>
    </header>

    <nav class="dict-segments">
      <button
        v-for="seg in segments"
        :key="seg.key"
        type="button"
        class="dict-segment"
        :class="{ 'is-active': activeTab === seg.key }"
        @click="switchTab(seg.key)"
      >
        <el-icon :size="15"><component :is="seg.icon" /></el-icon>
        {{ seg.label }}
        <em>{{ seg.hint }}</em>
      </button>
    </nav>

    <KeepAlive>
      <component :is="activeComponent" :ref="setPanelRef" />
    </KeepAlive>
  </div>
</template>

<script setup>
import { computed, ref, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Grid, MapLocation, Operation, Reading, Refresh } from '@element-plus/icons-vue'
import CategoryPanel from '@/components/admin/dict/CategoryPanel.vue'
import LocationPanel from '@/components/admin/dict/LocationPanel.vue'
import ConfigPanel from '@/components/admin/dict/ConfigPanel.vue'
import GuidePanel from '@/components/admin/dict/GuidePanel.vue'

const RefreshIcon = Refresh
const route = useRoute()
const router = useRouter()

const segments = [
  { key: 'category', label: '分类管理', hint: '两级分类 · 证件卡类', icon: Grid, comp: CategoryPanel },
  { key: 'location', label: '地点管理', hint: '校区 · 建筑/区域', icon: MapLocation, comp: LocationPanel },
  { key: 'config', label: '平台参数', hint: '阈值 · 逾期天数', icon: Operation, comp: ConfigPanel },
  { key: 'guide', label: '办事指南', hint: 'FAQ · 分类排序', icon: Reading, comp: GuidePanel }
]

const activeTab = computed(() => {
  return segments.some((s) => s.key === route.query.tab) ? route.query.tab : 'category'
})

const activeComponent = computed(() => {
  return segments.find((s) => s.key === activeTab.value).comp
})

const panelRef = shallowRef(null)
const setPanelRef = (instance) => {
  panelRef.value = instance
}

const switchTab = (key) => {
  if (key !== activeTab.value) {
    router.replace({ query: { ...route.query, tab: key } })
  }
}

const refreshActive = () => {
  panelRef.value?.reload?.()
}
</script>

<style scoped>
.admin-dict {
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

/* 子页分段控制 */
.dict-segments {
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

.dict-segment {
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

.dict-segment:hover {
  color: var(--lf-primary);
}

.dict-segment.is-active {
  background: #fff;
  color: var(--lf-primary);
  font-weight: 600;
  box-shadow: 0 1px 2px rgba(31, 35, 41, 0.06);
}

.dict-segment em {
  font-style: normal;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.dict-segment.is-active em {
  color: rgba(37, 99, 235, 0.72);
}

@media (max-width: 768px) {
  .page-head {
    flex-direction: column;
    align-items: stretch;
  }

  .page-head__actions {
    display: flex;
  }

  .page-head__actions .el-button {
    flex: 1;
  }

  .dict-segments {
    width: 100%;
  }

  .dict-segment {
    flex: 1;
    justify-content: center;
    padding: 7px 8px;
  }

  .dict-segment em {
    display: none;
  }
}
</style>
