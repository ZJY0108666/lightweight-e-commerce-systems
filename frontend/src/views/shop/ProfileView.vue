<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, ChatDotRound, Food, Location, Plus, Star, User } from '@element-plus/icons-vue'
import AddressDialog from '../../components/AddressDialog.vue'
import MessagePanel from '../../components/MessagePanel.vue'
import ProductCard from '../../components/ProductCard.vue'
import ReviewImages from '../../components/ReviewImages.vue'
import { deleteAddress as removeAddressApi, fetchAddresses, setDefaultAddress } from '../../api/address'
import { fetchFavorites, removeFavorite } from '../../api/favorite'
import { fetchHealthProfile, saveHealthProfile } from '../../api/health'
import { fetchMyPickups } from '../../api/pickup'
import { changePassword, fetchProfile, updateProfile } from '../../api/profile'
import { fetchMyReviews } from '../../api/review'
import {
  cancelSubscription,
  fetchMySubscriptions,
  pauseSubscription,
  resumeSubscription,
} from '../../api/subscription'
import { useAuthStore } from '../../stores/auth'
import type {
  Address,
  HealthGoal,
  HealthProfile,
  Pickup,
  ProductSummary,
  Profile,
  Review,
  Subscription,
} from '../../types'
import { dietOptions, goalOptions } from '../../utils/food'
import { formatDateTime, formatPrice } from '../../utils/format'
import { passwordError } from '../../utils/password'
import { shopProductPath } from '../../utils/shopRoute'
import { weekdayLabels } from '../../utils/weekday'

type TabKey = 'profile' | 'health' | 'addresses' | 'favorites' | 'messages' | 'reviews' | 'subscriptions'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const tabKeys: TabKey[] = [
  'profile',
  'health',
  'addresses',
  'favorites',
  'messages',
  'reviews',
  'subscriptions',
]
const activeTab = ref<TabKey>(
  tabKeys.includes(route.query.tab as TabKey) ? (route.query.tab as TabKey) : 'profile',
)
const loading = ref(false)

watch(
  () => route.query.tab,
  (tab) => {
    if (!tab) {
      activeTab.value = 'profile'
      return
    }
    if (tabKeys.includes(tab as TabKey)) {
      activeTab.value = tab as TabKey
      if (tab === 'favorites') {
        reloadFavorites()
      }
      if (tab === 'reviews') {
        myReviewsPage.value = 1
        loadMyReviews()
      }
      if (tab === 'subscriptions') {
        loadSubscriptions()
        loadPickups()
      }
    }
  },
)

const profile = ref<Profile | null>(null)
const profileForm = reactive({ nickname: '' })
const savingProfile = ref(false)

const allergenOptions = ['蛋', '甲壳类', '乳制品', '麸质', '坚果', '大豆']
const health = ref<HealthProfile | null>(null)
const healthForm = reactive({
  heightCm: 170,
  weightKg: 60,
  goal: 'BALANCED' as HealthGoal,
  allergens: [] as string[],
  dietTags: [] as string[],
})
const savingHealth = ref(false)

const passwordDialogVisible = ref(false)
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const changingPassword = ref(false)

const addresses = ref<Address[]>([])
const addressDialogVisible = ref(false)
const editingAddress = ref<Address | null>(null)

const favorites = ref<ProductSummary[]>([])
const favoritesLoading = ref(false)

const myReviews = ref<Review[]>([])
const myReviewsTotal = ref(0)
const myReviewsPage = ref(1)
const myReviewsLoading = ref(false)
const REVIEW_PAGE_SIZE = 5

const subscriptions = ref<Subscription[]>([])
const subscriptionsLoading = ref(false)

const pickupDate = ref(isoDate(new Date()))
const pickups = ref<Pickup[]>([])
const pickupsLoading = ref(false)

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function disabledPickupDate(time: Date): boolean {
  const start = new Date()
  start.setHours(0, 0, 0, 0)
  const end = new Date(start)
  end.setDate(end.getDate() + 7)
  return time < start || time > end
}

function updatePickupDate(offset: number) {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  pickupDate.value = isoDate(date)
}

onMounted(async () => {
  await load()
  if (activeTab.value === 'reviews') {
    loadMyReviews()
  }
  if (activeTab.value === 'subscriptions') {
    loadSubscriptions()
    loadPickups()
  }
})

