export type Role = 'CONSUMER' | 'MERCHANT' | 'ADMIN'

export interface AuthUser {
  id: number
  username: string
  nickname: string
  role: Role
  roleLabel: string
  shopId: number | null
}

export interface ApiEnvelope<T> {
  code: number
  message: string
  data: T
}

export interface RegisterPayload {
  username: string
  password: string
  nickname: string
  phone?: string
}

export interface HealthInfo {
  status: string
  app: string
  time: string
}

export interface PageResult<T> {
  items: T[]
  total: number
  page: number
  size: number
}

export interface Category {
  id: number
  name: string
}

export interface ShopInfo {
  id: number
  name: string
  intro: string
  contact: string
}

export interface SkuInfo {
  id: number
  name: string
  priceCents: number
  stock: number
}

export interface ProductSummary {
  id: number
  title: string
  subtitle: string
  mainImage: string
  priceCents: number
  totalStock: number
  soldOut: boolean
  valid: boolean
  categoryId: number
  categoryName: string
  calories: number
  proteinGrams: number
  dietTags: string | null
  goalTags: string | null
  shopId: number
  shopName: string
  allergens?: string | null
}

export interface ProductDetail {
  id: number
  title: string
  subtitle: string
  description: string
  mainImage: string
  categoryId: number
  categoryName: string
  shopName: string
  priceCents: number
  totalStock: number
  soldOut: boolean
  skus: SkuInfo[]
  averageRating: number
  reviewCount: number
  calories: number
  proteinGrams: number
  carbsGrams: number
  fatGrams: number
  allergens: string | null
  dietTags: string | null
  goalTags: string | null
}

export interface CartItem {
  id: number
  skuId: number
  spuId: number
  shopId: number
  shopName: string
  shopActive: boolean
  spuTitle: string
  skuName: string
  mainImage: string
  priceCents: number
  quantity: number
  stock: number
  valid: boolean
  invalidReason: string | null
  subtotalCents: number
  calories?: number
}

export interface Address {
  id: number
  receiver: string
  phone: string
  addressLine: string
  isDefault: boolean
}

export interface AddressPayload {
  receiver: string
  phone: string
  addressLine: string
  isDefault: boolean
}

export interface Profile {
  id: number
  username: string
  nickname: string
  phoneMasked: string
  roleLabel: string
  shopId: number | null
}

export type OrderStatus =
  | 'PENDING_PAYMENT'
  | 'PENDING_SHIPMENT'
  | 'PENDING_RECEIPT'
  | 'COMPLETED'
  | 'AFTER_SALE'
  | 'REFUNDED'
  | 'CANCELLED'

export interface OrderItem {
  id: number
  spuId: number
  skuId: number
  spuTitle: string
  skuName: string
  mainImage: string
  priceCents: number
  quantity: number
  subtotalCents: number
  reviewed: boolean
}

export type FulfillmentType = 'DELIVERY' | 'PICKUP'

export interface Order {
  orderNo: string
  status: OrderStatus
  statusLabel: string
  fulfillmentType: FulfillmentType
  fulfillmentLabel: string
  pickupSlot: string | null
  pickupDate: string | null
  pickupCode: string | null
  pickedUpAt: string | null
  totalCents: number
  receiver: string
  phone: string
  addressLine: string
  logisticsCompany: string | null
  logisticsNo: string | null
  createdAt: string
  paidAt: string | null
  shippedAt: string | null
  completedAt: string | null
  cancelDeadline: string | null
  autoConfirmDeadline: string | null
  items: OrderItem[]
  reviewDeadline: string | null
  userId: number
  shopId: number
  shopName: string | null
}

export interface CreateOrderPayload {
  addressId: number
  fulfillmentType?: FulfillmentType
  pickupSlot?: string
  items: Array<{ skuId: number; quantity: number }>
  clientRequestId: string
}

export interface ShipPayload {
  logisticsCompany: string
  logisticsNo: string
}

export type AfterSaleType = 'ONLY_REFUND' | 'RETURN_REFUND' | 'EXCHANGE'

export type AfterSaleStatus =
  | 'PENDING_MERCHANT_REVIEW'
  | 'PENDING_BUYER_RETURN'
  | 'PENDING_MERCHANT_RECEIPT'
  | 'PENDING_RESHIP'
  | 'REFUNDING'
  | 'COMPLETED'
  | 'REJECTED'
  | 'CLOSED'

