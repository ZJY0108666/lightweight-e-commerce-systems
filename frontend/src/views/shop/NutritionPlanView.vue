<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, CircleCheck, Sunny } from '@element-plus/icons-vue'
import { fetchNutritionPlan, subscribeNutritionPlan } from '../../api/nutrition'
import type {
  HealthGoal,
  NutritionPlan,
  NutritionPlanDay,
  NutritionPlanDish,
} from '../../types'
import { dietLabels, goalLabels, goalOptions } from '../../utils/food'
import { formatPrice } from '../../utils/format'
import { defaultSelectedDates, planTotalCents } from '../../utils/nutritionPlan'
import { shopPath } from '../../utils/shopRoute'
import { weekdayLabels } from '../../utils/weekday'

const route = useRoute()
const router = useRouter()
const shopId = computed(() => String(route.params.shopId ?? ''))
const shopHome = computed(() => shopPath(shopId.value))

const plan = ref<NutritionPlan | null>(null)
const days = ref<NutritionPlanDay[]>([])
const selectedDates = ref<string[]>([])
const loading = ref(false)
const subscribing = ref(false)
const swapVisible = ref(false)
const swapDay = ref<NutritionPlanDay | null>(null)
const form = reactive({
  pickupSlot: '12:00-12:30',
  quantity: 1,
})

const pickupSlots = ['11:30-12:00', '12:00-12:30', '12:30-13:00']
const goalNotes: Record<HealthGoal, string> = {
  FAT_LOSS: '低卡高蛋白',
  MUSCLE_GAIN: '蛋白优先',
  SUGAR_CONTROL: '低碳水',
  BALANCED: '营养平衡',
}

const selectedSet = computed(() => new Set(selectedDates.value))
const selectedDays = computed(() => days.value.filter(
  (day) => selectedSet.value.has(day.date) && day.selected,
))
const totalCents = computed(() => planTotalCents(days.value, selectedDates.value, form.quantity))
const swapOptions = computed<NutritionPlanDish[]>(() => {
  const day = swapDay.value
  if (!day) return []
  const seen = new Set<number>()
  return [...(day.selected ? [day.selected] : []), ...day.alternatives]
    .filter((dish) => {
      if (seen.has(dish.spuId)) return false
      seen.add(dish.spuId)
      return true
    })
})

async function load(goal?: HealthGoal) {
  if (!shopId.value) return
  loading.value = true
  try {
    const data = await fetchNutritionPlan(shopId.value, goal)
    plan.value = data
    days.value = data.days.map((day) => ({
      ...day,
      selected: day.selected ? { ...day.selected } : null,
      alternatives: day.alternatives.map((dish) => ({ ...dish })),
    }))
    selectedDates.value = defaultSelectedDates(days.value)
  } catch (error) {
    plan.value = null
    days.value = []
    selectedDates.value = []
    ElMessage.error(error instanceof Error ? error.message : '营养计划加载失败')
  } finally {
    loading.value = false
  }
}

function selectGoal(goal: HealthGoal) {
  if (loading.value || plan.value?.goal === goal) return
  load(goal)
}

function isSelected(day: NutritionPlanDay): boolean {
  return selectedSet.value.has(day.date)
}

function toggleDay(day: NutritionPlanDay) {
  if (!day.selected) return
  const index = selectedDates.value.indexOf(day.date)
  if (index >= 0) {
    selectedDates.value.splice(index, 1)
  } else {
    selectedDates.value.push(day.date)
  }
}

function weekdayText(code: string): string {
  return weekdayLabels([code])
}

function dateText(date: string): string {
  const value = new Date(`${date}T00:00:00`)
  if (Number.isNaN(value.getTime())) return date
  return `${value.getMonth() + 1}月${value.getDate()}日`
}

function openSwap(day: NutritionPlanDay) {
  swapDay.value = day
  swapVisible.value = true
}

function chooseDish(dish: NutritionPlanDish) {
  const day = swapDay.value
  if (!day || day.selected?.spuId === dish.spuId) {
    swapVisible.value = false
    return
  }
  const previous = day.selected
  day.selected = dish
  const rest = day.alternatives.filter((item) => item.spuId !== dish.spuId)
  const next = previous ? [previous, ...rest] : rest
  const seen = new Set<number>()
  day.alternatives = next
    .filter((item) => {
      if (seen.has(item.spuId)) return false
      seen.add(item.spuId)
      return true
    })
    .slice(0, 4)
  swapVisible.value = false
}