async function load() {
  loading.value = true
  try {
    const [profileData, addressList, favoriteList, healthData] = await Promise.all([
      fetchProfile(),
      fetchAddresses(),
      fetchFavorites(),
      fetchHealthProfile(),
    ])
    profile.value = profileData
    profileForm.nickname = profileData.nickname
    addresses.value = addressList
    favorites.value = favoriteList
    applyHealthProfile(healthData)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '个人中心加载失败')
  } finally {
    loading.value = false
  }
}

function applyHealthProfile(data: HealthProfile) {
  health.value = data
  if (data.configured && data.heightCm && data.weightKg && data.goal) {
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
    ElMessage.success('健康档案已保存')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '健康档案保存失败')
  } finally {
    savingHealth.value = false
  }
}

async function saveProfile() {
  const nickname = profileForm.nickname.trim()
  if (!nickname) {
    ElMessage.warning('昵称不能为空')
    return
  }
  savingProfile.value = true
  try {
    const updated = await updateProfile(nickname)
    profile.value = updated
    auth.syncNickname(updated.nickname)
    ElMessage.success('昵称已更新')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    savingProfile.value = false
  }
}

function openPasswordDialog() {
  passwordForm.oldPassword = ''
  passwordForm.newPassword = ''
  passwordForm.confirm = ''
  passwordDialogVisible.value = true
}

async function submitPassword() {
  if (!passwordForm.oldPassword || !passwordForm.newPassword) {
    ElMessage.warning('请填写旧密码和新密码')
    return
  }
  const pwdError = passwordError(passwordForm.newPassword)
  if (pwdError) {
    ElMessage.warning(pwdError)
    return
  }
  if (passwordForm.newPassword !== passwordForm.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  changingPassword.value = true
  try {
    await changePassword(passwordForm.oldPassword, passwordForm.newPassword)
    ElMessage.success('密码已修改，请使用新密码重新登录')
    passwordDialogVisible.value = false
    await auth.logout()
    await router.replace({ name: 'login' })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '修改密码失败')
  } finally {
    changingPassword.value = false
  }
}

function openNewAddress() {
  editingAddress.value = null
  addressDialogVisible.value = true
}

function openEditAddress(address: Address) {
  editingAddress.value = address
  addressDialogVisible.value = true
}

async function reloadAddresses() {
  try {
    addresses.value = await fetchAddresses()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '地址刷新失败')
  }
}

async function removeAddress(address: Address) {
  try {
    await ElMessageBox.confirm(`确定删除「${address.addressLine}」吗？`, '删除地址', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '保留',
    })
    await removeAddressApi(address.id)
    ElMessage.success('地址已删除')
    await reloadAddresses()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '删除失败')
    }
  }
}

async function makeDefault(address: Address) {
  try {
    await setDefaultAddress(address.id)
    ElMessage.success('已设为默认地址')
    await reloadAddresses()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '设置失败')
  }
}

async function reloadFavorites() {
  favoritesLoading.value = true
  try {
    favorites.value = await fetchFavorites()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '收藏加载失败')
  } finally {
    favoritesLoading.value = false
  }
}

async function removeFav(product: ProductSummary) {
  try {
    await removeFavorite(product.id)
    favorites.value = favorites.value.filter((item) => item.id !== product.id)
    ElMessage.success('已取消收藏')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '取消收藏失败')
  }
}

async function loadMyReviews() {
  myReviewsLoading.value = true
  try {
    const result = await fetchMyReviews(myReviewsPage.value, REVIEW_PAGE_SIZE)
    myReviews.value = result.items
    myReviewsTotal.value = result.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '评价加载失败')
  } finally {
    myReviewsLoading.value = false
  }
}

function changeReviewPage(next: number) {
  myReviewsPage.value = next
  loadMyReviews()
}

async function loadSubscriptions() {
  subscriptionsLoading.value = true
  try {
    subscriptions.value = await fetchMySubscriptions()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '订阅加载失败')
  } finally {
    subscriptionsLoading.value = false
  }
}

async function loadPickups() {
  if (!auth.user) {
    pickups.value = []
    return
  }
  pickupsLoading.value = true
  try {
    pickups.value = await fetchMyPickups(pickupDate.value)
  } catch {
    pickups.value = []
  } finally {
    pickupsLoading.value = false
  }
}

watch(pickupDate, loadPickups)

async function toggleSubscription(subscription: Subscription) {
  try {
    if (subscription.status === 'ACTIVE') {
      await pauseSubscription(subscription.id)
      ElMessage.success('订阅已暂停')
    } else if (subscription.status === 'PAUSED') {
      await resumeSubscription(subscription.id)
      ElMessage.success('订阅已恢复')
    }
    await loadSubscriptions()
    await loadPickups()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  }
}

