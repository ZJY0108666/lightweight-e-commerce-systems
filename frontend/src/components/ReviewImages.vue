<script setup lang="ts">
defineProps<{
  images: string[]
}>()
</script>

<template>
  <div v-if="images.length" class="review-images">
    <el-image
      v-for="(image, index) in images"
      :key="image"
      :src="image"
      :preview-src-list="images"
      :initial-index="index"
      fit="cover"
      preview-teleported
      class="review-image"
    />
  </div>
</template>

<style scoped>
.review-images {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.review-image {
  width: 76px;
  height: 76px;
  border: 1px solid var(--line);
  border-radius: 8px;
  cursor: zoom-in;
  background: #f1ede4;
}
</style>
