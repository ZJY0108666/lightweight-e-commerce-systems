<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Calendar, ChatDotRound, Food, Location, Star, User } from '@element-plus/icons-vue'
import ChangePasswordDialog from '../../components/ChangePasswordDialog.vue'
import MessagePanel from '../../components/MessagePanel.vue'
import ProductCard from '../../components/ProductCard.vue'
import ProfileAddressesTab from '../../components/profile/ProfileAddressesTab.vue'
import ProfileHealthTab from '../../components/profile/ProfileHealthTab.vue'
import ProfileReviewsTab from '../../components/profile/ProfileReviewsTab.vue'
import ProfileSubscriptionsTab from '../../components/profile/ProfileSubscriptionsTab.vue'
import { fetchAddresses } from '../../api/address'
import { fetchFavorites, removeFavorite } from '../../api/favorite'
import { fetchHealthProfile } from '../../api/health'
import { fetchProfile, updateProfile } from '../../api/profile'
import { useAuthStore } from '../../stores/auth'
import { useHealthStore } from '../../stores/health'
import type { Address, HealthProfile, ProductSummary, Profile } from '../../types'

type TabKey = 'profile' | 'health' | 'addresses' | 'favorites' | 'messages' | 'reviews' | 'subscriptions'

const auth = useAuthStore()
const healthStore = useHealthStore()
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
    }
  },
)

const profile = ref<Profile | null>(null)
const profileForm = reactive({ nickname: '' })
const savingProfile = ref(false)
const health = ref<HealthProfile | null>(null)
const passwordDialogVisible = ref(false)
const addresses = ref<Address[]>([])
const favorites = ref<ProductSummary[]>([])
const favoritesLoading = ref(false)

onMounted(load)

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
    health.value = healthData
    healthStore.sync(healthData)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '个人中心加载失败')
  } finally {
    loading.value = false
  }
}

function onHealthUpdated(updated: HealthProfile) {
  health.value = updated
  healthStore.sync(updated)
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

async function reloadAddresses() {
  try {
    addresses.value = await fetchAddresses()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '地址刷新失败')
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
        <el-button @click="passwordDialogVisible = true">修改密码</el-button>
      </div>
    </section>

    <ProfileHealthTab
      v-else-if="activeTab === 'health'"
      :health="health"
      @updated="onHealthUpdated"
    />

    <ProfileAddressesTab
      v-else-if="activeTab === 'addresses'"
      :addresses="addresses"
      @reload="reloadAddresses"
    />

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

    <ProfileReviewsTab
      v-else-if="activeTab === 'reviews'"
      :active="activeTab === 'reviews'"
    />

    <ProfileSubscriptionsTab
      v-else-if="activeTab === 'subscriptions'"
      :active="activeTab === 'subscriptions'"
    />

    <section v-else class="panel">
      <div class="panel-heading">
        <div>
          <p class="eyebrow">MESSAGES</p>
          <h2>站内消息</h2>
        </div>
      </div>
      <MessagePanel />
    </section>

    <ChangePasswordDialog v-model="passwordDialogVisible" />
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
  font-family: var(--font-serif);
  font-size: clamp(30px, 4vw, 42px);
  letter-spacing: -0.02em;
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
  background: var(--surface-card);
  border: 1px solid rgba(21, 77, 64, 0.08);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-xs);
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

@media (max-width: 900px) {
  .favorite-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 560px) {
  .favorite-grid {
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
}
</style>