async function stopSubscription(subscription: Subscription) {
  try {
    await ElMessageBox.confirm('取消后订阅不可恢复，确定取消吗？', '取消订阅', {
      type: 'warning',
      confirmButtonText: '取消订阅',
      cancelButtonText: '保留',
    })
    await cancelSubscription(subscription.id)
    ElMessage.success('订阅已取消')
    await loadSubscriptions()
    await loadPickups()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error instanceof Error ? error.message : '取消失败')
    }
  }
}

function switchTab(tab: TabKey) {
  activeTab.value = tab
  const query = { ...route.query }
  if (tab === 'profile') {
    delete query.tab
  } else {
    query.tab = tab
  }
  router.replace({ name: 'shop-profile', query })
}
</script>

<template>
  <div class="profile-page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="eyebrow">MY ACCOUNT</p>
        <h1>个人中心</h1>
        <p class="heading-sub">管理个人资料、收货地址、收藏和站内消息。</p>
      </div>
    </header>

    <div class="tab-bar">
      <button type="button" :class="{ active: activeTab === 'profile' }" @click="switchTab('profile')">
        <el-icon><User /></el-icon>
        个人资料
      </button>
      <button type="button" :class="{ active: activeTab === 'health' }" @click="switchTab('health')">
        <el-icon><Food /></el-icon>
        健康档案
      </button>
      <button type="button" :class="{ active: activeTab === 'addresses' }" @click="switchTab('addresses')">
        <el-icon><Location /></el-icon>
        收货地址
      </button>
      <button type="button" :class="{ active: activeTab === 'favorites' }" @click="switchTab('favorites')">
        <el-icon><Star /></el-icon>
        我的收藏
      </button>
      <button type="button" :class="{ active: activeTab === 'reviews' }" @click="switchTab('reviews')">
        <el-icon><ChatDotRound /></el-icon>
        我的评价
      </button>
      <button type="button" :class="{ active: activeTab === 'subscriptions' }" @click="switchTab('subscriptions')">
        <el-icon><Calendar /></el-icon>
        我的订阅
      </button>
      <button type="button" :class="{ active: activeTab === 'messages' }" @click="switchTab('messages')">
        站内消息
      </button>
    </div>

    <section v-if="activeTab === 'profile'" class="panel">
      <div class="profile-head">
        <div class="avatar">{{ profile?.nickname?.slice(0, 1) || '我' }}</div>
        <div>
          <h2>{{ profile?.nickname || '—' }}</h2>
          <p>{{ profile?.username }} · {{ profile?.roleLabel }}</p>
        </div>
      </div>

      <el-form label-position="top" class="profile-form">
        <el-form-item label="用户名">
          <el-input :model-value="profile?.username" disabled />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="profileForm.nickname" maxlength="30" show-word-limit />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input :model-value="profile?.phoneMasked" disabled />
        </el-form-item>
      </el-form>

      <div class="form-actions">
        <el-button type="primary" :loading="savingProfile" @click="saveProfile">保存资料</el-button>
        <el-button @click="openPasswordDialog">修改密码</el-button>
      </div>
    </section>

    <section v-else-if="activeTab === 'health'" class="panel">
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

    <section v-else-if="activeTab === 'addresses'" class="panel">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">ADDRESSES</p>
          <h2>收货地址</h2>
        </div>
        <el-button type="primary" plain @click="openNewAddress">
          <el-icon><Plus /></el-icon>
          新增地址
        </el-button>
      </div>

      <el-empty v-if="addresses.length === 0" description="还没有收货地址">
        <el-button type="primary" plain @click="openNewAddress">新增地址</el-button>
      </el-empty>

      <div v-else class="address-grid">
        <article v-for="address in addresses" :key="address.id" class="address-card">
          <div class="address-top">
            <strong>{{ address.receiver }}</strong>
            <span>{{ address.phone }}</span>
            <el-tag v-if="address.isDefault" size="small" effect="plain">默认</el-tag>
          </div>
          <p>{{ address.addressLine }}</p>
          <div class="address-actions">
            <el-button v-if="!address.isDefault" text size="small" @click="makeDefault(address)">
              设为默认
            </el-button>
            <el-button text size="small" @click="openEditAddress(address)">编辑</el-button>
            <el-button text size="small" type="danger" @click="removeAddress(address)">删除</el-button>
          </div>
        </article>
      </div>
    </section>

    <section v-else-if="activeTab === 'favorites'" class="panel" v-loading="favoritesLoading">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">FAVORITES</p>
          <h2>我的收藏</h2>
        </div>
        <span class="count-note">{{ favorites.length }} 件</span>
      </div>

      <el-empty v-if="favorites.length === 0" description="还没有收藏商品">
        <el-button type="primary" plain @click="router.push('/shops')">去逛逛</el-button>
      </el-empty>

      <div v-else class="favorite-grid">
        <div v-for="product in favorites" :key="product.id" class="favorite-item">
          <ProductCard :product="product" />
          <span class="shop-note">{{ product.shopName }}</span>
          <el-button text type="danger" size="small" @click="removeFav(product)">取消收藏</el-button>
        </div>
      </div>
    </section>

    <section v-else-if="activeTab === 'reviews'" class="panel" v-loading="myReviewsLoading">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">MY REVIEWS</p>
          <h2>我的评价</h2>
        </div>
        <span class="count-note">{{ myReviewsTotal }} 条</span>
      </div>

      <el-empty v-if="!myReviewsLoading && myReviews.length === 0" description="还没有发表过评价">
        <el-button type="primary" plain @click="router.push('/shop/orders')">去订单评价</el-button>
      </el-empty>

      <div v-else class="my-review-list">
        <article v-for="review in myReviews" :key="review.id" class="my-review-card">
          <div class="my-review-head">
            <img :src="review.mainImage" :alt="review.spuTitle" />
            <div class="my-review-title">
              <strong>{{ review.spuTitle }}</strong>
              <span>{{ review.shopName || `店铺 #${review.shopId}` }} · {{ review.skuName }} · 订单 {{ review.orderNo }}</span>
              <span>{{ formatDateTime(review.createdAt) }}</span>
            </div>
            <div class="my-review-rating">
              <el-rate :model-value="review.rating" disabled />
              <el-tag v-if="review.hidden" type="danger" size="small" effect="plain">
                已被平台隐藏
              </el-tag>
            </div>
          </div>
          <p class="my-review-content">{{ review.content }}</p>
          <ReviewImages v-if="review.images.length" :images="review.images" />
          <p v-if="review.hidden && review.hiddenReason" class="my-review-note">
            隐藏原因：{{ review.hiddenReason }}
          </p>
          <div v-if="review.reply" class="my-review-reply">
            <span>商家回复</span>
            <p>{{ review.reply.content }}</p>
          </div>
          <div class="my-review-actions">
            <el-button text size="small" @click="router.push(shopProductPath(review.shopId, review.spuId))">
              查看商品
            </el-button>
            <el-button
              text
              size="small"
              @click="router.push({ name: 'shop-order-detail', params: { orderNo: review.orderNo } })"
            >
              查看订单
            </el-button>
          </div>
        </article>
      </div>

      <div v-if="myReviewsTotal > REVIEW_PAGE_SIZE" class="pagination">
        <el-pagination
          background
          layout="prev, pager, next"
          :page-size="REVIEW_PAGE_SIZE"
          :total="myReviewsTotal"
          :current-page="myReviewsPage"
          @current-change="changeReviewPage"
        />
      </div>
    </section>

    <section v-else-if="activeTab === 'subscriptions'" class="panel" v-loading="subscriptionsLoading">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">MEAL SUBSCRIPTIONS</p>
          <h2>我的订阅</h2>
        </div>
        <span class="count-note">{{ subscriptions.length }} 个</span>
      </div>

      <section class="pickup-box" v-loading="pickupsLoading">
        <div class="pickup-head">
          <div>
            <p class="eyebrow">PICKUP CODE</p>
            <h3>取餐码</h3>
          </div>
          <div class="pickup-date">
            <button type="button" class="pickup-day" @click="updatePickupDate(0)">今天</button>
            <button type="button" class="pickup-day" @click="updatePickupDate(1)">明天</button>
            <el-date-picker
              v-model="pickupDate"
              type="date"
              value-format="YYYY-MM-DD"
              :clearable="false"
              :disabled-date="disabledPickupDate"
              size="small"
              style="width: 140px"
            />
          </div>
        </div>
        <p class="pickup-hint">到店把 6 位取餐码报给店员核销；只显示当天生效的订阅。</p>

        <div v-if="pickups.length" class="pickup-items">
          <article
            v-for="pickup in pickups"
            :key="pickup.id"
            class="pickup-item"
            :class="{ done: pickup.status === 'PICKED_UP' }"
          >
            <div class="pickup-code">{{ pickup.code }}</div>
            <div class="pickup-info">
              <strong>{{ pickup.spuTitle }} × {{ pickup.quantity }}</strong>
              <span>
                {{ pickup.shopName || '店铺' }} · {{ pickup.pickupSlot }} · {{ pickup.sourceLabel }}
              </span>
            </div>
            <span class="pickup-state" :class="{ done: pickup.status === 'PICKED_UP' }">
              {{ pickup.statusLabel }}
            </span>
          </article>
        </div>
        <p v-else class="pickup-empty">这天没有订阅取餐。</p>
      </section>

      <el-empty v-if="!subscriptionsLoading && subscriptions.length === 0" description="还没有午餐订阅">
        <el-button type="primary" plain @click="router.push('/shops')">去店铺订阅</el-button>
      </el-empty>

      <div v-else class="subscription-list">
        <article v-for="item in subscriptions" :key="item.id" class="subscription-card">
          <div class="subscription-head">
            <div>
              <strong>{{ item.spuTitle }}</strong>
              <span>每周 {{ weekdayLabels(item.weekdays) }} · {{ item.pickupSlot }} 自提</span>
            </div>
            <el-tag
              :type="item.status === 'ACTIVE' ? 'success' : item.status === 'PAUSED' ? 'warning' : 'info'"
              effect="plain"
            >
              {{ item.statusLabel }}
            </el-tag>
          </div>
          <div class="subscription-meta">
            <span>店铺 {{ item.shopName || `#${item.shopId}` }}</span>
            <span>开始日期 {{ item.startDate }}</span>
            <span>每餐 {{ item.quantity }} 份</span>
            <span>单份 {{ formatPrice(item.unitPriceCents) }}</span>
            <span>每周预估 {{ formatPrice(item.weeklyPriceCents) }}</span>
            <span>创建于 {{ formatDateTime(item.createdAt) }}</span>
          </div>
          <div class="subscription-actions">
            <el-button
              v-if="item.status !== 'CANCELLED'"
              text
              size="small"
              @click="toggleSubscription(item)"
            >
              {{ item.status === 'ACTIVE' ? '暂停' : '恢复' }}
            </el-button>
            <el-button
              v-if="item.status !== 'CANCELLED'"
              text
              size="small"
              type="danger"
              @click="stopSubscription(item)"
            >
              取消订阅
            </el-button>
          </div>
        </article>
      </div>
    </section>

    <section v-else class="panel">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">MESSAGES</p>
          <h2>站内消息</h2>
        </div>
      </div>
      <MessagePanel />
    </section>

    <el-dialog v-model="passwordDialogVisible" title="修改密码" width="440px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="旧密码">
          <el-input v-model="passwordForm.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="passwordForm.newPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="passwordForm.confirm" type="password" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="changingPassword" @click="submitPassword">确认修改</el-button>
      </template>
    </el-dialog>

    <AddressDialog
      v-model="addressDialogVisible"
      :address="editingAddress"
      @saved="reloadAddresses"
    />
  </div>
