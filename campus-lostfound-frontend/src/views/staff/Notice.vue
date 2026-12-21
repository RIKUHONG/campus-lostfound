<template>
  <div class="staff-notice">
    <header class="page-head">
      <div>
        <h2 class="page-head__title">招领处通知</h2>
        <p class="page-head__sub">
          面向全校师生发布招领处服务通知（停办调整、证件集中招领、逾期处理等），上线后首页公告条与消息中心同步可见
        </p>
      </div>
      <el-button type="primary" :icon="EditPen" @click="openCreate">发布通知</el-button>
    </header>

    <!-- 发布说明横带：左说明右指标，次级数据以文本行内呈现 -->
    <section class="sn-banner">
      <div class="sn-banner__main">
        <el-icon class="sn-banner__icon"><Promotion /></el-icon>
        <div class="sn-banner__text">
          <strong>上线即全站可达</strong>
          <span class="text-muted">
            通知上线后向全体启用账号推送站内信，在线用户实时收到；首页公告条置顶展示，前台公告页长期可查
          </span>
        </div>
      </div>
      <div class="sn-banner__stats">
        <span class="sn-stat"><em>{{ stats.online || 0 }}</em>上线中</span>
        <span class="sn-divider" />
        <span class="sn-stat"><em>{{ stats.top || 0 }}</em>置顶</span>
        <span class="sn-divider" />
        <span class="sn-stat"><em>{{ stats.offline || 0 }}</em>已下线</span>
      </div>
    </section>

    <nav class="sn-toolbar">
      <div class="sn-status-group">
        <button
          v-for="seg in statusSegments"
          :key="String(seg.value)"
          type="button"
          class="sn-status"
          :class="{ 'is-active': filters.status === seg.value }"
          @click="switchStatus(seg.value)"
        >
          {{ seg.label }}<em>{{ seg.count }}</em>
        </button>
      </div>
      <el-input
        v-model="filters.keyword"
        placeholder="搜索通知标题"
        clearable
        class="sn-search"
        :prefix-icon="Search"
        @keyup.enter="search()"
        @clear="search()"
      />
    </nav>

    <ListSkeleton v-if="loading" variant="row" :count="4" />

    <EmptyState
      v-else-if="!records.length"
      icon="Bell"
      title="还没有发布过通知"
      :description="
        filters.keyword
          ? '未找到匹配的通知，试试其他关键词'
          : '发布第一条招领处通知，例如证件集中招领、服务时间调整或逾期实物处理提醒'
      "
      action-text="发布通知"
      :action-icon="EditPen"
      @action="openCreate"
    />

    <template v-else>
      <div class="sn-list">
        <NoticeRow
          v-for="row in records"
          :key="row.id"
          :notice="row"
          :show-type="false"
          @edit="openEdit"
          @top="toggleTop"
          @online="toggleOnline"
          @remove="remove"
        />
      </div>

      <div class="sn-pagination">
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

    <NoticeEditDialog v-model="dialogVisible" scope="staff" :notice="editing" @saved="reload()" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { EditPen, Promotion, Search } from '@element-plus/icons-vue'
import NoticeRow from '@/components/notice/NoticeRow.vue'
import NoticeEditDialog from '@/components/notice/NoticeEditDialog.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { useNoticeManage } from '@/composables/useNoticeManage'

/**
 * 招领处通知工作台：说明横带 + 状态/关键词筛选 + 行式列表（固定 type=staff）
 */
const {
  records,
  loading,
  total,
  filters,
  pagination,
  stats,
  load,
  search,
  toggleTop,
  toggleOnline,
  remove,
  reload
} = useNoticeManage('staff')

const dialogVisible = ref(false)
const editing = ref(null)

const statusSegments = computed(() => [
  { label: '全部', value: null, count: stats.value.total || 0 },
  { label: '已上线', value: 1, count: stats.value.online || 0 },
  { label: '已下线', value: 0, count: stats.value.offline || 0 }
])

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

onMounted(reload)
</script>

<style scoped>
.staff-notice {
  display: flex;
  flex-direction: column;
  gap: 14px;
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
}

/* 发布说明横带 */
.sn-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 14px 18px;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  background: #fff;
}

.sn-banner__main {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.sn-banner__icon {
  font-size: 20px;
  color: var(--lf-primary);
  opacity: 0.85;
  flex-shrink: 0;
}

.sn-banner__text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.sn-banner__text strong {
  font-size: 13.5px;
  color: var(--lf-text);
}

.sn-banner__text span {
  font-size: 12.5px;
  line-height: 1.6;
}

.sn-banner__stats {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

.sn-stat {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  font-size: 12.5px;
  color: var(--lf-text-muted);
}

.sn-stat em {
  font-style: normal;
  font-size: 17px;
  font-weight: 600;
  color: var(--lf-text);
  font-variant-numeric: tabular-nums;
}

.sn-divider {
  width: 1px;
  height: 18px;
  background: var(--lf-border-light);
}

/* 筛选工具行 */
.sn-toolbar {
  display: flex;
  align-items: center;
  gap: 14px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--lf-border-light);
}

.sn-status-group {
  display: flex;
  align-items: center;
  gap: 4px;
}

.sn-status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 13px;
  border: none;
  border-radius: 999px;
  background: transparent;
  font-size: 13px;
  color: var(--lf-text-secondary);
  cursor: pointer;
  transition: all var(--lf-transition);
}

.sn-status:hover {
  color: var(--lf-primary);
}

.sn-status.is-active {
  background: var(--lf-primary-bg);
  color: var(--lf-primary);
  font-weight: 600;
}

.sn-status em {
  font-style: normal;
  font-size: 12px;
  color: var(--lf-text-muted);
}

.sn-status.is-active em {
  color: var(--lf-primary);
}

.sn-search {
  width: 240px;
  margin-left: auto;
}

.sn-list {
  background: #fff;
  border: 1px solid var(--lf-border-light);
  border-radius: var(--lf-radius-lg);
  padding: 2px 16px;
}

.sn-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 4px;
}

@media (max-width: 768px) {
  .page-head {
    flex-direction: column;
  }

  .page-head .el-button {
    width: 100%;
  }

  .sn-banner {
    flex-direction: column;
    align-items: flex-start;
    gap: 12px;
  }

  .sn-toolbar {
    flex-wrap: wrap;
    gap: 10px;
  }

  .sn-search {
    width: 100%;
    margin-left: 0;
    order: -1;
  }

  .sn-list {
    padding: 2px 12px;
  }
}
</style>
