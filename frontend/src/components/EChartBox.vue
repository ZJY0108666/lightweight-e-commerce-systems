<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { init, type ECharts, type ECOption } from '../utils/echarts'

const props = withDefaults(
  defineProps<{
    option: ECOption
    height?: string
  }>(),
  {
    height: '280px',
  },
)

const containerRef = ref<HTMLElement | null>(null)
let chart: ECharts | null = null
let resizeObserver: ResizeObserver | null = null

onMounted(() => {
  if (!containerRef.value) return
  chart = init(containerRef.value)
  chart.setOption(props.option, { notMerge: true })
  if (typeof ResizeObserver !== 'undefined') {
    resizeObserver = new ResizeObserver(() => {
      chart?.resize()
    })
    resizeObserver.observe(containerRef.value)
  }
})

watch(
  () => props.option,
  (next) => {
    if (chart) {
      chart.setOption(next, { notMerge: true })
    }
  },
  { deep: true },
)

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  resizeObserver = null
  chart?.dispose()
  chart = null
})
</script>

<template>
  <div ref="containerRef" class="echart-box" :style="{ height }" />
</template>

<style scoped>
.echart-box {
  width: 100%;
  min-width: 0;
}
</style>
