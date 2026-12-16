<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus } from '@element-plus/icons-vue'
import { resetPurchase, savePurchase } from '../../api/prep'
import type { MerchantPrepSummary, PurchaseLine } from '../../types'
import { formatQuantity } from '../../utils/prep'

interface PurchaseRow {
  name: string
  quantity: number
  unit: string
}

const KEY_SEP = String.fromCharCode(0)
const UNITS = ['kg', 'g', 'L', 'ml', '个', '片', '张', '份', '盒']

const props = defineProps<{
  modelValue: boolean
  date: string
  lines: PurchaseLine[]
  note: string | null
  customized: boolean
  suggestedLines: PurchaseLine[]
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  saved: [summary: MerchantPrepSummary]
}>()

const saving = ref(false)
const rows = ref<PurchaseRow[]>([])
const purchaseNote = ref('')

const title = computed(() => (props.date ? `调整采购单 · ${props.date}` : '调整采购单'))

const suggestedMap = computed(() => {
  const map = new Map<string, number>()
  for (const line of props.suggestedLines) {
    map.set(`${line.name}${KEY_SEP}${line.unit}`, line.quantity)
  }
  return map
})

function blankRow(): PurchaseRow {
  return { name: '', quantity: 0.1, unit: 'kg' }
}

function suggestedText(row: Pick<PurchaseRow, 'name' | 'unit'>): string {
  const value = suggestedMap.value.get(`${row.name}${KEY_SEP}${row.unit}`)
  return value === undefined ? '自定义' : `建议 ${formatQuantity(value)}`
}

function addRow() {
  rows.value.push(blankRow())
}

function removeRow(index: number) {
  rows.value.splice(index, 1)
}

function clearRows() {
  rows.value = []
}

watch(
  () => props.modelValue,
  (visible) => {
    if (!visible) return
    rows.value =
      props.lines.length > 0
        ? props.lines.map((line) => ({
            name: line.name,
            quantity: Number(line.quantity),
            unit: line.unit,
          }))
        : [blankRow()]
    purchaseNote.value = props.note ?? ''
  },
)

async function save() {
  if (!props.date) return
  const validRows = rows.value.filter((row) => row.name.trim())
  if (validRows.length !== rows.value.length) {
    ElMessage.warning('请先补全或删除空白的原料行')
    return
  }
  if (validRows.length === 0) {
    try {
      await ElMessageBox.confirm(
        '保存空采购单后，这一天会显示为「商家已调整」。',
        '空采购单',
        { type: 'warning', confirmButtonText: '保存空采购单' },
      )
    } catch {
      return
    }
  }
  const invalid = validRows.find(
    (row) => !row.unit.trim() || !Number.isFinite(row.quantity) || row.quantity <= 0,
  )
  if (invalid) {
    ElMessage.warning('请填写完整的原料名称、采购用量和单位')
    return
  }
  saving.value = true
  try {
    const updated = await savePurchase(
      props.date,
      validRows.map((row) => ({
        name: row.name.trim(),
        quantity: row.quantity,
        unit: row.unit.trim(),
      })),
      purchaseNote.value.trim() || undefined,
    )
    emit('saved', updated)
    emit('update:modelValue', false)
    ElMessage.success('采购单已保存')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '采购单保存失败')
  } finally {
    saving.value = false
  }
}

