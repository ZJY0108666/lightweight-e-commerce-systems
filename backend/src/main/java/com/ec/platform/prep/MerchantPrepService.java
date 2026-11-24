package com.ec.platform.prep;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.menu.DailyMenu;
import com.ec.platform.menu.DailyMenuItem;
import com.ec.platform.menu.DailyMenuItemRepository;
import com.ec.platform.menu.DailyMenuRepository;
import com.ec.platform.subscription.MealSubscription;
import com.ec.platform.subscription.SubscriptionPortionService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 商家备餐中心：把某一天的「今日菜单已售 + 当天生效订阅」合成备餐单，
 * 再按每款商品的配方乘出采购清单。配方由商家维护，缺配方的商品会单独提示。
 */
@Service
@Transactional
public class MerchantPrepService {

    private static final int PREP_DAYS = 7;
    private static final Comparator<LineKey> LINE_ORDER =
            Comparator.comparing(LineKey::name).thenComparing(LineKey::unit);

    private final DailyMenuRepository dailyMenuRepository;
    private final DailyMenuItemRepository dailyMenuItemRepository;
    private final SpuRepository spuRepository;
    private final SpuIngredientRepository ingredientRepository;
    private final PrepPurchaseListRepository purchaseListRepository;
    private final PrepSnapshotRepository snapshotRepository;
    private final ShopRepository shopRepository;
    private final SubscriptionPortionService subscriptionPortionService;

    public MerchantPrepService(DailyMenuRepository dailyMenuRepository,
                               DailyMenuItemRepository dailyMenuItemRepository,
                               SpuRepository spuRepository,
                               SpuIngredientRepository ingredientRepository,
                               PrepPurchaseListRepository purchaseListRepository,
                               PrepSnapshotRepository snapshotRepository,
                               ShopRepository shopRepository,
                               SubscriptionPortionService subscriptionPortionService) {
        this.dailyMenuRepository = dailyMenuRepository;
        this.dailyMenuItemRepository = dailyMenuItemRepository;
        this.spuRepository = spuRepository;
        this.ingredientRepository = ingredientRepository;
        this.purchaseListRepository = purchaseListRepository;
        this.snapshotRepository = snapshotRepository;
        this.shopRepository = shopRepository;
        this.subscriptionPortionService = subscriptionPortionService;
    }