function scrollToCart() {
  document.getElementById('plan-cart')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

async function subscribe() {
  if (!plan.value) return
  const picks = selectedDays.value
  if (!picks.length) {
    ElMessage.warning('请至少选择一个取餐日')
    return
  }
  subscribing.value = true
  try {
    const result = await subscribeNutritionPlan({
      shopId: plan.value.shopId,
      pickupSlot: form.pickupSlot,
      quantity: form.quantity,
      days: picks.map((day) => ({
        date: day.date,
        spuId: day.selected!.spuId,
      })),
    })
    ElMessage.success(result.summary)
    await router.push({ name: 'shop-profile', query: { tab: 'subscriptions' } })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '订阅失败，请稍后重试')
  } finally {
    subscribing.value = false
  }
}

onMounted(() => load())
</script>

<template>
  <div class="plan-page" v-loading="loading">
    <nav class="plan-breadcrumb">
      <RouterLink :to="shopHome">← 返回店铺</RouterLink>
      <span>营养订阅</span>
    </nav>

    <header class="plan-hero">
      <div class="plan-hero-copy">
        <p class="eyebrow">NUTRITION SUBSCRIPTION</p>
        <h1>按目标，订一周午餐</h1>
        <p class="plan-lede">
          按你的健康档案、过敏原和饮食偏好，从
          {{ plan?.shopName ?? '店铺' }} 的菜单里排好未来 7 天；选中的天一键订阅，到店自提。
        </p>
      </div>
      <div class="goal-switch" role="group" aria-label="营养目标">
        <button
          v-for="option in goalOptions"
          :key="option.value"
          type="button"
          class="goal-chip"
          :class="{ active: plan?.goal === option.value }"
          :disabled="loading"
          @click="selectGoal(option.value as HealthGoal)"
        >
          <strong>{{ option.label }}</strong>
          <span>{{ goalNotes[option.value as HealthGoal] }}</span>
        </button>
      </div>
    </header>

    <template v-if="plan">
      <section class="profile-strip" :class="{ 'not-configured': !plan.profileConfigured }">
        <template v-if="plan.profileConfigured">
          <div class="profile-fact">
            <span>本次目标</span>
            <strong>{{ plan.goalLabel }}</strong>
          </div>
          <div class="profile-fact">
            <span>午餐参考</span>
            <strong>{{ plan.mealCalorieTarget }} kcal</strong>
          </div>
          <div class="profile-fact">
            <span>蛋白质</span>
            <strong>{{ plan.mealProteinTargetGrams }} g</strong>
          </div>
          <div class="profile-fact">
            <span>碳水</span>
            <strong>{{ plan.mealCarbsTargetGrams }} g</strong>
          </div>
          <div class="profile-filter">
            <span v-if="plan.allergens.length">已避开 {{ plan.allergens.join('、') }}</span>
            <span v-else>未设置过敏原</span>
            <span v-if="plan.dietTags.length">
              · 偏好 {{ dietLabels(plan.dietTags.join(',')).join('、') }}
            </span>
          </div>
        </template>
        <template v-else>
          <div>
            <strong>还没填写健康档案</strong>
            <p>
              当前按通用午餐 {{ plan.mealCalorieTarget }} kcal /
              {{ plan.mealProteinTargetGrams }}g 蛋白估算；填写身高体重和过敏原后会更贴合你。
            </p>
          </div>
          <RouterLink to="/shop/profile?tab=health" class="profile-link">
            完善健康档案
            <el-icon><ArrowRight /></el-icon>
          </RouterLink>
        </template>
      </section>

      <div class="plan-layout">
        <section class="days">
          <article
            v-for="day in days"
            :key="day.date"
            class="day-card"
            :class="{ selected: isSelected(day), empty: !day.selected }"
          >
            <header class="day-head">
              <div class="day-date">
                <strong>{{ weekdayText(day.weekday) }}</strong>
                <span>{{ dateText(day.date) }}</span>
              </div>
              <span class="day-menu" :class="{ fallback: !day.menuPublished }">
                {{ day.menuPublished ? '当日菜单' : '在售推荐' }}
              </span>
            </header>

            <template v-if="day.selected">
              <div class="dish-image">
                <img :src="day.selected.mainImage" :alt="day.selected.title" />
              </div>
              <div class="dish-body">
                <h3>{{ day.selected.title }}</h3>
                <p class="dish-sub">{{ day.selected.subtitle }}</p>
                <div class="macros">
                  <span><strong>{{ day.selected.calories }}</strong> kcal</span>
                  <span><strong>{{ day.selected.proteinGrams }}</strong> g 蛋白</span>
                  <span><strong>{{ day.selected.carbsGrams }}</strong> g 碳水</span>
                </div>
                <div class="dish-tags">
                  <span
                    v-for="label in dietLabels(day.selected.dietTags)"
                    :key="label"
                    class="tag"
                  >
                    {{ label }}
                  </span>
                  <span
                    v-for="label in goalLabels(day.selected.goalTags)"
                    :key="label"
                    class="tag goal"
                  >
                    {{ label }}
                  </span>
                </div>
                <p class="dish-reason">{{ day.selected.reason }}</p>
                <p v-if="day.note" class="day-note">{{ day.note }}</p>
              </div>
              <footer class="day-actions">
                <button type="button" class="swap-button" @click="openSwap(day)">换一道</button>
                <button
                  type="button"
                  class="day-toggle"
                  :class="{ active: isSelected(day) }"
                  @click="toggleDay(day)"
                >
                  {{ isSelected(day) ? '已选这天' : '订这天' }}
                </button>
              </footer>
            </template>

            <div v-else class="day-empty">
              <el-icon :size="24"><Sunny /></el-icon>
              <strong>这天暂无可推荐菜品</strong>
              <p>{{ day.note || '商家还没有适合的菜品，换一天或稍后再试。' }}</p>
            </div>
          </article>
        </section>

        <aside id="plan-cart" class="plan-cart">
          <div class="cart-head">
            <p class="eyebrow">YOUR WEEK</p>
            <h2>本周订阅</h2>
            <span>{{ selectedDays.length }} 天已选</span>
          </div>

          <ul v-if="selectedDays.length" class="cart-days">
            <li v-for="day in selectedDays" :key="day.date">
              <span>{{ weekdayText(day.weekday) }} · {{ day.selected?.title }}</span>
              <strong>{{ formatPrice(day.selected?.priceCents ?? 0) }}</strong>
            </li>
          </ul>
          <p v-else class="cart-empty">从左边点「订这天」，选几天的午餐。</p>

          <div class="cart-config">
            <label>
              <span>自提时段</span>
              <el-select v-model="form.pickupSlot" size="small">
                <el-option v-for="slot in pickupSlots" :key="slot" :label="slot" :value="slot" />
              </el-select>
            </label>
            <label>
              <span>每餐份数</span>
              <el-input-number
                v-model="form.quantity"
                :min="1"
                :max="10"
                size="small"
                controls-position="right"
              />
            </label>
          </div>

          <div class="cart-total">
            <span>每周预估</span>
            <strong>{{ formatPrice(totalCents) }}</strong>
            <small>共 {{ selectedDays.length * form.quantity }} 份 · 线下结算</small>
          </div>

          <el-button
            type="primary"
            size="large"
            class="subscribe-button"
            :loading="subscribing"
            :disabled="selectedDays.length === 0"
            @click="subscribe"
          >
            订阅这 {{ selectedDays.length || '' }} 天
            <el-icon><ArrowRight /></el-icon>
          </el-button>
          <p class="cart-note">
            按所选星期每周重复，可随时暂停或取消；到店自提，线下结算。
          </p>
        </aside>
      </div>

      <p class="plan-note">{{ plan.note }}</p>
      <p class="plan-disclaimer">
        以上为系统按营养目标生成的建议，仅供日常膳食参考，不构成医疗建议；过敏原请以商家实际配料为准。
      </p>

      <div class="mobile-plan-bar">
        <div>
          <span>已选 {{ selectedDays.length }} 天 · {{ selectedDays.length * form.quantity }} 份</span>
          <strong>{{ formatPrice(totalCents) }}</strong>
        </div>
        <el-button
          type="primary"
          :disabled="selectedDays.length === 0"
          @click="scrollToCart"
        >
          去订阅
        </el-button>
      </div>
    </template>

    <div v-else-if="!loading" class="plan-error">
      <p>营养计划暂时加载不出来。</p>
      <el-button @click="load()">重新加载</el-button>
    </div>

    <el-dialog v-model="swapVisible" title="换一道" width="560px" class="swap-dialog">
      <p class="swap-hint">
        {{ swapDay ? `${weekdayText(swapDay.weekday)} · 选一道更合口味的` : '' }}
      </p>
      <div class="swap-list">
        <button
          v-for="dish in swapOptions"
          :key="dish.spuId"
          type="button"
          class="swap-option"
          :class="{ active: swapDay?.selected?.spuId === dish.spuId }"
          @click="chooseDish(dish)"
        >
          <img :src="dish.mainImage" :alt="dish.title" />
          <div>
            <strong>{{ dish.title }}</strong>
            <span>{{ dish.calories }} kcal · {{ dish.proteinGrams }}g 蛋白 · {{ dish.carbsGrams }}g 碳水</span>
            <small>{{ dish.reason }}</small>
          </div>
          <el-icon v-if="swapDay?.selected?.spuId === dish.spuId"><CircleCheck /></el-icon>
        </button>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.plan-page {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.plan-breadcrumb {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: var(--muted);
}

.plan-breadcrumb a:hover {
  color: var(--brand);
}

.plan-breadcrumb span::before {
  content: '/';
  margin-right: 10px;
  color: #c6c0b2;
}

.plan-hero {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 28px;
  flex-wrap: wrap;
}

.plan-hero-copy {
  max-width: 620px;
}

.eyebrow {
  margin: 0 0 10px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--accent);
}

