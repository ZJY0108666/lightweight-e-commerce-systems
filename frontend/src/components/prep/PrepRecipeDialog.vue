<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus } from '@element-plus/icons-vue'
import { fetchIngredients, saveIngredients } from '../../api/prep'
import type { MerchantPrepItem } from '../../types'

interface RecipeRow {
  name: string
  quantityPerPortion: number
  unit: string
}

const UNITS = ['kg', 'g', 'L', 'ml', '个', '片', '张', '份', '盒']

const props = defineProps<{
  modelValue: boolean
  item: MerchantPrepItem | null
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  saved: []
}>()

const loading = ref(false)
const saving = ref(false)
const rows = ref<RecipeRow[]>([blankRow()])

const dialogTitle = computed(() => (props.item ? `${props.item.title} · 配方` : '配方'))
const portions = computed(() => props.item?.totalPortions ?? 0)

function blankRow(): RecipeRow {
  return { name: '', quantityPerPortion: 0.1, unit: 'kg' }
}

function addRow() {
  rows.value.push(blankRow())
}

function removeRow(index: number) {
  if (rows.value.length > 1) {
    rows.value.splice(index, 1)
  }
}

watch(
  () => [props.modelValue, props.item?.spuId] as const,
  async ([visible, spuId]) => {
    if (!visible || !spuId) return
    rows.value = [blankRow()]
    loading.value = true
    try {
      const data = await fetchIngredients(spuId)
      if (data.length > 0) {
        rows.value = data.map((row) => ({
          name: row.name,
          quantityPerPortion: Number(row.quantityPerPortion),
          unit: row.unit,
        }))
      }
    } catch (error) {
      ElMessage.error(error instanceof Error ? error.message : '配方加载失败')
    } finally {
      loading.value = false
    }
  },
)

async function save() {
  if (!props.item) return
  const validRows = rows.value.filter((row) => row.name.trim())
  if (validRows.length === 0) {
    ElMessage.warning('至少填写一条原料，或使用「清空配方」')
    return
  }
  const invalid = validRows.find(
    (row) =>
      !row.unit.trim() ||
      !Number.isFinite(row.quantityPerPortion) ||
      row.quantityPerPortion <= 0,
  )
  if (invalid) {
    ElMessage.warning('请填写完整的原料名称、每份用量和单位')
    return
  }
  saving.value = true
  try {
    await saveIngredients(
      props.item.spuId,
      validRows.map((row) => ({
        name: row.name.trim(),
        quantityPerPortion: row.quantityPerPortion,
        unit: row.unit.trim(),
      })),
    )
    ElMessage.success('配方已保存')
    emit('update:modelValue', false)
    emit('saved')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '配方保存失败')
  } finally {
    saving.value = false
  }
}

async function clear() {
  if (!props.item) return
  try {
    await ElMessageBox.confirm(
      '清空后，该商品将不计入采购单，直到重新录入配方。',
      '清空配方',
      { type: 'warning', confirmButtonText: '清空', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  saving.value = true
  try {
    await saveIngredients(props.item.spuId, [])
    ElMessage.success('配方已清空')
    emit('update:modelValue', false)
    emit('saved')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '清空失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="dialogTitle"
    width="640px"
    class="recipe-dialog"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-loading="loading" class="recipe-body">
      <p class="recipe-hint">
        按每份用量录入；采购量 = 每份用量 × 当天合计
        <strong>{{ portions }}</strong> 份。
      </p>
      <div class="recipe-row recipe-head">
        <span>原料</span>
        <span>每份用量</span>
        <span>单位</span>
        <span></span>
      </div>
      <div class="recipe-rows">
        <div v-for="(row, index) in rows" :key="index" class="recipe-row">
          <el-input v-model="row.name" placeholder="如 鸡胸肉" maxlength="50" />
          <el-input-number
            v-model="row.quantityPerPortion"
            :min="0.001"
            :max="100000"
            :precision="3"
            :step="0.01"
            controls-position="right"
          />
          <el-select
            v-model="row.unit"
            allow-create
            filterable
            default-first-option
            placeholder="单位"
          >
            <el-option v-for="unit in UNITS" :key="unit" :label="unit" :value="unit" />
          </el-select>
          <el-button
            text
            :disabled="rows.length <= 1"
            aria-label="删除原料"
            @click="removeRow(index)"
          >
            <el-icon><Delete /></el-icon>
          </el-button>
        </div>
      </div>
      <el-button text class="add-row" @click="addRow">
        <el-icon><Plus /></el-icon>
        添加原料
      </el-button>
    </div>
    <template #footer>
      <div class="recipe-footer">
        <el-button text type="danger" :loading="saving" @click="clear">
          清空配方
        </el-button>
        <div>
          <el-button @click="emit('update:modelValue', false)">取消</el-button>
          <el-button type="primary" :loading="saving" @click="save">
            保存配方
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped>
.recipe-body {
  min-height: 80px;
}

.recipe-hint {
  margin: 0 0 14px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--muted);
}

.recipe-hint strong {
  color: var(--brand);
}

.recipe-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 150px 110px 36px;
  gap: 8px;
  align-items: center;
}

.recipe-head {
  margin-bottom: 6px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--muted);
}

.recipe-rows {
  display: grid;
  gap: 8px;
}

.recipe-row :deep(.el-input-number),
.recipe-row :deep(.el-select) {
  width: 100%;
}

.add-row {
  margin-top: 10px;
}

.recipe-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

@media (max-width: 640px) {
  .recipe-row {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    padding: 8px 0;
    border-bottom: 1px solid #f0ebdf;
  }

  .recipe-row:not(.recipe-head) :nth-child(3),
  .recipe-row:not(.recipe-head) :nth-child(4) {
    grid-column: span 1;
  }

  .recipe-head {
    display: none;
  }
}
</style>

<style>
.recipe-dialog.el-dialog {
  padding: 0;
  background: #fbf9f2;
  border: 1px solid var(--line);
  border-radius: 18px;
  box-shadow: 0 24px 64px rgba(31, 55, 47, 0.18);
}

.recipe-dialog .el-dialog__header {
  padding: 24px 28px 0;
  margin: 0;
}

.recipe-dialog .el-dialog__title {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--ink);
}

.recipe-dialog .el-dialog__headerbtn {
  top: 18px;
  right: 18px;
}

.recipe-dialog .el-dialog__body {
  padding: 18px 28px 6px;
}

.recipe-dialog .el-dialog__footer {
  padding: 14px 28px 22px;
}

.recipe-dialog .el-input__wrapper {
  background: #f5f2e8;
  box-shadow: 0 0 0 1px #e5dfd0 inset;
}

.recipe-dialog .el-input__wrapper.is-focus {
  background: #fffdf8;
  box-shadow: 0 0 0 1px var(--brand) inset, 0 0 0 4px rgba(31, 111, 92, 0.12);
}
</style>