    @Transactional(readOnly = true)
    public MerchantPrepSummaryDto summary(LocalDate date) {
        Shop shop = requireActiveMerchantShop();
        Long shopId = shop.getId();
        LocalDate target = validateDate(date);

        List<MealSubscription> subscriptions = subscriptionPortionService.activeForDate(shopId, target);
        Map<Long, Integer> subscriptionBySpu = new LinkedHashMap<>();
        Map<Long, TreeMap<String, Integer>> slotsBySpu = new LinkedHashMap<>();
        Map<Long, String> subscriptionTitles = new LinkedHashMap<>();
        TreeMap<String, Integer> slotTotals = new TreeMap<>();
        for (MealSubscription subscription : subscriptions) {
            subscriptionBySpu.merge(subscription.getSpuId(), subscription.getQuantity(), Integer::sum);
            slotsBySpu.computeIfAbsent(subscription.getSpuId(), ignored -> new TreeMap<>())
                    .merge(subscription.getPickupSlot(), subscription.getQuantity(), Integer::sum);
            subscriptionTitles.putIfAbsent(subscription.getSpuId(), subscription.getSpuTitle());
            slotTotals.merge(subscription.getPickupSlot(), subscription.getQuantity(), Integer::sum);
        }

        DailyMenu menu = dailyMenuRepository.findByShopIdAndMenuDate(shopId, target).orElse(null);
        boolean published = menu != null && menu.isPublished();
        LocalDateTime cutoffAt = menu == null ? null : menu.getCutoffAt();
        boolean cutoffPassed = cutoffAt != null && LocalDateTime.now().isAfter(cutoffAt);

        Map<Long, ItemBuilder> builders = new LinkedHashMap<>();
        if (menu != null) {
            int order = 0;
            for (DailyMenuItem item : dailyMenuItemRepository
                    .findByMenuIdOrderBySortOrderAscIdAsc(menu.getId())) {
                Spu spu = spuRepository.findById(item.getSpuId()).orElse(null);
                ItemBuilder builder = new ItemBuilder();
                builder.spuId = item.getSpuId();
                builder.title = spu == null ? "商品已删除" : spu.getTitle();
                builder.mainImage = spu == null || spu.getMainImage() == null ? "" : spu.getMainImage();
                builder.onMenu = true;
                builder.quota = item.getQuota();
                builder.soldCount = item.getSoldCount();
                builder.order = order++;
                builders.put(builder.spuId, builder);
            }
        }
        for (MealSubscription subscription : subscriptions) {
            ItemBuilder builder = builders.get(subscription.getSpuId());
            if (builder == null) {
                Spu spu = spuRepository.findById(subscription.getSpuId()).orElse(null);
                builder = new ItemBuilder();
                builder.spuId = subscription.getSpuId();
                builder.title = spu != null
                        ? spu.getTitle()
                        : subscriptionTitles.getOrDefault(subscription.getSpuId(), "商品已删除");
                builder.mainImage = spu == null || spu.getMainImage() == null ? "" : spu.getMainImage();
                builder.onMenu = false;
                builders.put(builder.spuId, builder);
            }
            builder.subscriptionPortions += subscription.getQuantity();
            builder.slots.putAll(slotsBySpu.getOrDefault(subscription.getSpuId(), new TreeMap<>()));
        }

        List<ItemBuilder> visible = builders.values().stream()
                .filter(builder -> builder.soldCount + builder.subscriptionPortions > 0)
                .sorted(Comparator.comparingInt((ItemBuilder builder) -> builder.order)
                        .thenComparing((ItemBuilder builder) -> builder.title))
                .toList();

        List<Long> spuIds = visible.stream().map(builder -> builder.spuId).toList();
        Map<Long, List<SpuIngredient>> recipes = spuIds.isEmpty()
                ? Map.of()
                : ingredientRepository.findBySpuIdInOrderBySpuIdAscSortOrderAscIdAsc(spuIds)
                        .stream()
                        .collect(Collectors.groupingBy(SpuIngredient::getSpuId,
                                LinkedHashMap::new, Collectors.toList()));

        int subscriptionPortions = 0;
        int soldCount = 0;
        int totalPortions = 0;
        TreeMap<LineKey, BigDecimal> suggestedPurchase = new TreeMap<>(LINE_ORDER);
        List<MerchantPrepItemDto> items = new ArrayList<>();
        List<MissingRecipeDto> missingRecipes = new ArrayList<>();
        for (ItemBuilder builder : visible) {
            int total = builder.soldCount + builder.subscriptionPortions;
            subscriptionPortions += builder.subscriptionPortions;
            soldCount += builder.soldCount;
            totalPortions += total;

            List<SpuIngredient> recipe = recipes.getOrDefault(builder.spuId, List.of());
            if (recipe.isEmpty()) {
                missingRecipes.add(new MissingRecipeDto(builder.spuId, builder.title, total));
            } else {
                for (SpuIngredient ingredient : recipe) {
                    if (ingredient.getQuantityPerPortion() == null) {
                        continue;
                    }
                    BigDecimal quantity = ingredient.getQuantityPerPortion()
                            .multiply(BigDecimal.valueOf(total));
                    suggestedPurchase.merge(new LineKey(ingredient.getName(), ingredient.getUnit()),
                            quantity, BigDecimal::add);
                }
            }

            List<PrepSlotDto> slots = builder.slots.entrySet().stream()
                    .map(entry -> new PrepSlotDto(entry.getKey(), entry.getValue()))
                    .toList();
            items.add(new MerchantPrepItemDto(
                    builder.spuId,
                    builder.title,
                    builder.mainImage,
                    builder.onMenu,
                    builder.quota,
                    builder.soldCount,
                    builder.subscriptionPortions,
                    total,
                    slots,
                    recipe.size()
            ));
        }

        List<PurchaseLineDto> suggestedPurchaseLines = suggestedPurchase.entrySet().stream()
                .map(entry -> new PurchaseLineDto(
                        entry.getKey().name(),
                        entry.getKey().unit(),
                        entry.getValue().setScale(3, RoundingMode.HALF_UP)
                ))
                .toList();

        PrepPurchaseList purchaseList = purchaseListRepository
                .findByShopIdAndPrepDate(shopId, target)
                .orElse(null);
        boolean purchaseCustomized = purchaseList != null;
        List<PurchaseLineDto> purchaseLines = purchaseCustomized
                ? purchaseList.getLines().stream()
                        .map(line -> new PurchaseLineDto(
                                line.getName(), line.getUnit(), line.getQuantity()))
                        .toList()
                : suggestedPurchaseLines;
        String purchaseNote = purchaseCustomized ? purchaseList.getNote() : null;

        PrepSnapshotDto lockedSnapshot = snapshotRepository
                .findByShopIdAndPrepDate(shopId, target)
                .map(this::toSnapshotDto)
                .orElse(null);

        List<PrepSlotDto> slotSummary = slotTotals.entrySet().stream()
                .map(entry -> new PrepSlotDto(entry.getKey(), entry.getValue()))
                .toList();

        return new MerchantPrepSummaryDto(
                target,
                shop.getName(),
                LocalDateTime.now(),
                published,
                cutoffAt,
                cutoffPassed,
                subscriptionPortions,
                soldCount,
                totalPortions,
                slotSummary,
                items,
                suggestedPurchaseLines,
                purchaseLines,
                purchaseCustomized,
                purchaseNote,
                lockedSnapshot,
                missingRecipes
        );
    }