export interface AfterSale {
  afterSaleNo: string
  orderNo: string
  type: AfterSaleType
  typeLabel: string
  status: AfterSaleStatus
  statusLabel: string
  reason: string
  refundAmountCents: number
  preOrderStatus: OrderStatus
  receiver: string
  phone: string
  addressLine: string
  returnAddress: string | null
  returnLogisticsCompany: string | null
  returnLogisticsNo: string | null
  exchangeSkuId: number | null
  exchangeSkuName: string | null
  exchangeQuantity: number | null
  reshipLogisticsCompany: string | null
  reshipLogisticsNo: string | null
  rejectReason: string | null
  createdAt: string
  reviewedAt: string | null
  returnShippedAt: string | null
  receivedAt: string | null
  completedAt: string | null
  closedAt: string | null
  reviewDeadline: string | null
  returnDeadline: string | null
  receiptDeadline: string | null
  reshipRemindAt: string | null
  items: OrderItem[]
  shopId: number
  shopName: string | null
}

export interface ApplyAfterSalePayload {
  type: AfterSaleType
  reason: string
}

export interface ReturnLogisticsPayload {
  logisticsCompany: string
  logisticsNo: string
}

export interface ReshipAfterSalePayload {
  exchangeSkuId: number
  quantity: number
  logisticsCompany: string
  logisticsNo: string
}

export interface ReviewReply {
  id: number
  content: string
  createdAt: string
}

export type ReviewReportStatus = 'PENDING' | 'HIDDEN' | 'REJECTED'

export interface Review {
  id: number
  orderItemId: number
  orderNo: string
  spuId: number
  spuTitle: string
  skuName: string
  mainImage: string
  reviewerNickname: string
  rating: number
  content: string
  images: string[]
  hidden: boolean
  hiddenReason: string | null
  createdAt: string
  reply: ReviewReply | null
  reportedByMe: boolean
  canReport: boolean
  myReportStatus: ReviewReportStatus | null
  myReportStatusLabel: string | null
  pendingReportCount: number
  shopId: number
  shopName: string | null
}

export interface ProductReviews {
  averageRating: number
  total: number
  page: number
  size: number
  items: Review[]
}

export interface ReviewReport {
  id: number
  reviewId: number
  spuTitle: string
  reviewContent: string
  rating: number
  reviewerNickname: string
  reporterNickname: string
  reason: string
  status: ReviewReportStatus
  statusLabel: string
  handledByName: string | null
  handleReason: string | null
  handledAt: string | null
  createdAt: string
  reviewHidden: boolean
  reviewHiddenReason: string | null
}

export type MessageType = 'ORDER' | 'AFTER_SALE' | 'REVIEW' | 'REPORT' | 'SYSTEM'

export interface Message {
  id: number
  type: MessageType
  typeLabel: string
  title: string
  content: string
  link: string | null
  read: boolean
  createdAt: string
}

export interface MerchantShop {
  id: number
  name: string
  intro: string | null
  contact: string | null
  returnAddress: string | null
}

export interface MerchantSku {
  id: number
  name: string
  priceCents: number
  stock: number
  active: boolean
}

export type SpuStatus = 'ON_SALE' | 'OFF_SALE' | 'FORCED_OFF'

export interface MerchantProductSummary {
  id: number
  title: string
  subtitle: string | null
  mainImage: string
  categoryId: number
  categoryName: string
  status: SpuStatus
  statusLabel: string
  forceOffReason: string | null
  minPriceCents: number
  totalStock: number
  skuCount: number
  createdAt: string
}

export interface MerchantProductDetail {
  id: number
  title: string
  subtitle: string | null
  description: string | null
  mainImage: string
  categoryId: number
  categoryName: string
  status: SpuStatus
  statusLabel: string
  forceOffReason: string | null
  createdAt: string
  calories: number
  proteinGrams: number
  carbsGrams: number
  fatGrams: number
  allergens: string | null
  dietTags: string | null
  goalTags: string | null
  skus: MerchantSku[]
}

export interface SaveSkuPayload {
  id?: number
  name: string
  priceCents: number
  stock: number
  active: boolean
}

export interface SaveProductPayload {
  title: string
  subtitle?: string
  description?: string
  categoryId: number
  mainImage: string
  calories?: number
  proteinGrams?: number
  carbsGrams?: number
  fatGrams?: number
  allergens?: string
  dietTags?: string
  goalTags?: string
  status?: SpuStatus
  skus: SaveSkuPayload[]
}

