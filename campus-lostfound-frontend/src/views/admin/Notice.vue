<template>
  <div class="admin-notice">
    <header class="page-head">
      <div>
        <h2 class="page-head__title">公告管理</h2>
        <p class="page-head__sub">
          平台公告与招领处通知的统一运营：富文本发布、置顶排序与上线推送，上线即全站通知
        </p>
      </div>
      <div class="page-head__actions">
        <el-button :icon="View" @click="openFrontPage">前台公告页</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新建公告</el-button>
      </div>
    </header>

    <div class="an-grid">
      <main class="an-main">
        <!-- 状态分段控制（计数来自真实统计） -->
        <nav class="an-segments">
          <button
            v-for="seg in statusSegments"
            :key="String(seg.value)"
            type="button"
            class="an-segment"
            :class="{ 'is-active': filters.status === seg.value }"
            @click="switchStatus(seg.value)"
          >
            {{ seg.label }}<em>{{ seg.count }}</em>
          </button>

          <div class="an-toolbar">
            <el-input
              v-model="filters.keyword"
              placeholder="搜索公告标题"
              clearable
              class="an-search"
              :prefix-icon="Search"
              @keyup.enter="search()"
              @clear="search()"
            />
            <el-select
              v-model="filters.type"
              class="an-type"
              @change="search()"
            >
              <el-option label="全部类型" value="" />
              <el-option label="平台公告" value="platform" />
              <el-option label="招领处通知" value="staff" />
            </el-select>
            <el-button :icon="Refresh" text @click="resetFilters()">重置</el-button>
          </div>
        </nav>

        <ListSkeleton v-if="loading" variant="row" :count="4" />

        <EmptyState
          v-else-if="!records.length"
          icon="Bell"
          title="暂无公告"
          :description="emptyText"
          action-text="新建公告"
          :action-icon="Plus"
          @action="openCreate"
        />

        <template v-else>
          <TransitionGroup name="row-fade" tag="div" class="an-list">
            <NoticeRow
              v-for="row in records"
              :key="row.id"
              :notice="row"
              @edit="openEdit"
              @top="toggleTop"
              @online="toggleOnline"
              @remove="remove"
            />
          </TransitionGroup>

          <div class="an-pagination">
            <el-pagination
              v-model:current-page="pagination.page"
              v-model:page-size="pagination.size"
              :total="total"
              :page-sizes="[10, 20, 50]"
              layout="total, prev, pager, next"
              background
              @current-change="load()"
              @size-change="search()"
            />
          </div>
        </template>
      </main>

      <aside class="an-aside">
        <!-- 运营概览：次级指标以文本行呈现，不做大卡片 -->
        <section class="an-panel">
          <h3 class="an-panel__title">运营概览</h3>
          <ul class="an-kpis">
            <li>
              <span>上线中</span><i /><em>{{ stats.online || 0 }}</em>
            </li>
            <li>
              <span>已下线</span><i /><em>{{ stats.offline || 0 }}</em>
            </li>
            <li>
              <span>置顶展示</span><i /><em>{{ stats.top || 0 }}</em>
            </li>
            <li>
              <span>平台公告</span><i /><em>{{ stats.platform || 0 }}</em>
            </li>
            <li>
              <span>招领处通知</span><i /><em>{{ stats.staff || 0 }}</em>
            </li>
          </ul>
          <p class="an-panel__foot text-muted">共 {{ stats.total || 0 }} 条公告记录</p>
        </section>

        <section class="an-panel">
          <h3 class="an-panel__title">发布要点</h3>
          <ul class="an-tips">
            <li>上线即向全体启用账号推送站内公告，在线用户通过实时通道即刻收到</li>
            <li>下线后首页公告条、公告列表与详情页同步隐藏，已推送的站内信不撤回</li>
            <li>置顶公告在首页公告条与前台列表优先展示，多条置顶按发布时间排序</li>
            <li>正文在保存前经过白名单清洗，脚本与危险标签会被自动过滤</li>
          </ul>
        </section>

        <section class="an-panel">
          <h3 class="an-panel__title">前台最新上线</h3>
          <ul v-if="latestOnline.length" class="an-latest">
            <li v-for="item in latestOnline" :key="item.id">
              <router-link :to="`/notice/${item.id}`" target="_blank" class="an-latest__link">
                <span class="an-latest__title">{{ item.title }}</span>
                <span class="text-muted">{{ shortDate(item.publishTime) }}</span>
              </router-link>
            </li>
          </ul>
          <p v-else class="text-muted an-panel__foot">前台暂无上线公告</p>
        </section>
      </aside>
    </div>

    <NoticeEditDialog v-model="dialogVisible" scope="admin" :notice="editing" @saved="reload()" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, Refresh, Search, View } from '@element-plus/icons-vue'
import NoticeRow from '@/components/notice/NoticeRow.vue'
import NoticeEditDialog from '@/components/notice/NoticeEditDialog.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { useNoticeManage } from '@/composables/useNoticeManage'
import { fetchPublicNoticePage } from '@/api/notice'

/**
 * 管理端公告管理：主列表（状态分段 + 类型/关键词筛选）+ 侧栏运营概览与前台速览
 */
