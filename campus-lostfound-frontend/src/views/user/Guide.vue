<template>
  <div class="guide-page">
    <header class="gd-header">
      <div class="gd-header__main">
        <div class="gd-title-row">
          <el-icon class="gd-title-icon"><Reading /></el-icon>
          <h1 class="gd-title">办事指南</h1>
        </div>
        <p class="gd-subtitle text-muted">
          发布、认领、证件核验与逾期实物处理的常见问题都在这里，找不到答案可以直接问 寻物智能体
        </p>
      </div>
      <el-button type="primary" :icon="ChatDotRound" @click="askAssistant()">咨询 寻物智能体</el-button>
    </header>

    <div class="gd-grid">
      <main class="gd-main">
        <div class="gd-toolbar">
          <div class="gd-cats">
            <button
              v-for="cat in categoryChips"
              :key="String(cat.value)"
              type="button"
              class="gd-cat"
              :class="{ 'is-active': category === cat.value }"
              @click="setCategory(cat.value)"
            >
              {{ cat.label }}<em>{{ cat.count }}</em>
            </button>
          </div>
          <el-input
            v-model="keyword"
            class="gd-search"
            placeholder="搜索问题关键词"
            clearable
            :prefix-icon="Search"
          />
        </div>

        <ListSkeleton v-if="loading" variant="row" :count="4" />

        <EmptyState
          v-else-if="!filtered.length"
          :icon="Reading"
          title="没有找到相关问题"
          description="换个关键词试试，或带着问题去咨询 寻物智能体"
          :action-text="keyword ? '问 寻物智能体' : ''"
          @action="askAssistant()"
        />

        <FaqAccordion
          v-else
          ref="accordionRef"
          :guides="filtered"
          :expanded-id="expandedId"
          :empty-text="keyword ? '没有匹配「' + keyword + '」的问题，可换词或咨询 寻物智能体' : ''"
          @toggle="toggle"
          @ask="askAssistant"
        />
      </main>

      <GuideSidebar :top-questions="topQuestions" @locate="locate" @ask="askAssistant" />
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChatDotRound, Reading, Search } from '@element-plus/icons-vue'
import FaqAccordion from '@/components/guide/FaqAccordion.vue'
import GuideSidebar from '@/components/guide/GuideSidebar.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import { getGuideListApi } from '@/api/guide'

/**
 * 办事指南（公开）：分类 chips + 关键词本地过滤 + 手风琴 FAQ
 * ?focus=id 支撑 寻物智能体指南卡片锚点直达（自动展开并滚动定位）
 */
const route = useRoute()
const router = useRouter()

const loading = ref(false)
const guides = ref([])
const category = ref('')
const keyword = ref('')
const expandedId = ref(null)

const accordionRef = ref(null)

const CATEGORY_ORDER = ['publish', 'claim', 'credential', 'overdue', 'material', 'other']

const categoryChips = computed(() => {
  const counts = new Map()
  for (const item of guides.value) {
    counts.set(item.category, (counts.get(item.category) || 0) + 1)
  }
  const chips = [{ label: '全部', value: '', count: guides.value.length }]
  for (const key of CATEGORY_ORDER) {
    if (counts.has(key)) {
      chips.push({
        label: guides.value.find((g) => g.category === key)?.categoryLabel || key,
        value: key,
        count: counts.get(key)
      })
    }
  }
  return chips
})

const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return guides.value.filter((item) => {
    if (category.value && item.category !== category.value) return false
    if (!kw) return true
    return (
      item.question.toLowerCase().includes(kw) ||
      String(item.answer || '').toLowerCase().includes(kw)
    )
  })
})

const topQuestions = computed(() => guides.value.slice(0, 5))

const setCategory = (value) => {
  category.value = value
  if (expandedId.value !== null && !filtered.value.some((g) => g.id === expandedId.value)) {
    expandedId.value = filtered.value.length ? filtered.value[0].id : null
  }
}

const toggle = (id) => {
  expandedId.value = expandedId.value === id ? null : id
}

const locate = async (id) => {
  const target = guides.value.find((g) => g.id === id)
  if (!target) return
  if (category.value && target.category !== category.value) category.value = ''
  if (keyword.value) keyword.value = ''
  expandedId.value = id
  await nextTick()
  accordionRef.value?.scrollToItem(id)
}

const askAssistant = (item) => {
  router.push({ path: '/assistant', query: item ? { q: item.question } : {} })
}

onMounted(async () => {
  loading.value = true
  try {
    const res = await getGuideListApi()
    if (res.success) {
      guides.value = res.data || []
      const focus = Number(route.query.focus)
      if (focus && guides.value.some((g) => g.id === focus)) {
        expandedId.value = focus
        await nextTick()
        accordionRef.value?.scrollToItem(focus)
      } else if (guides.value.length) {
        expandedId.value = guides.value[0].id
      }
    }
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.guide-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.gd-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--lf-border-light);
}

.gd-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.gd-title-icon {
  font-size: 22px;
  color: var(--lf-primary);
  opacity: 0.85;
}

.gd-title {
  font-size: 21px;
  font-weight: 600;
  color: var(--lf-text);
}

.gd-subtitle {
  margin-top: 5px;
  font-size: 13px;
  max-width: 560px;
}

.gd-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 292px;
  gap: 24px;
  align-items: start;
}

.gd-main {
  min-width: 0;
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 8px 14px 12px;
}

.gd-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  padding: 8px 6px 12px;
  border-bottom: 1px solid var(--lf-border-light);
}

.gd-cats {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.gd-cat {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid transparent;
  background: transparent;
  border-radius: 999px;
  padding: 2.5px 12px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.gd-cat:hover {
  color: var(--lf-primary);
}

.gd-cat.is-active {
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
}

.gd-cat em {
  font-style: normal;
  font-size: 11.5px;
  opacity: 0.75;
  font-variant-numeric: tabular-nums;
}

.gd-search {
  width: 220px;
  flex-shrink: 0;
}

@media (max-width: 992px) {
  .gd-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .gd-header {
    flex-direction: column;
    align-items: stretch;
  }

  .gd-main {
    padding: 6px 10px 10px;
  }

  .gd-toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .gd-search {
    width: 100%;
  }
}
</style>