export interface MerchantInventoryItem {
  skuId: number
  spuId: number
  spuTitle: string
  skuName: string
  priceCents: number
  stock: number
  active: boolean
  spuStatus: SpuStatus
  spuStatusLabel: string
  soldOut: boolean
}

export type StockChangeSource =
  | 'MANUAL'
  | 'PRODUCT_CREATE'
  | 'PRODUCT_EDIT'
  | 'ORDER_PAY'
  | 'AFTER_SALE_RESTORE'
  | 'EXCHANGE_RESHIP'

export interface StockLog {
  id: number
  skuId: number
  spuId: number
  spuTitle: string
  skuName: string
  beforeStock: number
  afterStock: number
  delta: number
  reason: string
  source: StockChangeSource
  sourceLabel: string
  operatorName: string
  createdAt: string
}

export interface MerchantOverview {
  totalOrders: number
  pendingShipmentOrders: number
  pendingReceiptOrders: number
  completedOrders: number
  refundedOrders: number
  activeAfterSales: number
  totalReviews: number
  unrepliedReviews: number
  revenueCents: number
}

export interface AdminUser {
  id: number
  username: string
  nickname: string
  phoneMasked: string
  role: 'CONSUMER' | 'MERCHANT'
  roleLabel: string
  status: 'ACTIVE' | 'DISABLED'
  statusLabel: string
  statusReason: string | null
  shopId: number | null
  shopName: string | null
  createdAt: string
  statusChangedAt: string | null
}

export interface AdminShop {
  id: number
  name: string
  intro: string | null
  contact: string | null
  returnAddress: string | null
  status: 'ACTIVE' | 'DISABLED'
  statusLabel: string
  statusReason: string | null
  statusChangedAt: string | null
  merchantCount: number
  productCount: number
}

export interface AdminCategory {
  id: number
  name: string
  sortOrder: number
  active: boolean
  statusLabel: string
  productCount: number
}

export interface AdminProduct {
  id: number
  shopId: number
  shopName: string
  title: string
  subtitle: string | null
  mainImage: string
  categoryId: number
  categoryName: string
  status: SpuStatus
  statusLabel: string
  forceOffReason: string | null
  forceOffAt: string | null
  minPriceCents: number
  totalStock: number
  skuCount: number
  createdAt: string
}

export interface AdminOverview {
  consumers: number
  merchants: number
  disabledUsers: number
  productsOnSale: number
  productsOffSale: number
  productsForcedOff: number
  totalOrders: number
  ordersByStatus: Record<OrderStatus, number>
  totalAfterSales: number
  afterSalesByStatus: Record<AfterSaleStatus, number>
  totalReviews: number
  hiddenReviews: number
  pendingReports: number
  revenueCents: number
}

export interface OperationLog {
  id: number
  operatorId: number
  operatorName: string
  action: string
  actionLabel: string
  targetType: string
  targetId: string | null
  targetName: string | null
  reason: string | null
  createdAt: string
}

export interface AdminDailyTrend {
  date: string
  orders: number
  revenueCents: number
  newUsers: number
  afterSales: number
}

export interface AdminTopProduct {
  spuId: number
  title: string
  shopId: number | null
  shopName: string | null
  quantity: number
  revenueCents: number
}

export interface AdminTrend {
  from: string
  to: string
  totalOrders: number
  revenueCents: number
  newUsers: number
  totalAfterSales: number
  daily: AdminDailyTrend[]
  topProducts: AdminTopProduct[]
}

export interface DailyMenuItem {
  spuId: number
  title: string
  subtitle: string | null
  mainImage: string
  priceCents: number
  defaultSkuId: number | null
  calories: number
  proteinGrams: number
  dietTags: string | null
  goalTags: string | null
  quota: number
  soldCount: number
  subscriptionPortions: number
  remaining: number
  soldOut: boolean
  totalStock: number
  allergens?: string | null
}

export interface DailyMenu {
  date: string
  cutoffAt: string | null
  pickupNote: string | null
  published: boolean
  cutoffPassed: boolean
  items: DailyMenuItem[]
}

export interface MerchantDailyMenuItem {
  id: number
  spuId: number
  title: string
  mainImage: string
  priceCents: number
  quota: number
  soldCount: number
  subscriptionPortions: number
  remaining: number
  sortOrder: number
}

