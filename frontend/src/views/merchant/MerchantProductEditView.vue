<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Plus, Upload } from '@element-plus/icons-vue'
import {
  createMerchantProduct,
  fetchMerchantProduct,
  updateMerchantProduct,
  uploadProductImage,
} from '../../api/merchantCatalog'
import { fetchCategories } from '../../api/catalog'
import type { Category, SaveSkuPayload, SpuStatus } from '../../types'
import { dietOptions, goalOptions, splitTags } from '../../utils/food'

interface SkuForm {
  id?: number
  name: string
  priceYuan: string
  stock: number
  active: boolean
}

const route = useRoute()
const router = useRouter()

const editingId = ref<number | null>(null)
const loading = ref(false)
const saving = ref(false)
const uploading = ref(false)
const forcedReason = ref('')
const fileInput = ref<HTMLInputElement | null>(null)

const categories = ref<Category[]>([])
const form = reactive({
  title: '',
  subtitle: '',
  description: '',
  categoryId: null as number | null,
  mainImage: '',
  calories: 0,
  proteinGrams: 0,
  carbsGrams: 0,
  fatGrams: 0,
  allergens: '',
  dietTags: [] as string[],
  goalTags: [] as string[],
  status: 'ON_SALE' as Extract<SpuStatus, 'ON_SALE' | 'OFF_SALE'>,
})
const skus = ref<SkuForm[]>([])

const imagePresets = [
  '/products/quinoa-bowl.svg',
  '/products/shrimp-salad.svg',
  '/products/pumpkin-soup.svg',
  '/products/jasmine-tea.svg',
  '/products/teriyaki-bowl.svg',
  '/products/yogurt.svg',
  '/products/pasta.svg',
  '/products/beef-wrap.svg',
]

onMounted(load)

watch(
  () => route.params.id,
  () => {
    load()
  },
)

async function load() {
  loading.value = true
  try {
    categories.value = await fetchCategories()
    const id = route.params.id
    if (id) {
      editingId.value = Number(id)
      const product = await fetchMerchantProduct(id as string)
      form.title = product.title
      form.subtitle = product.subtitle ?? ''
      form.description = product.description ?? ''
      form.categoryId = product.categoryId
      form.mainImage = product.mainImage
      form.calories = product.calories
      form.proteinGrams = product.proteinGrams
      form.carbsGrams = product.carbsGrams
      form.fatGrams = product.fatGrams
      form.allergens = product.allergens ?? ''
      form.dietTags = splitTags(product.dietTags)
      form.goalTags = splitTags(product.goalTags)
      form.status = product.status === 'FORCED_OFF' ? 'OFF_SALE' : product.status
      forcedReason.value = product.forceOffReason ?? ''
      if (!categories.value.some((category) => category.id === product.categoryId)) {
        categories.value.push({ id: product.categoryId, name: product.categoryName })
      }
      skus.value = product.skus.map((sku) => ({
        id: sku.id,
        name: sku.name,
        priceYuan: (sku.priceCents / 100).toFixed(2),
        stock: sku.stock,
        active: sku.active,
      }))
    } else {
      editingId.value = null
      forcedReason.value = ''
      form.title = ''
      form.subtitle = ''
      form.description = ''
      form.categoryId = categories.value[0]?.id ?? null
      form.mainImage = imagePresets[0]
      form.calories = 0
      form.proteinGrams = 0
      form.carbsGrams = 0
      form.fatGrams = 0
      form.allergens = ''
      form.dietTags = []
      form.goalTags = []
      form.status = 'ON_SALE'
      skus.value = [{ name: '标准份', priceYuan: '', stock: 0, active: true }]
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '商品加载失败')
    await router.replace({ name: 'merchant-products' })
  } finally {
    loading.value = false
  }
}

function addSku() {
  skus.value.push({ name: '', priceYuan: '', stock: 0, active: true })
}

function removeSku(index: number) {
  if (skus.value[index]?.id) {
    ElMessage.warning('已存在的 SKU 不能删除，可关闭「启用」将其下架')
    return
  }
  skus.value.splice(index, 1)
}

function pickImage() {
  fileInput.value?.click()
}

async function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
    ElMessage.warning('仅支持 JPG、PNG、WebP 图片')
    input.value = ''
    return
  }
  if (file.size > 2 * 1024 * 1024) {
    ElMessage.warning('图片大小不能超过 2MB')
    input.value = ''
    return
  }
  uploading.value = true
  try {
    form.mainImage = await uploadProductImage(file)
    ElMessage.success('主图上传成功')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '图片上传失败')
  } finally {
    uploading.value = false
    input.value = ''
  }
}

