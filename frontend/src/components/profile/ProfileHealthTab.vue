<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { saveHealthProfile } from '../../api/health'
import type { HealthGoal, HealthProfile } from '../../types'
import { dietOptions, goalOptions } from '../../utils/food'
import { formatDateTime } from '../../utils/format'

const props = defineProps<{
  health: HealthProfile | null
}>()

const emit = defineEmits<{
  updated: [value: HealthProfile]
}>()

const allergenOptions = ['蛋', '甲壳类', '乳制品', '麸质', '坚果', '大豆']

const healthForm = reactive({
  heightCm: 170,
  weightKg: 60,
  goal: 'BALANCED' as HealthGoal,
  allergens: [] as string[],
  dietTags: [] as string[],
})
const savingHealth = ref(false)

function applyHealthProfile(data: HealthProfile | null) {
  if (data && data.configured && data.heightCm && data.weightKg && data.goal) {
    healthForm.heightCm = data.heightCm
    healthForm.weightKg = data.weightKg
    healthForm.goal = data.goal
    healthForm.allergens = [...data.allergens]
    healthForm.dietTags = [...data.dietTags]
    return
  }
  healthForm.heightCm = 170
  healthForm.weightKg = 60
  healthForm.goal = 'BALANCED'
  healthForm.allergens = []
  healthForm.dietTags = []
}

watch(
  () => props.health,
  (next) => {
    applyHealthProfile(next)
  },
  { immediate: true },
)

async function saveHealth() {
  const height = Number(healthForm.heightCm)
  const weight = Number(healthForm.weightKg)
  if (!height || height < 100 || height > 250) {
    ElMessage.warning('身高需在 100—250 cm 之间')
    return
  }
  if (!weight || weight < 30 || weight > 300) {
    ElMessage.warning('体重需在 30—300 kg 之间')
    return
  }
  savingHealth.value = true
  try {
    const updated = await saveHealthProfile({
      heightCm: Math.round(height),
      weightKg: Math.round(weight * 10) / 10,
      goal: healthForm.goal,
      allergens: healthForm.allergens,
      dietTags: healthForm.dietTags,
    })
    applyHealthProfile(updated)
    emit('updated', updated)
    ElMessage.success('健康档案已保存')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '健康档案保存失败')
  } finally {
    savingHealth.value = false
  }
}
</script>

<template>
  <section class="panel">
    <div class="panel-heading">
      <div>
        <p class="eyebrow">HEALTH PROFILE</p>
        <h2>健康档案</h2>
      </div>
      <el-tag :type="health?.configured ? 'success' : 'info'" effect="plain">
        {{ health?.configured ? '已建档' : '未建档' }}
      </el-tag>
    </div>
    <p class="health-intro">
      填写身高、体重和饮食偏好后，AI 营养师会按你的目标从当日菜单里挑餐，并自动避开你标注的过敏原。
    </p>

    <div class="health-layout">
      <el-form label-position="top" class="health-form">
        <div class="health-row">
          <el-form-item label="身高（cm）">
            <el-input-number
              v-model="healthForm.heightCm"
              :min="100"
              :max="250"
              :step="1"
              controls-position="right"
            />
          </el-form-item>
          <el-form-item label="体重（kg）">
            <el-input-number
              v-model="healthForm.weightKg"
              :min="30"
              :max="300"
              :step="0.5"
              :precision="1"
              controls-position="right"
            />
          </el-form-item>
        </div>
        <el-form-item label="健康目标">
          <el-radio-group v-model="healthForm.goal">
            <el-radio-button
              v-for="option in goalOptions"
              :key="option.value"
              :value="option.value"
            >
              {{ option.label }}
            </el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="过敏原（会严格避开）">
          <el-checkbox-group v-model="healthForm.allergens">
            <el-checkbox v-for="item in allergenOptions" :key="item" :value="item">
              {{ item }}
            </el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        <el-form-item label="饮食偏好（优先推荐）">
          <el-checkbox-group v-model="healthForm.dietTags">
            <el-checkbox v-for="option in dietOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        <el-button type="primary" :loading="savingHealth" @click="saveHealth">
          保存健康档案
        </el-button>
      </el-form>

      <aside class="health-summary">
        <template v-if="health?.configured">
          <div class="bmi-ring">
            <span>BMI</span>
            <strong>{{ health.bmi }}</strong>
            <small>{{ health.bmiLabel }}</small>
          </div>
          <dl>
            <div><dt>健康目标</dt><dd>{{ health.goalLabel }}</dd></div>
            <div><dt>每日热量估算</dt><dd>{{ health.dailyCalorieTarget }} kcal</dd></div>
            <div><dt>午餐参考热量</dt><dd>{{ health.mealCalorieTarget }} kcal</dd></div>
            <div><dt>每日蛋白质目标</dt><dd>{{ health.dailyProteinTargetGrams }} g</dd></div>
            <div><dt>午餐蛋白质参考</dt><dd>{{ health.mealProteinTargetGrams }} g</dd></div>
          </dl>
          <p v-if="health.updatedAt" class="health-updated">
            更新于 {{ formatDateTime(health.updatedAt) }}
          </p>
        </template>
        <el-empty
          v-else
          :image-size="70"
          description="保存后这里会显示你的 BMI 和热量目标"
        />
      </aside>
    </div>

    <p class="health-disclaimer">
      以上数据按身高、体重与目标估算，仅供日常膳食参考，不构成医疗建议；过敏原请以商家实际配料为准。
      健康数据仅用于个性化推荐，接入 AI 时档案摘要会发送给模型服务。
    </p>
  </section>
</template>

<style scoped>
.panel {
  padding: 26px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.eyebrow {
  margin: 0 0 9px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.panel-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}

.panel-heading h2 {
  margin: 0;
  font-size: 20px;
}

.health-intro {
  max-width: 720px;
  margin: 0 0 20px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--muted);
}

.health-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(260px, 0.75fr);
  gap: 24px;
  align-items: start;
}

.health-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.health-form :deep(.el-input-number) {
  width: 100%;
}

.health-form :deep(.el-checkbox-group) {
  display: flex;
  flex-wrap: wrap;
  gap: 2px 4px;
}

.health-summary {
  padding: 20px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 14px;
}

.bmi-ring {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 120px;
  height: 120px;
  margin: 0 auto 18px;
  background: #eef4f1;
  border: 1px dashed rgba(31, 85, 68, 0.35);
  border-radius: 50%;
}

.bmi-ring span {
  font-size: 10px;
  letter-spacing: 0.12em;
  color: var(--muted);
}

.bmi-ring strong {
  font-size: 30px;
  line-height: 1.1;
  color: var(--brand);
}

.bmi-ring small {
  font-size: 11px;
  color: var(--muted);
}

.health-summary dl {
  display: grid;
  gap: 0;
  margin: 0;
}

.health-summary dl div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 0;
  font-size: 12px;
  border-bottom: 1px solid rgba(227, 222, 209, 0.6);
}

.health-summary dl div:last-child {
  border-bottom: 0;
}

.health-summary dt {
  color: var(--muted);
}

.health-summary dd {
  margin: 0;
  font-weight: 600;
  color: var(--ink);
}

.health-updated {
  margin: 14px 0 0;
  font-size: 10px;
  text-align: center;
  color: #9a9587;
}

.health-disclaimer {
  margin: 20px 0 0;
  padding-top: 14px;
  font-size: 11px;
  line-height: 1.7;
  color: #9a9587;
  border-top: 1px solid var(--line);
}

@media (max-width: 900px) {
  .health-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 560px) {
  .health-row {
    grid-template-columns: 1fr;
  }
}
</style>
