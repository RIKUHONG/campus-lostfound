<template>
  <img
    class="brand-logo"
    :src="brandMark"
    :width="size"
    :height="size"
    :style="{ width: dimension, height: dimension }"
    :alt="alt"
    :aria-hidden="alt ? undefined : true"
    :draggable="false"
  />
</template>

<script setup>
import { computed } from 'vue'
import brandMark from '@/assets/auth/brand-mark-128.png'

const props = defineProps({
  size: { type: [Number, String], default: 32 },
  alt: { type: String, default: '' }
})
const dimension = computed(() => /^\d+(\.\d+)?$/.test(String(props.size)) ? `${props.size}px` : props.size)
</script>

<style scoped>
.brand-logo {
  display: block;
  flex-shrink: 0;
  object-fit: contain;
}
</style>
