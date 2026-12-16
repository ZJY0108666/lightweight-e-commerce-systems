package com.ec.platform.menu;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.SkuRepository;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.order.Order;
import com.ec.platform.order.OrderItem;
import com.ec.platform.subscription.SubscriptionPortionService;
import jakarta.persistence.EntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional
public class DailyMenuService {

    private final DailyMenuRepository dailyMenuRepository;
    private final DailyMenuItemRepository dailyMenuItemRepository;
    private final SpuRepository spuRepository;
    private final SkuRepository skuRepository;
    private final SubscriptionPortionService subscriptionPortionService;
    private final ShopRepository shopRepository;
    private final EntityManager entityManager;

    public DailyMenuService(DailyMenuRepository dailyMenuRepository,
                            DailyMenuItemRepository dailyMenuItemRepository,
                            SpuRepository spuRepository,
                            SkuRepository skuRepository,
                            SubscriptionPortionService subscriptionPortionService,
                            ShopRepository shopRepository,
                            EntityManager entityManager) {
        this.dailyMenuRepository = dailyMenuRepository;
        this.dailyMenuItemRepository = dailyMenuItemRepository;
        this.spuRepository = spuRepository;
        this.skuRepository = skuRepository;
        this.subscriptionPortionService = subscriptionPortionService;
        this.shopRepository = shopRepository;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public DailyMenuDto publicMenu(LocalDate date) {
        Shop shop = shopRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"));
        return publicMenu(shop.getId(), date);
    }

    @Transactional(readOnly = true)
    public DailyMenuDto publicMenu(Long shopId, LocalDate date) {
        requireActiveShop(shopId);
        LocalDate menuDate = date == null ? LocalDate.now() : date;
        Optional<DailyMenu> menu = dailyMenuRepository.findByShopIdAndMenuDate(shopId, menuDate);
        if (menu.isEmpty() || !menu.get().isPublished()) {
            return new DailyMenuDto(menuDate, null, null, false, false, List.of());
        }
        DailyMenu found = menu.get();
        Map<Long, Integer> reservedBySpu = subscriptionPortionService.portionsBySpu(shopId, menuDate);
        List<DailyMenuItemDto> items = new ArrayList<>();
        for (DailyMenuItem item : dailyMenuItemRepository.findByMenuIdOrderBySortOrderAscIdAsc(found.getId())) {
            Spu spu = spuRepository.findById(item.getSpuId()).orElse(null);
            if (spu == null || spu.getStatus() != SpuStatus.ON_SALE
                    || !spu.getShop().getId().equals(shopId)) {
                continue;
            }
            List<Sku> activeSkus = spu.getSkus().stream().filter(Sku::isActive).toList();
            Sku defaultSku = activeSkus.stream()
                    .filter(sku -> sku.getStock() > 0)
                    .min(Comparator.comparingLong(Sku::getPriceCents))
                    .orElse(activeSkus.isEmpty() ? null : activeSkus.get(0));
            int stock = activeSkus.stream().mapToInt(Sku::getStock).sum();
            int subscriptionPortions = reservedBySpu.getOrDefault(spu.getId(), 0);
            int remaining = Math.max(0,
                    item.getQuota() - item.getSoldCount() - subscriptionPortions);
            items.add(new DailyMenuItemDto(
                    spu.getId(),
                    spu.getTitle(),
                    spu.getSubtitle(),
                    spu.getMainImage(),
                    defaultSku == null ? 0 : defaultSku.getPriceCents(),
                    defaultSku == null ? null : defaultSku.getId(),
                    spu.getCalories(),
                    spu.getProteinGrams(),
                    spu.getDietTags(),
                    spu.getGoalTags(),
                    item.getQuota(),
                    item.getSoldCount(),
                    subscriptionPortions,
                    remaining,
                    remaining <= 0 || stock <= 0,
                    stock,
                    spu.getAllergens()
            ));
        }
        return new DailyMenuDto(menuDate, found.getCutoffAt(), found.getPickupNote(), true,
                LocalDateTime.now().isAfter(found.getCutoffAt()), items);
    }

    @Transactional(readOnly = true)
    public MerchantDailyMenuDto merchantMenu(LocalDate date) {
        Long shopId = requireActiveMerchantShop();
        LocalDate menuDate = date == null ? LocalDate.now() : date;
        DailyMenu menu = dailyMenuRepository.findByShopIdAndMenuDate(shopId, menuDate).orElse(null);
        Map<Long, Integer> reservedBySpu = subscriptionPortionService.portionsBySpu(shopId, menuDate);
        Map<Long, DailyMenuItem> itemsBySpu = new LinkedHashMap<>();
        List<MerchantDailyMenuItemDto> items = new ArrayList<>();
        if (menu != null) {
            for (DailyMenuItem item : dailyMenuItemRepository.findByMenuIdOrderBySortOrderAscIdAsc(menu.getId())) {
                itemsBySpu.put(item.getSpuId(), item);
                Spu spu = spuRepository.findById(item.getSpuId()).orElse(null);
                items.add(new MerchantDailyMenuItemDto(
                        item.getId(),
                        item.getSpuId(),
                        spu == null ? "（商品已删除）" : spu.getTitle(),
                        spu == null ? "" : spu.getMainImage(),
                        spu == null ? 0 : minPrice(spu),
                        item.getQuota(),
                        item.getSoldCount(),
                        reservedBySpu.getOrDefault(item.getSpuId(), 0),
                        Math.max(0, item.getQuota() - item.getSoldCount()
                                - reservedBySpu.getOrDefault(item.getSpuId(), 0)),
                        item.getSortOrder()
                ));
            }
        }

        List<DailyMenuCandidateDto> candidates = spuRepository
                .findByShopIdAndStatusOrderByIdDesc(shopId, SpuStatus.ON_SALE).stream()
                .map(spu -> {
                    DailyMenuItem selected = itemsBySpu.get(spu.getId());
                    return new DailyMenuCandidateDto(
                            spu.getId(),
                            spu.getTitle(),
                            spu.getMainImage(),
                            minPrice(spu),
                            spu.getCalories(),
                            spu.getProteinGrams(),
                            spu.getDietTags(),
                            spu.getGoalTags(),
                            totalStock(spu),
                            selected != null,
                            selected == null ? 0 : selected.getQuota()
                    );
                })
                .toList();

        LocalDateTime cutoff = menu == null
                ? menuDate.atTime(11, 30)
                : menu.getCutoffAt();
        return new MerchantDailyMenuDto(menuDate, cutoff,
                menu == null ? "" : menu.getPickupNote(), menu != null && menu.isPublished(),
                items, candidates);
    }

    public MerchantDailyMenuDto save(SaveDailyMenuRequest request) {
        Long shopId = requireActiveMerchantShop();
        LocalDate date = request.date();
        if (date.isBefore(LocalDate.now()) || date.isAfter(LocalDate.now().plusDays(7))) {
            throw new BusinessException("只能维护今天起 7 天内的菜单");
        }
        List<SaveDailyMenuRequest.Item> requestItems =
                request.items() == null ? List.of() : request.items();
        if (request.published() && requestItems.isEmpty()) {
            throw new BusinessException("发布菜单至少需要选择一款商品");
        }
        Set<Long> seen = new HashSet<>();
        for (SaveDailyMenuRequest.Item item : requestItems) {
            if (!seen.add(item.spuId())) {
                throw new BusinessException("菜单中存在重复商品");
            }
        }

        DailyMenu menu = dailyMenuRepository.findByShopIdAndMenuDate(shopId, date).orElseGet(() -> {
            DailyMenu created = new DailyMenu();
            created.setShopId(shopId);
            created.setMenuDate(date);
            return created;
        });
        menu.setCutoffAt(request.cutoffAt());
        menu.setPickupNote(request.pickupNote() == null || request.pickupNote().isBlank()
                ? null : request.pickupNote().trim());
        menu.setPublished(request.published());
        DailyMenu saved = dailyMenuRepository.save(menu);

        Map<Long, DailyMenuItem> existing = new LinkedHashMap<>();
        for (DailyMenuItem item : dailyMenuItemRepository.findByMenuIdOrderBySortOrderAscIdAsc(saved.getId())) {
            existing.put(item.getSpuId(), item);
        }
        Map<Long, Integer> reservedBySpu = subscriptionPortionService.portionsBySpu(shopId, date);
        Set<Long> keep = new HashSet<>();
        for (SaveDailyMenuRequest.Item requestItem : requestItems) {
            Spu spu = spuRepository.findById(requestItem.spuId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品不存在"));
            if (!spu.getShop().getId().equals(shopId)) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "商品不存在");
            }
            if (spu.getStatus() != SpuStatus.ON_SALE) {
                throw new BusinessException("只能选择在售商品：" + spu.getTitle());
            }
            int stock = totalStock(spu);
            if (stock <= 0) {
                throw new BusinessException("「" + spu.getTitle() + "」当前无库存，不能加入今日菜单");
            }
            if (requestItem.quota() > stock) {
                throw new BusinessException("「" + spu.getTitle() + "」份数不能超过当前库存 "
                        + stock + " 份");
            }
            DailyMenuItem item = existing.getOrDefault(spu.getId(), new DailyMenuItem());
            item.setMenuId(saved.getId());
            item.setSpuId(spu.getId());
            int reserved = reservedBySpu.getOrDefault(spu.getId(), 0);
            if (requestItem.quota() < item.getSoldCount() + reserved) {
                throw new BusinessException("「" + spu.getTitle() + "」已售 "
                        + item.getSoldCount() + " 份、订阅预留 " + reserved
                        + " 份，份数不能低于 " + (item.getSoldCount() + reserved));
            }
            item.setQuota(requestItem.quota());
            item.setSortOrder(requestItem.sortOrder());
            dailyMenuItemRepository.save(item);
            keep.add(spu.getId());
        }
        for (Map.Entry<Long, DailyMenuItem> entry : existing.entrySet()) {
            if (!keep.contains(entry.getKey())) {
                Spu removed = spuRepository.findById(entry.getKey()).orElse(null);
                // 已下架/已删除商品不在商家编辑候选中；保留其历史菜单项，避免保存时静默删除。
                if (removed == null || removed.getStatus() != SpuStatus.ON_SALE) {
                    continue;
                }
                if (reservedBySpu.getOrDefault(entry.getKey(), 0) > 0) {
                    throw new BusinessException("「"
                            + removed.getTitle()
                            + "」有订阅预留，不能从当天菜单移除");
                }
                dailyMenuItemRepository.delete(entry.getValue());
            }
        }
        return merchantMenu(date);
    }

