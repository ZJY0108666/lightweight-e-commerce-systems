<script setup lang="ts">
import { computed, ref, watch } from 'vue'

const props = withDefaults(
  defineProps<{
    src?: string | null
    alt?: string
    fit?: 'cover' | 'contain' | 'fill' | 'none' | 'scale-down'
    loading?: 'lazy' | 'eager'
  }>(),
  {
    src: '',
    alt: '轻食菜品',
    fit: 'cover',
    loading: 'lazy',
  },
)

const FALLBACK_SVG =
  "data:image/svg+xml;utf8," +
  encodeURIComponent(
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 240">` +
      `<rect width="320" height="240" fill="#f1ede4"/>` +
      `<circle cx="160" cy="112" r="56" fill="#e6efe9"/>` +
      `<path d="M112 118h96c0 26.5-21.5 48-48 48s-48-21.5-48-48Z" fill="#1f6f5c"/>` +
      `<path d="M160 112c6-26 24-44 46-44 0 24-18 44-46 44Z" fill="#d97706"/>` +
      `<circle cx="144" cy="102" r="7" fill="#a8c9b8"/>` +
      `<text x="160" y="196" text-anchor="middle" fill="#6f7a73" font-family="sans-serif" font-size="13">轻食商城 · 新鲜现做</text>` +
      `</svg>`,
  )

const broken = ref(false)

watch(
  () => props.src,
  () => {
    broken.value = false
  },
)

const resolvedSrc = computed(() => {
  if (broken.value || !props.src || !props.src.trim()) {
    return FALLBACK_SVG
  }
  return props.src
})

function handleError() {
  broken.value = true
}
</script>

<template>
  <img
    :src="resolvedSrc"
    :alt="alt"
    :loading="loading"
    :style="{ objectFit: fit }"
    class="safe-image"
    @error="handleError"
  />
</template>

<style scoped>
.safe-image {
  display: block;
  width: 100%;
  height: 100%;
  background: #f1ede4;
}
</style>