    @Transactional(readOnly = true)
    public List<IngredientDto> ingredients(Long spuId) {
        Shop shop = requireActiveMerchantShop();
        requireOwnedSpu(shop.getId(), spuId);
        return ingredientRepository.findBySpuIdOrderBySortOrderAscIdAsc(spuId).stream()
                .map(this::toDto)
                .toList();
    }

    public List<IngredientDto> saveIngredients(Long spuId, SaveIngredientsRequest request) {
        Shop shop = requireActiveMerchantShop();
        requireOwnedSpu(shop.getId(), spuId);
        List<IngredientItem> items = request == null || request.items() == null
                ? List.of()
                : request.items();

        Set<LineKey> seen = new HashSet<>();
        List<SpuIngredient> rows = new ArrayList<>();
        int sortOrder = 0;
        for (IngredientItem item : items) {
            String name = item.name() == null ? "" : item.name().trim();
            String unit = item.unit() == null ? "" : item.unit().trim();
            if (name.isEmpty() || unit.isEmpty()) {
                throw new BusinessException("原料名称和单位不能为空");
            }
            if (item.quantityPerPortion() == null
                    || item.quantityPerPortion().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("每份用量必须大于 0");
            }
            LineKey duplicateKey = new LineKey(
                    name.toLowerCase(Locale.ROOT), unit.toLowerCase(Locale.ROOT));
            if (!seen.add(duplicateKey)) {
                throw new BusinessException("配方中存在重复原料：" + name);
            }
            SpuIngredient row = new SpuIngredient();
            row.setSpuId(spuId);
            row.setName(name);
            row.setQuantityPerPortion(item.quantityPerPortion()
                    .setScale(3, RoundingMode.HALF_UP));
            row.setUnit(unit);
            row.setSortOrder(sortOrder++);
            rows.add(row);
        }

        ingredientRepository.deleteBySpuId(spuId);
        List<SpuIngredient> saved = ingredientRepository.saveAll(rows);
        return saved.stream().map(this::toDto).toList();
    }

    public MerchantPrepSummaryDto savePurchase(SavePurchaseRequest request) {
        Shop shop = requireActiveMerchantShop();
        LocalDate target = validateDate(request == null ? null : request.date());
        List<PurchaseItem> items = request == null || request.items() == null
                ? List.of()
                : request.items();
        String note = request == null || request.note() == null ? null : request.note().trim();
        if (note != null && note.isEmpty()) {
            note = null;
        }

        Set<LineKey> seen = new HashSet<>();
        List<PrepPurchaseLine> lines = new ArrayList<>();
        int sortOrder = 0;
        for (PurchaseItem item : items) {
            String name = item.name() == null ? "" : item.name().trim();
            String unit = item.unit() == null ? "" : item.unit().trim();
            if (name.isEmpty() || unit.isEmpty()) {
                throw new BusinessException("原料名称和单位不能为空");
            }
            if (item.quantity() == null || item.quantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("采购用量必须大于 0");
            }
            LineKey duplicateKey = new LineKey(
                    name.toLowerCase(Locale.ROOT), unit.toLowerCase(Locale.ROOT));
            if (!seen.add(duplicateKey)) {
                throw new BusinessException("采购单中存在重复原料：" + name);
            }
            PrepPurchaseLine line = new PrepPurchaseLine();
            line.setName(name);
            line.setUnit(unit);
            line.setQuantity(item.quantity().setScale(3, RoundingMode.HALF_UP));
            line.setSortOrder(sortOrder++);
            lines.add(line);
        }

        purchaseListRepository.findByShopIdAndPrepDate(shop.getId(), target)
                .ifPresent(existing -> {
                    purchaseListRepository.delete(existing);
                    purchaseListRepository.flush();
                });
        PrepPurchaseList list = new PrepPurchaseList();
        list.setShopId(shop.getId());
        list.setPrepDate(target);
        list.setNote(note);
        for (PrepPurchaseLine line : lines) {
            list.addLine(line);
        }
        purchaseListRepository.saveAndFlush(list);
        return summary(target);
    }