const router = useRouter()
const {
  records,
  loading,
  total,
  filters,
  pagination,
  stats,
  load,
  search,
  resetFilters,
  toggleTop,
  toggleOnline,
  remove,
  reload
} = useNoticeManage('admin')

const dialogVisible = ref(false)
const editing = ref(null)
const latestOnline = ref([])

const statusSegments = computed(() => [
  { label: '全部', value: null, count: stats.value.total || 0 },
  { label: '已上线', value: 1, count: stats.value.online || 0 },
  { label: '已下线', value: 0, count: stats.value.offline || 0 }
])

const emptyText = computed(() => {
  if (filters.keyword) return '未找到匹配的公告，试试其他关键词'
  if (filters.status === 1) return '暂无上线公告，发布并上线后将推送到前台'
  if (filters.status === 0) return '暂无下线公告'
  return '发布第一条平台公告，上线后将在首页与消息中心同步可见'
})

const switchStatus = (status) => {
  if (filters.status === status) return
  filters.status = status
  pagination.page = 1
  load()
}

const openCreate = () => {
  editing.value = null
  dialogVisible.value = true
}

const openEdit = (row) => {
  editing.value = row
  dialogVisible.value = true
}

const openFrontPage = () => window.open(router.resolve('/notice').href, '_blank')

const loadLatestOnline = async () => {
  try {
    const res = await fetchPublicNoticePage({ pageSize: 4 })
    if (res.success) latestOnline.value = res.data?.records || []
  } catch {
    // 前台速览加载失败不影响管理列表
  }
}

const shortDate = (time) => (time ? String(time).slice(0, 10) : '')

onMounted(() => {
  reload()
  loadLatestOnline()
})
</script>

<style scoped>
.admin-notice {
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

.page-head__actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

/* 双栏：主列表 + 侧栏 */
.an-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 280px;
  gap: 20px;
  align-items: start;
}

.an-main {
  min-width: 0;
}

/* 状态分段 + 工具行 */
.an-segments {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  padding: 10px 12px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: #fff;
}

.an-segment {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 14px;
  border: 1px solid transparent;
  border-radius: 999px;
  background: transparent;
  font-size: 13px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.an-segment:hover {
  color: var(--lf-primary);
}

.an-segment.is-active {
  border-color: rgba(37, 99, 235, 0.35);
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
  font-weight: 600;
}

.an-segment em {
  font-style: normal;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.an-segment.is-active em {
  color: var(--lf-primary);
}

.an-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.an-search {
  width: 220px;
}

.an-type {
  width: 128px;
}

.an-list {
  margin-top: 4px;
}

.an-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}

.row-fade-enter-active {
  transition: opacity 0.2s ease-out;
}

.row-fade-enter-from {
  opacity: 0;
}

/* 侧栏面板：轻分区，无嵌套卡片 */
.an-aside {
  display: flex;
  flex-direction: column;
  gap: 16px;
  position: sticky;
  top: 8px;
}

.an-panel {
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: #fff;
  padding: 16px 18px;
}

.an-panel__title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lf-text);
  margin-bottom: 12px;
}

.an-kpis {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.an-kpis li {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 13px;
  color: var(--lf-text-secondary);
}

.an-kpis i {
  flex: 1;
  border-bottom: 1px dotted var(--lf-border);
  transform: translateY(-3px);
}

.an-kpis em {
  font-style: normal;
  font-weight: 600;
  color: var(--lf-text);
  font-variant-numeric: tabular-nums;
}

.an-panel__foot {
  font-size: 12px;
  margin-top: 12px;
}

.an-tips {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.an-tips li {
  position: relative;
  padding-left: 14px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--lf-text-muted);
}

.an-tips li::before {
  content: '';
  position: absolute;
  left: 2px;
  top: 8px;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--lf-primary-light);
  opacity: 0.55;
}

.an-latest {
  list-style: none;
  display: flex;
  flex-direction: column;
}

.an-latest li + li {
  border-top: 1px solid var(--lf-border-light);
}

.an-latest__link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 0;
  text-decoration: none;
}

.an-latest__title {
  font-size: 13px;
  color: var(--lf-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transition: color var(--lf-transition);
}

.an-latest__link:hover .an-latest__title {
  color: var(--lf-primary);
}

.an-latest__link span:last-child {
  font-size: 12px;
  flex-shrink: 0;
}

@media (max-width: 992px) {
  .an-grid {
    grid-template-columns: 1fr;
  }

  .an-aside {
    position: static;
    flex-direction: row;
    flex-wrap: wrap;
  }

  .an-panel {
    flex: 1 1 240px;
  }
}

@media (max-width: 768px) {
  .page-head {
    flex-direction: column;
  }

  .page-head__actions {
    width: 100%;
  }

  .page-head__actions .el-button {
    flex: 1;
  }

  .an-segments {
    align-items: stretch;
    flex-direction: column;
  }

  .an-toolbar {
    margin-left: 0;
    width: 100%;
    flex-wrap: wrap;
  }

  .an-search {
    width: 100%;
    flex: 1 1 100%;
  }

  .an-type {
    flex: 1;
  }

  .an-aside {
    flex-direction: column;
  }
}
</style>