</template>

<style scoped>
.profile-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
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

.tab-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 14px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.tab-bar button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  font: inherit;
  font-size: 12px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 999px;
  cursor: pointer;
}

.tab-bar button:hover,
.tab-bar button.active {
  color: #f6f1e6;
  background: var(--brand);
  border-color: var(--brand);
}

.panel {
  padding: 26px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid var(--line);
  border-radius: 18px;
}

.profile-head {
  display: flex;
  align-items: center;
  gap: 16px;
  padding-bottom: 22px;
  border-bottom: 1px solid var(--line);
}

.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 58px;
  height: 58px;
  font-size: 22px;
  font-weight: 700;
  color: #f6f1e6;
  background: var(--brand);
  border-radius: 50%;
}

.profile-head h2 {
  margin: 0;
  font-size: 22px;
}

.profile-head p {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--muted);
}

.profile-form {
  max-width: 460px;
  margin-top: 24px;
}

.form-actions {
  display: flex;
  gap: 10px;
  max-width: 460px;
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

.count-note {
  font-size: 12px;
  color: var(--muted);
}

.address-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.address-card {
  padding: 16px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.address-top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
}

.address-top span {
  font-size: 12px;
  color: var(--muted);
}

.address-card p {
  min-height: 38px;
  margin: 10px 0 12px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}

.address-actions {
  display: flex;
  justify-content: flex-end;
  gap: 2px;
  border-top: 1px solid var(--line);
  padding-top: 8px;
}

.favorite-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.favorite-item {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}

.shop-note {
  align-self: flex-start;
  font-size: 11px;
  color: var(--muted);
}

.favorite-item :deep(.product-card) {
  width: 100%;
}

.my-review-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.my-review-card {
  padding: 16px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.my-review-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.my-review-head img {
  width: 64px;
  height: 52px;
  object-fit: cover;
  border-radius: 8px;
  background: #e8e1d3;
}

.my-review-title {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 3px;
}

.my-review-title strong {
  font-size: 13px;
}

.my-review-title span {
  font-size: 11px;
  color: var(--muted);
}

.my-review-rating {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}

.my-review-content {
  margin: 12px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--ink);
}

.my-review-note {
  margin: 8px 0 0;
  font-size: 11px;
  color: #c0392b;
}

.my-review-reply {
  margin-top: 10px;
  padding: 10px 12px;
  font-size: 12px;
  background: #eef4f1;
  border-radius: 8px;
}

.my-review-reply span {
  font-size: 11px;
  font-weight: 600;
  color: var(--brand);
}

.my-review-reply p {
  margin: 4px 0 0;
  line-height: 1.6;
  color: var(--muted);
}

.my-review-actions {
  display: flex;
  justify-content: flex-end;
  gap: 2px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--line);
}