    public MerchantPrepSummaryDto lockSnapshot(LocalDate date) {
        Shop shop = requireActiveMerchantShop();
        LocalDate target = validateDate(date);
        MerchantPrepSummaryDto live = summary(target);

        snapshotRepository.findByShopIdAndPrepDate(shop.getId(), target)
                .ifPresent(existing -> {
                    snapshotRepository.delete(existing);
                    snapshotRepository.flush();
                });

        PrepSnapshot snapshot = new PrepSnapshot();
        snapshot.setShopId(shop.getId());
        snapshot.setPrepDate(target);
        snapshot.setCutoffAt(live.cutoffAt());
        snapshot.setSubscriptionPortions(live.subscriptionPortions());
        snapshot.setSoldCount(live.soldCount());
        snapshot.setTotalPortions(live.totalPortions());
        snapshot.setPurchaseNote(live.purchaseNote());
        snapshot.setLockedAt(LocalDateTime.now());
        snapshot.setLockedBy(SecurityUtils.currentUserId());
        snapshot.setLockedByName(SecurityUtils.currentNicknameOrSystem());

        int itemOrder = 0;
        for (MerchantPrepItemDto item : live.items()) {
            PrepSnapshotItem row = new PrepSnapshotItem();
            row.setSpuId(item.spuId());
            row.setTitle(item.title());
            row.setMainImage(item.mainImage());
            row.setOnMenu(item.onMenu());
            row.setSoldCount(item.soldCount());
            row.setSubscriptionPortions(item.subscriptionPortions());
            row.setTotalPortions(item.totalPortions());
            row.setSlotsText(item.slots().stream()
                    .map(slot -> slot.slot() + "×" + slot.portions())
                    .collect(Collectors.joining(" / ")));
            row.setSortOrder(itemOrder++);
            snapshot.addItem(row);
        }
        int lineOrder = 0;
        for (PurchaseLineDto line : live.purchaseLines()) {
            PrepSnapshotLine row = new PrepSnapshotLine();
            row.setName(line.name());
            row.setUnit(line.unit());
            row.setQuantity(line.quantity().setScale(3, RoundingMode.HALF_UP));
            row.setSortOrder(lineOrder++);
            snapshot.addLine(row);
        }
        snapshotRepository.saveAndFlush(snapshot);
        return summary(target);
    }

    public MerchantPrepSummaryDto resetPurchase(LocalDate date) {
        Shop shop = requireActiveMerchantShop();
        LocalDate target = validateDate(date);
        purchaseListRepository.findByShopIdAndPrepDate(shop.getId(), target)
                .ifPresent(existing -> {
                    purchaseListRepository.delete(existing);
                    purchaseListRepository.flush();
                });
        return summary(target);
    }

    private LocalDate validateDate(LocalDate date) {
        LocalDate today = LocalDate.now();
        LocalDate target = date == null ? today : date;
        if (target.isBefore(today) || target.isAfter(today.plusDays(PREP_DAYS))) {
            throw new BusinessException("只能查看今天起 7 天内的备餐");
        }
        return target;
    }

    private PrepSnapshotDto toSnapshotDto(PrepSnapshot snapshot) {
        List<PrepSnapshotItemDto> items = snapshot.getItems().stream()
                .map(item -> new PrepSnapshotItemDto(
                        item.getSpuId(),
                        item.getTitle(),
                        item.getMainImage(),
                        item.isOnMenu(),
                        item.getSoldCount(),
                        item.getSubscriptionPortions(),
                        item.getTotalPortions(),
                        item.getSlotsText()))
                .toList();
        List<PurchaseLineDto> lines = snapshot.getLines().stream()
                .map(line -> new PurchaseLineDto(
                        line.getName(), line.getUnit(), line.getQuantity()))
                .toList();
        return new PrepSnapshotDto(
                snapshot.getId(),
                snapshot.getLockedAt(),
                snapshot.getLockedByName(),
                snapshot.getCutoffAt(),
                snapshot.getSubscriptionPortions(),
                snapshot.getSoldCount(),
                snapshot.getTotalPortions(),
                snapshot.getPurchaseNote(),
                items,
                lines
        );
    }

    private IngredientDto toDto(SpuIngredient ingredient) {
        return new IngredientDto(
                ingredient.getId(),
                ingredient.getName(),
                ingredient.getQuantityPerPortion(),
                ingredient.getUnit(),
                ingredient.getSortOrder()
        );
    }

    private Spu requireOwnedSpu(Long shopId, Long spuId) {
        Spu spu = spuRepository.findById(spuId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品不存在"));
        if (!spu.getShop().getId().equals(shopId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "商品不存在");
        }
        return spu;
    }

    private Shop requireActiveMerchantShop() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "店铺不存在"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "店铺已停用");
        }
        return shop;
    }

    private record LineKey(String name, String unit) {
    }

    private static final class ItemBuilder {
        private Long spuId;
        private String title;
        private String mainImage;
        private boolean onMenu;
        private Integer quota;
        private int soldCount;
        private int subscriptionPortions;
        private int order = Integer.MAX_VALUE;
        private final TreeMap<String, Integer> slots = new TreeMap<>();
    }
}