export interface DailyMenuCandidate {
  spuId: number
  title: string
  mainImage: string
  priceCents: number
  calories: number
  proteinGrams: number
  dietTags: string | null
  goalTags: string | null
  totalStock: number
  selected: boolean
  quota: number
}

export interface MerchantDailyMenu {
  date: string
  cutoffAt: string
  pickupNote: string | null
  published: boolean
  items: MerchantDailyMenuItem[]
  candidates: DailyMenuCandidate[]
}

export interface PrepSlot {
  slot: string
  portions: number
}

export interface MerchantPrepItem {
  spuId: number
  title: string
  mainImage: string
  onMenu: boolean
  quota: number | null
  soldCount: number
  subscriptionPortions: number
  totalPortions: number
  slots: PrepSlot[]
  recipeCount: number
}

export interface PurchaseLine {
  name: string
  unit: string
  quantity: number
}

export interface MissingRecipe {
  spuId: number
  title: string
  totalPortions: number
}

export interface PrepSnapshotItem {
  spuId: number
  title: string
  mainImage: string
  onMenu: boolean
  soldCount: number
  subscriptionPortions: number
  totalPortions: number
  slotsText: string | null
}

export interface PrepSnapshot {
  id: number
  lockedAt: string
  lockedByName: string | null
  cutoffAt: string | null
  subscriptionPortions: number
  soldCount: number
  totalPortions: number
  purchaseNote: string | null
  items: PrepSnapshotItem[]
  purchaseLines: PurchaseLine[]
}

export interface MerchantPrepSummary {
  date: string
  shopName: string
  generatedAt: string
  published: boolean
  cutoffAt: string | null
  cutoffPassed: boolean
  subscriptionPortions: number
  soldCount: number
  totalPortions: number
  slots: PrepSlot[]
  items: MerchantPrepItem[]
  suggestedPurchaseLines: PurchaseLine[]
  purchaseLines: PurchaseLine[]
  purchaseCustomized: boolean
  purchaseNote: string | null
  lockedSnapshot: PrepSnapshot | null
  missingRecipes: MissingRecipe[]
}

export interface Ingredient {
  id: number
  name: string
  quantityPerPortion: number
  unit: string
  sortOrder: number
}

export type SubscriptionStatus = 'ACTIVE' | 'PAUSED' | 'CANCELLED'

export interface Subscription {
  id: number
  spuId: number
  spuTitle: string
  pickupSlot: string
  weekdays: string[]
  startDate: string
  quantity: number
  unitPriceCents: number
  weeklyPriceCents: number
  paidAt: string | null
  status: SubscriptionStatus
  statusLabel: string
  createdAt: string
  shopId: number
  shopName: string | null
}

export interface MerchantSubscription {
  id: number
  userNickname: string
  userPhone: string
  spuId: number
  spuTitle: string
  pickupSlot: string
  weekdays: string[]
  startDate: string
  quantity: number
  unitPriceCents: number
  weeklyPriceCents: number
  paidAt: string | null
  status: SubscriptionStatus
  statusLabel: string
}

export interface MerchantSubscriptionList {
  date: string
  totalPortions: number
  subscriptions: MerchantSubscription[]
}

export type CustomerSegment = 'NEW' | 'REGULAR' | 'DORMANT' | 'VIP'

export interface CustomerSegmentItem {
  userId: number
  nickname: string
  phone: string
  orderCount: number
  totalSpentCents: number
  lastOrderAt: string
  daysSinceLastOrder: number
  segment: CustomerSegment
  segmentLabel: string
}

export interface CustomerSegmentList {
  counts: Record<CustomerSegment, number>
  customers: CustomerSegmentItem[]
}

export interface AiPrepSuggestion {
  spuId: number
  title: string
  avgDailyPortions: number
  salesDays: number
  confidence: 'LOW' | 'MEDIUM' | 'HIGH'
  subscriptionPortions: number
  suggestedPortions: number
  quota: number
  soldToday: number
  remaining: number
}

export interface AiTopItem {
  title: string
  quantity: number
  revenueCents: number
}

export interface AiReviewInsight {
  id: number
  spuTitle: string
  rating: number
  content: string
  createdAt: string
}

export interface AiDailyBrief {
  date: string
  todayOrders: number
  todayRevenueCents: number
  yesterdayOrders: number
  yesterdayRevenueCents: number
  menuItems: number
  soldPortions: number
  subscriptionPortions: number
  lowStockCount: number
  negativeReviews: number
  averageRating: number
  prepSuggestions: AiPrepSuggestion[]
  topItems: AiTopItem[]
  priorityReviews: AiReviewInsight[]
  summary: string
  aiPolished: boolean
}