async function submit() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写商品标题')
    return
  }
  if (!form.categoryId) {
    ElMessage.warning('请选择商品分类')
    return
  }
  if (!form.mainImage) {
    ElMessage.warning('请选择或上传商品主图')
    return
  }
  if (skus.value.length === 0) {
    ElMessage.warning('至少需要一个 SKU')
    return
  }
  const payloadSkus: SaveSkuPayload[] = []
  for (const sku of skus.value) {
    const name = sku.name.trim()
    if (!name) {
      ElMessage.warning('SKU 名称不能为空')
      return
    }
    const price = Number(sku.priceYuan)
    if (!Number.isFinite(price) || price <= 0) {
      ElMessage.warning(`请填写正确的 SKU 价格：${name}`)
      return
    }
    if (!Number.isInteger(sku.stock) || sku.stock < 0) {
      ElMessage.warning(`请填写正确的库存：${name}`)
      return
    }
    payloadSkus.push({
      id: sku.id,
      name,
      priceCents: Math.round(price * 100),
      stock: sku.stock,
      active: sku.active,
    })
  }
  if (!payloadSkus.some((sku) => sku.active)) {
    ElMessage.warning('至少需要一个启用的 SKU')
    return
  }

  saving.value = true
  try {
    const payload = {
      title: form.title.trim(),
      subtitle: form.subtitle.trim(),
      description: form.description.trim(),
      categoryId: form.categoryId,
      mainImage: form.mainImage,
      calories: form.calories,
      proteinGrams: form.proteinGrams,
      carbsGrams: form.carbsGrams,
      fatGrams: form.fatGrams,
      allergens: form.allergens.trim(),
      dietTags: form.dietTags.join(','),
      goalTags: form.goalTags.join(','),
      status: forcedReason.value ? ('FORCED_OFF' as const) : form.status,
      skus: payloadSkus,
    }
    if (editingId.value) {
      await updateMerchantProduct(editingId.value, payload)
      ElMessage.success('商品已更新')
    } else {
      await createMerchantProduct(payload)
      ElMessage.success('商品已创建')
    }
    await router.push({ name: 'merchant-products' })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="edit-page" v-loading="loading">
    <button type="button" class="back-link" @click="router.push({ name: 'merchant-products' })">
      <el-icon><ArrowLeft /></el-icon>
      返回商品管理
    </button>

    <header class="page-heading">
      <div>
        <p class="eyebrow">PRODUCT EDITOR</p>
        <h1>{{ editingId ? '编辑商品' : '新增商品' }}</h1>
        <p class="heading-sub">一 SPU 至少一 SKU；主图支持 JPG/PNG/WebP，单张不超过 2MB。</p>
      </div>
    </header>

    <el-alert
      v-if="forcedReason"
      type="error"
      show-icon
      :closable="false"
      title="该商品正被平台强制下架"
      :description="`原因：${forcedReason}。强制期间不能自行上架；可继续维护信息，恢复由上架由管理员执行。`"
    />

    <section class="panel">
      <h2>基础信息</h2>
      <el-form label-position="top" class="base-form">
        <div class="form-grid">
          <el-form-item label="商品标题">
            <el-input v-model="form.title" maxlength="100" show-word-limit />
          </el-form-item>
          <el-form-item label="副标题">
            <el-input v-model="form.subtitle" maxlength="200" show-word-limit />
          </el-form-item>
          <el-form-item label="分类">
            <el-select v-model="form.categoryId" placeholder="选择一级分类" style="width: 100%">
              <el-option
                v-for="category in categories"
                :key="category.id"
                :label="category.name"
                :value="category.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="上架状态">
            <el-select v-model="form.status" :disabled="!!forcedReason" style="width: 100%">
              <el-option label="在售" value="ON_SALE" />
              <el-option label="已下架" value="OFF_SALE" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="商品介绍">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="2000" show-word-limit />
        </el-form-item>
      </el-form>
    </section>

    <section class="panel">
      <h2>营养与食用标签</h2>
      <el-form label-position="top" class="base-form">
        <div class="form-grid">
          <el-form-item label="热量（kcal）">
            <el-input-number v-model="form.calories" :min="0" :max="5000" controls-position="right" />
          </el-form-item>
          <el-form-item label="蛋白质（g）">
            <el-input-number v-model="form.proteinGrams" :min="0" :max="500" controls-position="right" />
          </el-form-item>
          <el-form-item label="碳水（g）">
            <el-input-number v-model="form.carbsGrams" :min="0" :max="500" controls-position="right" />
          </el-form-item>
          <el-form-item label="脂肪（g）">
            <el-input-number v-model="form.fatGrams" :min="0" :max="500" controls-position="right" />
          </el-form-item>
        </div>
        <el-form-item label="饮食标签">
          <el-select v-model="form.dietTags" multiple placeholder="选择饮食标签" style="width: 100%">
            <el-option v-for="option in dietOptions" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="适用目标">
          <el-select v-model="form.goalTags" multiple placeholder="选择适用目标" style="width: 100%">
            <el-option v-for="option in goalOptions" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="过敏原（逗号分隔，可留空）">
          <el-input v-model="form.allergens" maxlength="200" placeholder="例如：麸质,乳制品,坚果" />
        </el-form-item>
      </el-form>
    </section>

    <section class="panel">
      <div class="panel-head">
        <div>
          <h2>商品主图</h2>
          <p>可上传本地图片，也可直接选择内置素材。</p>
        </div>
        <div class="upload-actions">
          <input
            ref="fileInput"
            type="file"
            accept="image/jpeg,image/png,image/webp"
            hidden
            @change="onFileChange"
          />
          <el-button :loading="uploading" @click="pickImage">
            <el-icon><Upload /></el-icon>
            上传图片
          </el-button>
        </div>
      </div>
      <div class="image-layout">
        <div class="image-preview">
          <img v-if="form.mainImage" :src="form.mainImage" alt="商品主图预览" />
          <span v-else>尚未选择主图</span>
        </div>
        <div class="preset-list">
          <button
            v-for="preset in imagePresets"
            :key="preset"
            type="button"
            class="preset"
            :class="{ active: form.mainImage === preset }"
            @click="form.mainImage = preset"
          >
            <img :src="preset" alt="内置素材" />
          </button>
        </div>
      </div>
    </section>

    <section class="panel">
      <div class="panel-head">
        <div>
          <h2>SKU 与库存</h2>
          <p>已存在的 SKU 不能删除，可关闭启用；库存变化会写入库存变更记录。</p>
        </div>
        <el-button plain @click="addSku">
          <el-icon><Plus /></el-icon>
          新增 SKU
        </el-button>
      </div>

      <div class="sku-list">
        <div v-for="(sku, index) in skus" :key="sku.id ?? `new-${index}`" class="sku-row">
          <el-form-item label="SKU 名称">
            <el-input v-model="sku.name" maxlength="50" placeholder="例如：标准份" />
          </el-form-item>
          <el-form-item label="价格（元）">
            <el-input v-model="sku.priceYuan" placeholder="例如：26.00" />
          </el-form-item>
          <el-form-item label="库存">
            <el-input-number v-model="sku.stock" :min="0" :max="99999" controls-position="right" />
          </el-form-item>
          <el-form-item label="启用">
            <el-switch v-model="sku.active" />
          </el-form-item>
          <div class="sku-remove">
            <el-button
              text
              type="danger"
              size="small"
              :disabled="!!sku.id"
              :title="sku.id ? '已保存的 SKU 不能删除，请关闭启用' : ''"
              @click="removeSku(index)"
            >
              移除
            </el-button>
          </div>
        </div>
      </div>
    </section>

    <div class="page-actions">
      <el-button type="primary" :loading="saving" :disabled="loading || uploading" @click="submit">
        {{ editingId ? '保存修改' : '创建商品' }}
      </el-button>
      <el-button @click="router.push({ name: 'merchant-products' })">取消</el-button>
    </div>
  </div>
</template>

<style scoped>
.edit-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.back-link {
  align-self: flex-start;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.back-link:hover {
  color: var(--brand);
}

.page-heading h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  letter-spacing: -0.03em;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.heading-sub {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--muted);
}

.panel {
  padding: 24px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.panel h2 {
  margin: 0 0 16px;
  font-size: 19px;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 18px;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.panel-head h2 {
  margin: 0;
}

.panel-head p {
  margin: 6px 0 0;
  font-size: 11px;
  color: var(--muted);
}

.upload-actions {
  flex: 0 0 auto;
}

.image-layout {
  display: grid;
  grid-template-columns: 260px 1fr;
  gap: 18px;
}

.image-preview {
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  aspect-ratio: 4 / 3;
  font-size: 11px;
  color: var(--muted);
  background: #f0ece1;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.image-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.preset-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(96px, 1fr));
  gap: 8px;
  align-content: start;
}

.preset {
  overflow: hidden;
  padding: 0;
  aspect-ratio: 4 / 3;
  background: #f0ece1;
  border: 2px solid transparent;
  border-radius: 9px;
  cursor: pointer;
}

.preset img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.preset.active {
  border-color: var(--brand);
}

.sku-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.sku-row {
  display: grid;
  grid-template-columns: 1.4fr 1fr 0.9fr 0.6fr auto;
  align-items: end;
  gap: 12px;
  padding: 14px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.sku-row :deep(.el-form-item) {
  margin-bottom: 0;
}

.sku-remove {
  padding-bottom: 2px;
}

.page-actions {
  display: flex;
  gap: 10px;
  padding-bottom: 20px;
}

@media (max-width: 900px) {
  .form-grid,
  .image-layout {
    grid-template-columns: 1fr;
  }

  .sku-row {
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 560px) {
  .panel-head {
    flex-direction: column;
  }

  .sku-row {
    grid-template-columns: 1fr;
  }
}
</style>