.plan-hero h1 {
  margin: 0;
  font-size: clamp(34px, 4.5vw, 54px);
  line-height: 1.1;
  letter-spacing: -0.035em;
}

.plan-lede {
  max-width: 580px;
  margin: 16px 0 0;
  font-size: 14px;
  line-height: 1.9;
  color: var(--muted);
}

.goal-switch {
  display: grid;
  grid-template-columns: repeat(4, minmax(100px, 1fr));
  gap: 8px;
}

.goal-chip {
  min-width: 104px;
  padding: 10px 13px;
  font: inherit;
  text-align: left;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid var(--line);
  border-radius: 12px;
  cursor: pointer;
  transition: background 0.18s ease, border-color 0.18s ease, transform 0.18s ease;
}

.goal-chip:hover {
  border-color: #b9cfc6;
  transform: translateY(-1px);
}

.goal-chip strong {
  display: block;
  font-size: 14px;
  color: var(--ink);
}

.goal-chip span {
  display: block;
  margin-top: 2px;
  font-size: 10px;
  color: var(--muted);
}

.goal-chip.active {
  color: #f6f1e6;
  background: linear-gradient(150deg, #1b5748, #144537);
  border-color: #144537;
}

.goal-chip.active strong {
  color: #f6f1e6;
}

.goal-chip.active span {
  color: rgba(246, 241, 230, 0.7);
}

.profile-strip {
  display: flex;
  align-items: center;
  gap: 24px;
  flex-wrap: wrap;
  padding: 14px 18px;
  background: #fbf9f2;
  border: 1px solid var(--line);
  border-radius: 14px;
}

.profile-fact {
  display: grid;
  gap: 2px;
  min-width: 82px;
}

.profile-fact span {
  font-size: 10px;
  color: var(--muted);
  letter-spacing: 0.04em;
}

.profile-fact strong {
  font-family: var(--mono);
  font-size: 15px;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
}

.profile-filter {
  margin-left: auto;
  font-size: 11px;
  color: #7d8a83;
}

.profile-strip.not-configured {
  justify-content: space-between;
  background: #fdf7ea;
  border-color: #efd9a7;
}

.profile-strip.not-configured strong {
  font-size: 13px;
  color: #7a5a24;
}

.profile-strip.not-configured p {
  margin: 4px 0 0;
  font-size: 11px;
  line-height: 1.7;
  color: #8f7445;
}

.profile-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  color: #96631c;
}