.pickup-box {
  margin-bottom: 18px;
  padding: 16px;
  background: #f1f6f2;
  border: 1px solid #cfe2dc;
  border-radius: 14px;
}

.pickup-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.pickup-head h3 {
  margin: 0;
  font-size: 18px;
}

.pickup-date {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.pickup-day {
  padding: 4px 9px;
  font: inherit;
  font-size: 11px;
  color: var(--brand);
  background: #fffdf8;
  border: 1px solid #cfe2dc;
  border-radius: 999px;
  cursor: pointer;
}

.pickup-hint {
  margin: 8px 0 0;
  font-size: 11px;
  color: #7d8a83;
}

.pickup-items {
  display: grid;
  gap: 8px;
  margin-top: 12px;
}

.pickup-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 12px 14px;
  background: #fffdf8;
  border: 1px solid #dbe8e1;
  border-radius: 12px;
}

.pickup-item.done {
  opacity: 0.72;
}

.pickup-code {
  font-family: var(--mono);
  font-size: 26px;
  font-weight: 700;
  letter-spacing: 0.16em;
  color: var(--brand);
  font-variant-numeric: tabular-nums;
}

.pickup-info {
  display: grid;
  flex: 1;
  gap: 3px;
}

.pickup-info strong {
  font-size: 13px;
}

