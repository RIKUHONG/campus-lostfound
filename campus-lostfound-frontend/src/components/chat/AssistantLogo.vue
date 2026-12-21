<template>
  <BrandLogo :size="size" class="assistant-logo" />
</template>

<script setup>
import BrandLogo from '@/components/common/BrandLogo.vue'

/** 寻物智能体沿用全局失物盒与归还箭头标识，保留各展示入口的 size 接口。 */
defineProps({
  size: { type: [Number, String], default: 22 }
})
</script>

<style scoped>
.assistant-logo {
  display: block;
  flex-shrink: 0;
}
</style>