.plan-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 310px;
  gap: 18px;
  align-items: start;
}

.days {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 14px;
}

.day-card {
  display: flex;
  flex-direction: column;
  padding: 14px;
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid var(--line);
  border-radius: 18px;
  transition: border-color 0.18s ease, box-shadow 0.18s ease, transform 0.18s ease;
}

.day-card.selected {
  border-color: #8fb9ab;
  box-shadow: 0 0 0 1px rgba(31, 111, 92, 0.18) inset;
}

.day-card.empty {
  opacity: 0.78;
}

.day-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.day-date {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.day-date strong {
  font-size: 15px;
  letter-spacing: 0.02em;
}

.day-date span {
  font-size: 11px;
  color: var(--muted);
}

.day-menu {
  padding: 2px 8px;
  font-size: 10px;
  color: var(--brand);
  background: #eef6f2;
  border: 1px solid #cfe2dc;
  border-radius: 999px;
}

.day-menu.fallback {
  color: #96631c;
  background: #fdf6e7;
  border-color: #efd9a7;
}

.dish-image {
  margin: 11px 0 0;
  overflow: hidden;
  background: #efe9db;
  border-radius: 12px;
  aspect-ratio: 4 / 3;
}

.dish-image img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.3s ease;
}

.day-card:hover .dish-image img {
  transform: scale(1.02);
}

