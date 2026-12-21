import { onBeforeUnmount, onMounted, ref } from 'vue'

/**
 * 响应式断点（开发清单：≤768px 移动端适配）
 * 返回响应式布尔值，跨组件复用（抽屉全屏化 / 布局降列等场景）
 */
export const useIsMobile = (breakpoint = 768) => {
  const isMobile = ref(false)
  let stop = null

  onMounted(() => {
    const update = () => (isMobile.value = window.innerWidth <= breakpoint)
    update()
    if (typeof window.matchMedia === 'function') {
      const query = window.matchMedia(`(max-width: ${breakpoint}px)`)
      query.addEventListener('change', update)
      stop = () => query.removeEventListener('change', update)
    }
  })

  onBeforeUnmount(() => stop?.())

  return isMobile
}
