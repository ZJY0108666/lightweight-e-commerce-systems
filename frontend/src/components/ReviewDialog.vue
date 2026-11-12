<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { submitReview, uploadReviewImage } from '../api/review'
import type { OrderItem } from '../types'
import { formatPrice } from '../utils/format'

const props = defineProps<{
  modelValue: boolean
  orderNo: string
  item: OrderItem | null
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  submitted: []
}>()

const MAX_IMAGES = 3
const MAX_IMAGE_SIZE = 2 * 1024 * 1024
const ALLOWED_IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp']

const rating = ref(5)
const content = ref('')
const images = ref<string[]>([])
const uploading = ref(false)
const fileInput = ref<HTMLInputElement | null>(null)
const submitting = ref(false)

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      rating.value = 5
      content.value = ''
      images.value = []
      uploading.value = false
    }
  },
)

function close() {
  emit('update:modelValue', false)
}

function pickImage() {
  fileInput.value?.click()
}

async function onFilesSelected(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files ?? [])
  input.value = ''
  if (!files.length) return
  const slots = MAX_IMAGES - images.value.length
  if (files.length > slots) {
    ElMessage.warning(`最多上传 ${MAX_IMAGES} 张图片`)
  }
  uploading.value = true
  try {
    for (const file of files.slice(0, slots)) {
      if (!ALLOWED_IMAGE_TYPES.includes(file.type)) {
        ElMessage.warning(`${file.name} 格式不支持，请选择 JPG、PNG 或 WebP`)
        continue
      }
      if (file.size > MAX_IMAGE_SIZE) {
        ElMessage.warning(`${file.name} 超过 2MB`)
        continue
      }
      try {
        images.value.push(await uploadReviewImage(file))
      } catch (error) {
        ElMessage.error(error instanceof Error ? error.message : '图片上传失败')
      }
    }
  } finally {
    uploading.value = false
  }
}

function removeImage(index: number) {
  images.value.splice(index, 1)
}

async function submit() {
  if (!props.item) return
  const text = content.value.trim()
  if (!text) {
    ElMessage.warning('请填写评价内容')
    return
  }
  if (uploading.value) {
    ElMessage.warning('图片还在上传中，请稍候')
    return
  }
  submitting.value = true
  try {
    await submitReview(props.orderNo, {
      orderItemId: props.item.id,
      rating: rating.value,
      content: text,
      images: images.value,
    })
    ElMessage.success('评价已发布')
    emit('submitted')
    close()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '评价提交失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="评价商品"
    width="480px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-if="item" class="review-target">
      <img :src="item.mainImage" :alt="item.spuTitle" />
      <div>
        <strong>{{ item.spuTitle }}</strong>
        <span>{{ item.skuName }} · {{ formatPrice(item.priceCents) }} × {{ item.quantity }}</span>
      </div>
    </div>

    <el-form label-position="top" class="review-form">
      <el-form-item label="评分">
        <el-rate v-model="rating" :texts="['很差', '较差', '一般', '满意', '非常满意']" show-text />
      </el-form-item>
      <el-form-item label="评价内容">
        <el-input
          v-model="content"
          type="textarea"
          :rows="4"
          maxlength="500"
          show-word-limit
          placeholder="说说商品的口味、包装或配送体验（最多 500 字）"
        />
      </el-form-item>
      <el-form-item label="商品实拍（选填，最多 3 张）">
        <div class="photo-editor">
          <div v-for="(image, index) in images" :key="image" class="photo-item">
            <img :src="image" alt="晒图预览" />
            <button type="button" class="photo-remove" @click="removeImage(index)">×</button>
          </div>
          <button
            v-if="images.length < MAX_IMAGES"
            type="button"
            class="photo-add"
            :disabled="uploading"
            @click="pickImage"
          >
            {{ uploading ? '上传中…' : '+ 上传实拍' }}
          </button>
          <input
            ref="fileInput"
            type="file"
            accept="image/jpeg,image/png,image/webp"
            multiple
            class="photo-input"
            @change="onFilesSelected"
          />
        </div>
        <p class="photo-hint">支持 JPG / PNG / WebP，单张不超过 2MB</p>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="submitting" :disabled="uploading" @click="submit">
        发布评价
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.review-target {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  margin-bottom: 18px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.review-target img {
  width: 62px;
  height: 52px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.review-target div {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.review-target strong {
  font-size: 13px;
}

.review-target span {
  font-size: 11px;
  color: var(--muted);
}

.review-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.photo-editor {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.photo-item {
  position: relative;
  width: 76px;
  height: 76px;
}

.photo-item img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border: 1px solid var(--line);
  border-radius: 8px;
}

.photo-remove {
  position: absolute;
  top: -7px;
  right: -7px;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  padding: 0;
  font-size: 14px;
  line-height: 1;
  color: #fff;
  background: rgba(31, 55, 47, 0.8);
  border: 0;
  border-radius: 50%;
  cursor: pointer;
}

.photo-add {
  width: 76px;
  height: 76px;
  padding: 0 6px;
  font: inherit;
  font-size: 11px;
  line-height: 1.4;
  color: var(--muted);
  background: #fbfaf6;
  border: 1px dashed var(--line);
  border-radius: 8px;
  cursor: pointer;
}

.photo-add:disabled {
  cursor: wait;
  opacity: 0.6;
}

.photo-input {
  display: none;
}

.photo-hint {
  width: 100%;
  margin: 2px 0 0;
  font-size: 10px;
  color: #9a9587;
}
</style>