.dish-body h3 {
  margin: 11px 0 0;
  font-size: 16px;
  letter-spacing: -0.01em;
}

.dish-sub {
  margin: 3px 0 0;
  font-size: 11px;
  color: var(--muted);
}

.macros {
  display: flex;
  gap: 6px;
  margin-top: 10px;
  padding: 8px 10px;
  background: #f6f3ea;
  border-radius: 10px;
}

.macros span {
  flex: 1;
  font-size: 10px;
  color: var(--muted);
  white-space: nowrap;
}

.macros strong {
  font-family: var(--mono);
  font-size: 13px;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
}

.dish-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 9px;
}

.tag {
  padding: 2px 7px;
  font-size: 10px;
  color: #4d6158;
  background: #eef3ec;
  border-radius: 999px;
}

.tag.goal {
  color: #96631c;
  background: #fdf6e7;
}

.dish-reason {
  margin: 8px 0 0;
  font-size: 11px;
  line-height: 1.6;
  color: var(--brand);
}

.day-note {
  margin: 6px 0 0;
  font-size: 10px;
  line-height: 1.6;
  color: #8a968f;
}

.day-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding-top: 12px;
}

.swap-button {
  padding: 0;
  font: inherit;
  font-size: 12px;
  font-weight: 600;
  color: var(--brand);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.swap-button:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.day-toggle {
  padding: 7px 13px;
  font: inherit;
  font-size: 12px;
  font-weight: 600;
  color: var(--brand);
  background: #eef6f2;
  border: 1px solid #cfe2dc;
  border-radius: 999px;
  cursor: pointer;
  transition: background 0.18s ease, color 0.18s ease, transform 0.18s ease;
}

.day-toggle:hover {
  transform: translateY(-1px);
}

.day-toggle.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.day-empty {
  display: grid;
  justify-items: center;
  gap: 6px;
  margin-top: 16px;
  padding: 26px 10px;
  text-align: center;
  color: var(--muted);
}

.day-empty .el-icon {
  color: #b3aa96;
}

.day-empty strong {
  font-size: 13px;
  color: var(--ink);
}

.day-empty p {
  margin: 0;
  font-size: 10px;
  line-height: 1.6;
}

.plan-cart {
  position: sticky;
  top: 92px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 18px;
  background: #fffdf8;
  border: 1px solid var(--line);
  border-radius: 18px;
  box-shadow: 0 16px 40px rgba(31, 55, 47, 0.06);
}

.cart-head h2 {
  margin: 0;
  font-size: 22px;
  letter-spacing: -0.02em;
}

.cart-head span {
  display: block;
  margin-top: 4px;
  font-size: 11px;
  color: var(--muted);
}

.cart-days {
  display: grid;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.cart-days li {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  padding: 7px 0;
  font-size: 11px;
  border-bottom: 1px solid #f0ebdf;
}

.cart-days li span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--muted);
}

.cart-days strong {
  font-family: var(--mono);
  font-weight: 600;
  color: var(--ink);
  white-space: nowrap;
}

.cart-empty {
  margin: 0;
  padding: 8px 0;
  font-size: 11px;
  line-height: 1.7;
  color: var(--muted);
}

.cart-config {
  display: grid;
  gap: 9px;
}

.cart-config label {
  display: grid;
  gap: 4px;
}

.cart-config span {
  font-size: 10px;
  color: var(--muted);
}

.cart-config :deep(.el-select),
.cart-config :deep(.el-input-number) {
  width: 100%;
}

.cart-total {
  display: grid;
  gap: 2px;
  padding-top: 10px;
  border-top: 1px solid #f0ebdf;
}

.cart-total span {
  font-size: 10px;
  color: var(--muted);
}