.pickup-info span {
  font-size: 11px;
  color: var(--muted);
}

.pickup-state {
  padding: 3px 8px;
  font-size: 10px;
  color: #96631c;
  background: #fdf6e7;
  border: 1px solid #efd9a7;
  border-radius: 999px;
  white-space: nowrap;
}

.pickup-state.done {
  color: var(--brand);
  background: #eef6f2;
  border-color: #cfe2dc;
}

.pickup-empty {
  margin: 10px 0 0;
  font-size: 12px;
  color: var(--muted);
}

@media (max-width: 560px) {
  .pickup-item {
    align-items: flex-start;
    flex-wrap: wrap;
    gap: 8px;
  }

  .pickup-code {
    font-size: 22px;
  }

  .pickup-state {
    margin-left: auto;
  }
}

.subscription-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.subscription-card {
  padding: 14px 16px;
  background: #fbfaf6;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.subscription-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.subscription-head div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.subscription-head strong {
  font-size: 14px;
}

.subscription-head span,
.subscription-meta span {
  font-size: 11px;
  color: var(--muted);
}

.subscription-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  margin-top: 8px;
}

.subscription-actions {
  display: flex;
  justify-content: flex-end;
  gap: 2px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--line);
}

@media (max-width: 900px) {
  .address-grid,
  .favorite-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .health-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 560px) {
  .address-grid,
  .favorite-grid,
  .health-row {
    grid-template-columns: 1fr;
  }

  .profile-page {
    gap: 16px;
  }

  .tab-bar {
    flex-wrap: nowrap;
    overflow-x: auto;
    padding-bottom: 10px;
    scrollbar-width: none;
  }

  .tab-bar::-webkit-scrollbar {
    display: none;
  }

  .tab-bar button {
    flex: 0 0 auto;
  }

  .my-review-head {
    flex-wrap: wrap;
  }

  .my-review-rating {
    flex-direction: row;
    align-items: center;
    width: 100%;
    justify-content: space-between;
  }
}
</style>