    @Transactional(readOnly = true)
    public void assertOrderable(Long shopId, List<OrderItem> orderItems, LocalDateTime now) {
        requireActiveShop(shopId);
        DailyMenu menu = dailyMenuRepository
                .findByShopIdAndMenuDate(shopId, now.toLocalDate()).orElse(null);
        if (menu == null || !menu.isPublished()) {
            return;
        }
        Map<Long, DailyMenuItem> menuItems = new LinkedHashMap<>();
        for (DailyMenuItem item : dailyMenuItemRepository.findByMenuIdOrderBySortOrderAscIdAsc(menu.getId())) {
            menuItems.put(item.getSpuId(), item);
        }
        boolean menuOrder = orderItems.stream().anyMatch(item -> menuItems.containsKey(item.getSpuId()));
        if (!menuOrder) {
            return;
        }
        if (now.isAfter(menu.getCutoffAt())) {
            throw new BusinessException("今日菜单已截单，请明天再来");
        }
        Map<Long, Integer> reservedBySpu = subscriptionPortionService.portionsBySpu(shopId, now.toLocalDate());
        for (OrderItem orderItem : orderItems) {
            DailyMenuItem menuItem = menuItems.get(orderItem.getSpuId());
            if (menuItem == null) {
                continue;
            }
            int reserved = reservedBySpu.getOrDefault(orderItem.getSpuId(), 0);
            int remaining = Math.max(0,
                    menuItem.getQuota() - menuItem.getSoldCount() - reserved);
            if (remaining < orderItem.getQuantity()) {
                throw new BusinessException("今日菜单份数不足：" + orderItem.getSpuTitle()
                        + (remaining == 0 ? " 已售罄" : " 仅剩 " + remaining + " 份")
                        + (reserved > 0 ? "（含订阅预留）" : ""));
            }
        }
    }