.cart-total strong {
  font-family: var(--mono);
  font-size: 26px;
  color: var(--brand);
  font-variant-numeric: tabular-nums;
}

.cart-total small {
  font-size: 10px;
  color: #8a968f;
}

.subscribe-button {
  width: 100%;
  height: 46px;
  border-radius: 12px;
  font-weight: 600;
}

.subscribe-button:disabled {
  opacity: 0.5;
}

.cart-note {
  margin: 0;
  font-size: 10px;
  line-height: 1.7;
  color: #8a968f;
}

.plan-note {
  margin: 0;
  padding: 0 2px;
  font-size: 11px;
  line-height: 1.8;
  color: #8a968f;
}

.plan-disclaimer {
  margin: -12px 0 0;
  padding: 0 2px;
  font-size: 10px;
  line-height: 1.7;
  color: #b3aa96;
}

.mobile-plan-bar {
  display: none;
}

.plan-error {
  padding: 60px 20px;
  text-align: center;
  color: var(--muted);
}

.swap-hint {
  margin: 0 0 12px;
  font-size: 12px;
  color: var(--muted);
}

.swap-list {
  display: grid;
  gap: 8px;
}

.swap-option {
  display: grid;
  grid-template-columns: 62px minmax(0, 1fr) 20px;
  gap: 12px;
  align-items: center;
  width: 100%;
  padding: 9px;
  font: inherit;
  text-align: left;
  background: #fffdf8;
  border: 1px solid var(--line);
  border-radius: 12px;
  cursor: pointer;
  transition: border-color 0.18s ease, background 0.18s ease;
}

.swap-option:hover {
  background: #f8f5ec;
}

.swap-option.active {
  border-color: var(--brand);
  box-shadow: 0 0 0 1px rgba(31, 111, 92, 0.18) inset;
}

.swap-option img {
  width: 62px;
  height: 62px;
  object-fit: cover;
  border-radius: 10px;
  background: #efe9db;
}

.swap-option strong {
  display: block;
  font-size: 13px;
}

.swap-option span {
  display: block;
  margin-top: 3px;
  font-size: 10px;
  color: var(--muted);
}

.swap-option small {
  display: block;
  margin-top: 3px;
  font-size: 10px;
  color: var(--brand);
}

.swap-option .el-icon {
  color: var(--brand);
}

@media (max-width: 1080px) {
  .plan-layout {
    grid-template-columns: minmax(0, 1fr);
  }

  .plan-cart {
    position: static;
  }
}

@media (max-width: 760px) {
  .plan-page {
    padding-bottom: 76px;
  }

  .goal-switch {
    width: 100%;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .days {
    grid-template-columns: minmax(0, 1fr);
  }

  .profile-filter {
    width: 100%;
    margin-left: 0;
  }

  .mobile-plan-bar {
    position: fixed;
    right: 0;
    bottom: 0;
    left: 0;
    z-index: 35;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 10px 16px calc(10px + env(safe-area-inset-bottom));
    background: rgba(251, 250, 246, 0.97);
    border-top: 1px solid var(--line);
    box-shadow: 0 -8px 24px rgba(31, 55, 47, 0.08);
    backdrop-filter: blur(12px);
  }

  .mobile-plan-bar div {
    display: grid;
    gap: 1px;
  }

  .mobile-plan-bar span {
    font-size: 10px;
    color: var(--muted);
  }

  .mobile-plan-bar strong {
    font-family: var(--mono);
    font-size: 18px;
    color: var(--brand);
    font-variant-numeric: tabular-nums;
  }
}

@media (max-width: 560px) {
  .plan-hero h1 {
    font-size: 32px;
  }

  .plan-page {
    gap: 18px;
  }

  .profile-strip {
    align-items: flex-start;
    flex-direction: column;
    gap: 12px;
  }
}
</style>

<style>
.swap-dialog.el-dialog {
  padding: 0;
  background: #fbf9f2;
  border: 1px solid var(--line);
  border-radius: 18px;
  box-shadow: 0 24px 64px rgba(31, 55, 47, 0.18);
}

.swap-dialog .el-dialog__header {
  padding: 22px 26px 0;
  margin: 0;
}

.swap-dialog .el-dialog__title {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--ink);
}

.swap-dialog .el-dialog__headerbtn {
  top: 17px;
  right: 17px;
}

.swap-dialog .el-dialog__body {
  padding: 16px 26px 24px;
}
</style>
