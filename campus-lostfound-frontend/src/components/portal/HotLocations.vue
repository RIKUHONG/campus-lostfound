<template>
  <PortalSection title="失物高发地点" hint="在架招领拾获点 · TOP6" class="b-hot">
    <RankBarChart
      :bars="bars"
      :loading="loading"
      :height="236"
      unit="件"
      empty-title="暂无拾获记录"
      empty-description="招领物品登记拾获地点后在此聚合"
      @select="goLocation"
    />
  </PortalSection>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import PortalSection from './PortalSection.vue'
import RankBarChart from '@/components/charts/RankBarChart.vue'

/**
 * 失物高发地点 TOP6：在架招领按拾获地点聚合，条形可点击带 locationId 进大厅筛选
 */
const props = defineProps({
  locations: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const router = useRouter()

const bars = computed(() =>
  (props.locations || []).map((item) => ({
    id: item.locationId,
    name: item.name,
    value: item.value
  }))
)

const goLocation = (bar) => {
  router.push({ path: '/found', query: { locationId: String(bar.id) } })
}
</script>
