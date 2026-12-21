<template>
  <div class="portal-page">
    <template v-if="home">
      <PortalHero :stats="home.stats" :categories="home.categories" @photo="openPhotoSeek" />

      <div class="portal-cols">
        <!-- 主栏：拾获网格 + 寻物列表 + 公告条 -->
        <div class="portal-main">
          <FoundGrid :items="home.latestFound || []" />
          <LostList :items="home.latestLost || []" />
          <NoticeBar :notice="home.notice" />
        </div>

        <!-- 侧栏：分类宫格 + 找回率榜 + 高发地点 + 感谢精选 -->
        <aside class="portal-side">
          <CategoryGrid :categories="home.categories || []" />
          <RecoveryRank :ranks="home.stats?.recoveryRank || []" />
          <HotLocations :locations="home.stats?.topLocations || []" />
          <ThanksDigest :items="home.thanksFeatured || []" />
        </aside>
      </div>
    </template>

    <div v-else-if="loading" class="portal-loading">
      <ListSkeleton variant="card" :count="3" />
    </div>

    <EmptyState
      v-else
      title="首页数据加载失败"
      description="请检查网络后重试，或直接前往招领大厅浏览"
      action-text="重新加载"
      @action="loadHome"
    />

    <PhotoSeekDialog ref="photoDialogRef" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import PortalHero from '@/components/portal/PortalHero.vue'
import PhotoSeekDialog from '@/components/portal/PhotoSeekDialog.vue'
import CategoryGrid from '@/components/portal/CategoryGrid.vue'
import FoundGrid from '@/components/portal/FoundGrid.vue'
import LostList from '@/components/portal/LostList.vue'
import NoticeBar from '@/components/portal/NoticeBar.vue'
import RecoveryRank from '@/components/portal/RecoveryRank.vue'
import HotLocations from '@/components/portal/HotLocations.vue'
import ThanksDigest from '@/components/portal/ThanksDigest.vue'
import ListSkeleton from '@/components/common/ListSkeleton.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { getPortalHomeApi } from '@/api/portal'

/**
 * 门户首页（公开浏览）：Hero 搜索/拍照寻物 + 主侧双栏聚合区块，数据一次拉取
 * 移动端折叠为 Hero → 分类 → 拾获 → 寻物 → 榜单 → 公告 单列
 */
const home = ref(null)
const loading = ref(true)
const photoDialogRef = ref(null)

const loadHome = async () => {
  loading.value = true
  try {
    const res = await getPortalHomeApi()
    if (res.success) {
      home.value = res.data
    } else {
      home.value = null
    }
  } catch {
    home.value = null
  } finally {
    loading.value = false
  }
}

const openPhotoSeek = (file) => {
  photoDialogRef.value?.open(file)
}

onMounted(loadHome)
</script>

<style scoped>
.portal-page {
  padding: 2px 0 26px;
  min-height: 60vh;
}

.portal-cols {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 20px;
  align-items: start;
}

.portal-main,
.portal-side {
  display: flex;
  flex-direction: column;
  gap: 20px;
  min-width: 0;
}

.portal-loading {
  padding: 30px 0;
}

/* 按内容区宽度折叠，兼容用户侧栏展开和收起后的可用空间。 */
@container user-content (max-width: 1064px) {
  .portal-cols {
    grid-template-columns: minmax(0, 1fr);
    gap: 20px;
  }

  .portal-main,
  .portal-side {
    display: contents;
  }

  .b-cat {
    order: 1;
  }

  .b-found {
    order: 2;
  }

  .b-lost {
    order: 3;
  }

  .b-rank {
    order: 4;
  }

  .b-hot {
    order: 5;
  }

  .b-notice {
    order: 6;
  }

  .b-thanks {
    order: 7;
  }
}

@media (max-width: 768px) {
  .portal-cols {
    gap: 16px;
  }
}
</style>
