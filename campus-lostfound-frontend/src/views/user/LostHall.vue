<template>
  <HallShell
    type="lost"
    title="寻物大厅"
    subtitle="失主们正在寻找这些物品，看看你身边是否出现了线索"
    unit="寻物信息"
    :switch-hall="{ label: '去招领大厅', path: '/found' }"
    :primary-action="{ label: '发布拾获招领', path: '/publish/found' }"
    empty-title="暂无寻找中的物品"
    empty-description="审核通过的寻物启事将展示在这里"
  >
    <template #aside>
      <HallTip :icon="Box" title="捡到了物品？">
        发布拾获招领登记物品特征，AI 视觉识别与匹配引擎会帮助失主更快找到你。
        <el-button text type="primary" size="small" class="hall-tip-action" @click="router.push('/publish/found')">
          去发布拾获招领
        </el-button>
      </HallTip>
      <HallTip :icon="MagicStick" title="自动匹配">
        寻物信息审核通过后自动参与 AI 匹配，与在架招领相似度高时会双向站内提醒。
      </HallTip>
      <HallTip :icon="Clock" title="时间很重要">
        物品丢失后的前 72 小时找回率最高，发现疑似物品请尽快通过详情页联系失主。
      </HallTip>
    </template>
  </HallShell>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { Box, MagicStick, Clock } from '@element-plus/icons-vue'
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