export interface AiReviewReply {
  reviewId: number
  draft: string
  aiPolished: boolean
}

export interface AiPoster {
  date: string
  title: string
  lines: string[]
  copyText: string
  aiPolished: boolean
}

export type HealthGoal = 'FAT_LOSS' | 'BALANCED' | 'MUSCLE_GAIN' | 'SUGAR_CONTROL'

export interface HealthProfile {
  configured: boolean
  heightCm: number | null
  weightKg: number | null
  goal: HealthGoal | null
  goalLabel: string | null
  allergens: string[]
  dietTags: string[]
  bmi: number | null
  bmiLabel: string | null
  dailyCalorieTarget: number | null
  mealCalorieTarget: number | null
  dailyProteinTargetGrams: number | null
  mealProteinTargetGrams: number | null
  updatedAt: string | null
}

export interface SaveHealthProfilePayload {
  heightCm: number
  weightKg: number
  goal: HealthGoal
  allergens: string[]
  dietTags: string[]
}

export interface NutritionPlanDish {
  spuId: number
  title: string
  subtitle: string | null
  mainImage: string
  priceCents: number
  calories: number
  proteinGrams: number
  carbsGrams: number
  fatGrams: number
  dietTags: string | null
  goalTags: string | null
  allergens: string[]
  reason: string
}

export interface NutritionPlanDay {
  date: string
  weekday: string
  menuPublished: boolean
  selected: NutritionPlanDish | null
  alternatives: NutritionPlanDish[]
  note: string | null
}

export interface NutritionPlan {
  shopId: number
  shopName: string
  startDate: string
  endDate: string
  goal: HealthGoal
  goalLabel: string
  profileConfigured: boolean
  dailyCalorieTarget: number
  mealCalorieTarget: number
  dailyProteinTargetGrams: number
  mealProteinTargetGrams: number
  mealCarbsTargetGrams: number
  allergens: string[]
  dietTags: string[]
  days: NutritionPlanDay[]
  note: string
}

export interface PlanSubscribeDay {
  date: string
  spuId: number
}

export interface PlanSubscribeResult {
  subscriptions: Subscription[]
  summary: string
  totalPortions: number
}

export type PickupStatus = 'READY' | 'PICKED_UP'

export interface Pickup {
  id: number
  code: string
  pickupDate: string
  pickupSlot: string
  spuId: number | null
  spuTitle: string
  quantity: number
  status: PickupStatus
  statusLabel: string
  source: 'SUBSCRIPTION' | 'ORDER'
  sourceLabel: string
  reference: string
  shopId: number
  shopName: string | null
  pickedUpAt: string | null
}

export interface MerchantPickup {
  id: number
  code: string
  pickupDate: string
  pickupSlot: string
  spuId: number | null
  spuTitle: string
  quantity: number
  status: PickupStatus
  statusLabel: string
  source: 'SUBSCRIPTION' | 'ORDER'
  sourceLabel: string
  reference: string
  userNickname: string
  userPhone: string | null
  pickedUpAt: string | null
  pickedUpByName: string | null
}

export interface PickupSlotInfo {
  slot: string
  capacity: number
  booked: number
  remaining: number
}

export interface MerchantPickupList {
  date: string
  slots: PickupSlotInfo[]
  pickups: MerchantPickup[]
  totalPickups: number
  pendingPickups: number
  pickedPickups: number
  totalPortions: number
  pickedPortions: number
}

export interface NutritionSuggestionItem {
  spuId: number
  title: string
  mainImage: string
  priceCents: number
  defaultSkuId: number | null
  calories: number
  proteinGrams: number
  reason: string
  remaining: number
}

export interface NutritionistRecommendation {
  profileConfigured: boolean
  healthSummary: string
  menuDate: string
  menuPublished: boolean
  mealCalorieTarget: number
  mealProteinTargetGrams: number
  items: NutritionSuggestionItem[]
  totalCalories: number
  totalProteinGrams: number
  summary: string
  aiGenerated: boolean
  disclaimer: string
}

export interface LoginAudit {
  id: number
  username: string
  userId: number | null
  success: boolean
  ip: string | null
  userAgent: string | null
  failureReason: string | null
  createdAt: string
}