async function reset() {
  if (!props.date) return
  try {
    await ElMessageBox.confirm(
      '恢复后，采购单将以系统建议为准，当前手动调整会丢失。',
      '恢复系统建议',
      { type: 'warning', confirmButtonText: '恢复建议' },
    )
  } catch {
    return
  }
  saving.value = true
  try {
    const updated = await resetPurchase(props.date)
    emit('saved', updated)
    emit('update:modelValue', false)
    ElMessage.success('已恢复系统建议')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '恢复失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="title"
    width="680px"
    class="purchase-dialog"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="recipe-body">
      <p class="recipe-hint">
        系统建议仅供参考。你可以改量、增删原料；打印和导出使用你保存的版本。
      </p>
      <label class="note-field">
        <span class="field-label">采购备注（选填）</span>
        <el-input
          v-model="purchaseNote"
          maxlength="200"
          placeholder="例如：周五加 10% 安全库存"
        />
      </label>
      <div class="purchase-head">
        <span>原料</span>
        <span>采购用量</span>
        <span>单位</span>
        <span>系统建议</span>
        <span></span>
      </div>
      <div class="recipe-rows">
        <div v-for="(row, index) in rows" :key="index" class="purchase-row">
          <el-input v-model="row.name" placeholder="如 鸡胸肉" maxlength="50" />
          <el-input-number
            v-model="row.quantity"
            :min="0.001"
            :max="1000000"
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
          <span class="suggestion-cell">{{ suggestedText(row) }}</span>
          <el-button text aria-label="删除原料" @click="removeRow(index)">
            <el-icon><Delete /></el-icon>
          </el-button>
        </div>
      </div>
      <p v-if="rows.length === 0" class="empty-rows">
        当前为空。保存后会生成一张 0 项的采购单；也可以点下面继续添加。
      </p>
      <el-button text class="add-row" @click="addRow">
        <el-icon><Plus /></el-icon>
        添加原料
      </el-button>
      <el-button
        v-if="rows.length > 0"
        text
        class="clear-rows"
        @click="clearRows"
      >
        清空全部
      </el-button>
    </div>
    <template #footer>
      <div class="recipe-footer">
        <el-button
          v-if="customized"
          text
          type="danger"
          :loading="saving"
          @click="reset"
        >
          恢复系统建议
        </el-button>
        <span v-else></span>
        <div>
          <el-button @click="emit('update:modelValue', false)">取消</el-button>
          <el-button type="primary" :loading="saving" @click="save">
            保存采购单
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

.note-field {
  display: grid;
  gap: 6px;
  margin-bottom: 14px;
}

.field-label {
  font-size: 12px;
  color: var(--muted);
}

.purchase-head,
.purchase-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 140px 90px 108px 32px;
  gap: 8px;
  align-items: center;
}

.purchase-head {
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

.purchase-row :deep(.el-input-number),
.purchase-row :deep(.el-select) {
  width: 100%;
}

.suggestion-cell {
  font-size: 11px;
  color: #8a968f;
  white-space: nowrap;
}

.empty-rows {
  margin: 10px 0 0;
  font-size: 12px;
  color: #8a968f;
}

.add-row {
  margin-top: 10px;
}

.clear-rows {
  margin-top: 10px;
  margin-left: 4px;
  color: #a44934;
}

.recipe-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

@media (max-width: 640px) {
  .purchase-head {
    display: none;
  }

  .purchase-row {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    padding: 8px 0;
    border-bottom: 1px solid #f0ebdf;
  }

  .purchase-row > :first-child {
    grid-column: 1 / -1;
  }

  .purchase-row .suggestion-cell {
    justify-self: end;
    align-self: center;
  }

  .note-field {
    margin-bottom: 12px;
  }
}
</style>

<style>
.purchase-dialog.el-dialog {
  padding: 0;
  background: #fbf9f2;
  border: 1px solid var(--line);
  border-radius: 18px;
  box-shadow: 0 24px 64px rgba(31, 55, 47, 0.18);
}

.purchase-dialog .el-dialog__header {
  padding: 24px 28px 0;
  margin: 0;
}

.purchase-dialog .el-dialog__title {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--ink);
}

.purchase-dialog .el-dialog__headerbtn {
  top: 18px;
  right: 18px;
}

.purchase-dialog .el-dialog__body {
  padding: 18px 28px 6px;
}

.purchase-dialog .el-dialog__footer {
  padding: 14px 28px 22px;
}

.purchase-dialog .el-input__wrapper {
  background: #f5f2e8;
  box-shadow: 0 0 0 1px #e5dfd0 inset;
}

.purchase-dialog .el-input__wrapper.is-focus {
  background: #fffdf8;
  box-shadow: 0 0 0 1px var(--brand) inset, 0 0 0 4px rgba(31, 111, 92, 0.12);
}
</style>