    public void reserveForOrder(Order order) {
        if (order.getCreatedAt() == null || order.getShopId() == null) {
            return;
        }
        Long shopId = order.getShopId();
        DailyMenu menu = dailyMenuRepository
                .findByShopIdAndMenuDate(shopId, order.getCreatedAt().toLocalDate()).orElse(null);
        if (menu == null || !menu.isPublished()) {
            return;
        }
        Map<Long, Integer> reservedBySpu = subscriptionPortionService.portionsBySpu(shopId, order.getCreatedAt().toLocalDate());
        for (OrderItem orderItem : order.getItems()) {
            DailyMenuItem menuItem = dailyMenuItemRepository
                    .findByMenuIdAndSpuId(menu.getId(), orderItem.getSpuId()).orElse(null);
            if (menuItem == null) {
                continue;
            }
            int reserved = reservedBySpu.getOrDefault(orderItem.getSpuId(), 0);
            int updated = dailyMenuItemRepository.reserve(menu.getId(), orderItem.getSpuId(),
                    orderItem.getQuantity(), reserved);
            if (updated == 0) {
                throw new BusinessException("今日菜单份数不足，请重新下单：" + orderItem.getSpuTitle());
            }
            entityManager.refresh(menuItem);
        }
    }

    public void releaseForOrder(Order order) {
        if (order.getCreatedAt() == null || order.getShopId() == null) {
            return;
        }
        DailyMenu menu = dailyMenuRepository
                .findByShopIdAndMenuDate(order.getShopId(), order.getCreatedAt().toLocalDate())
                .orElse(null);
        if (menu == null || !menu.isPublished()) {
            return;
        }
        for (OrderItem orderItem : order.getItems()) {
            DailyMenuItem menuItem = dailyMenuItemRepository
                    .findByMenuIdAndSpuId(menu.getId(), orderItem.getSpuId()).orElse(null);
            if (menuItem == null) {
                continue;
            }
            dailyMenuItemRepository.release(menu.getId(), orderItem.getSpuId(), orderItem.getQuantity());
            entityManager.refresh(menuItem);
        }
    }

    @Transactional(readOnly = true)
    public Optional<DailyMenu> publishedMenu(Long shopId, LocalDate date) {
        return dailyMenuRepository.findByShopIdAndMenuDate(shopId, date)
                .filter(DailyMenu::isPublished);
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        return shopId;
    }

    private Long requireActiveMerchantShop() {
        Long shopId = requireShopId();
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "店铺不存在"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "店铺已停用");
        }
        return shopId;
    }

    private Shop requireActiveShop(Long shopId) {
        if (shopId == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在");
        }
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在");
        }
        return shop;
    }

    private long minPrice(Spu spu) {
        return spu.getSkus().stream().filter(Sku::isActive)
                .mapToLong(Sku::getPriceCents).min().orElse(0L);
    }

    private int totalStock(Spu spu) {
        return spu.getSkus().stream().filter(Sku::isActive)
                .mapToInt(Sku::getStock).sum();
    }
}
