<template>
  <HallShell
    type="found"
    title="招领大厅"
    subtitle="被拾获等待认领的物品都在这里，按分类、地点与时间快速定位你的物品"
    unit="在架招领"
    :switch-hall="{ label: '去寻物大厅', path: '/lost' }"
    :primary-action="{ label: '发布寻物启事', path: '/publish/lost' }"
    empty-title="大厅暂无在架招领"
    empty-description="审核通过的招领信息将展示在这里，也可以先发布寻物启事等待匹配"
  >
    <template #aside>
      <HallTip :icon="MagicStick" title="没找到你的物品？">
        发布寻物启事后，AI 匹配引擎会自动比对全部在架招领，命中即双向站内提醒。
        <el-button text type="primary" size="small" class="hall-tip-action" @click="router.push('/publish/lost')">
          去发布寻物启事
        </el-button>
      </HallTip>
      <HallTip :icon="OfficeBuilding" title="招领处代管">
        标注「招领处代管」的物品已登记入实物台账并保管在失物招领处，认领时由工作人员协助核验完成。
      </HallTip>
      <HallTip :icon="Postcard" title="证件卡类说明">
        卡号与姓名已脱敏展示，证件类物品需失主本人到失物招领处人工核验后认领。
      </HallTip>
    </template>
  </HallShell>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { MagicStick, OfficeBuilding, Postcard } from '@element-plus/icons-vue'
import HallShell from '@/components/hall/HallShell.vue'
import HallTip from '@/components/hall/HallTip.vue'

const router = useRouter()
</script>

<style scoped>
.hall-tip-action {
  margin-top: 8px;
  padding: 0;
}
</style>
