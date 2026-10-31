package com.ec.platform.menu;

import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.SkuRepository;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.order.Order;
import com.ec.platform.order.OrderItem;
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

    public DailyMenuService(DailyMenuRepository dailyMenuRepository,
                            DailyMenuItemRepository dailyMenuItemRepository,
                            SpuRepository spuRepository,
                            SkuRepository skuRepository) {
        this.dailyMenuRepository = dailyMenuRepository;
        this.dailyMenuItemRepository = dailyMenuItemRepository;
        this.spuRepository = spuRepository;
        this.skuRepository = skuRepository;
    }

    @Transactional(readOnly = true)
    public DailyMenuDto publicMenu(LocalDate date) {
        LocalDate menuDate = date == null ? LocalDate.now() : date;
        Optional<DailyMenu> menu = dailyMenuRepository.findByMenuDate(menuDate);
        if (menu.isEmpty() || !menu.get().isPublished()) {
            return new DailyMenuDto(menuDate, null, null, false, false, List.of());
        }
        DailyMenu found = menu.get();
        List<DailyMenuItemDto> items = new ArrayList<>();
        for (DailyMenuItem item : dailyMenuItemRepository.findByMenuIdOrderBySortOrderAscIdAsc(found.getId())) {
            Spu spu = spuRepository.findById(item.getSpuId()).orElse(null);
            if (spu == null || spu.getStatus() != SpuStatus.ON_SALE) {
                continue;
            }
            List<Sku> activeSkus = spu.getSkus().stream().filter(Sku::isActive).toList();
            Sku defaultSku = activeSkus.stream()
                    .filter(sku -> sku.getStock() > 0)
                    .min(Comparator.comparingLong(Sku::getPriceCents))
                    .orElse(activeSkus.isEmpty() ? null : activeSkus.get(0));
            int stock = activeSkus.stream().mapToInt(Sku::getStock).sum();
            int remaining = Math.max(0, item.getQuota() - item.getSoldCount());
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
                    remaining,
                    remaining <= 0 || stock <= 0,
                    stock
            ));
        }
        return new DailyMenuDto(menuDate, found.getCutoffAt(), found.getPickupNote(), true,
                LocalDateTime.now().isAfter(found.getCutoffAt()), items);
    }

    @Transactional(readOnly = true)
    public MerchantDailyMenuDto merchantMenu(LocalDate date) {
        Long shopId = requireShopId();
        LocalDate menuDate = date == null ? LocalDate.now() : date;
        DailyMenu menu = dailyMenuRepository.findByMenuDate(menuDate).orElse(null);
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
                        Math.max(0, item.getQuota() - item.getSoldCount()),
                        item.getSortOrder()
                ));
            }
        }

        List<DailyMenuCandidateDto> candidates = spuRepository
                .findByStatusOrderByIdDesc(SpuStatus.ON_SALE).stream()
                .filter(spu -> spu.getShop().getId().equals(shopId))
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
        Long shopId = requireShopId();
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

        DailyMenu menu = dailyMenuRepository.findByMenuDate(date).orElseGet(() -> {
            DailyMenu created = new DailyMenu();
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
        Set<Long> keep = new HashSet<>();
        for (SaveDailyMenuRequest.Item requestItem : requestItems) {
            Spu spu = spuRepository.findById(requestItem.spuId())
                    .orElseThrow(() -> new BusinessException("商品不存在"));
            if (!spu.getShop().getId().equals(shopId)) {
                throw new BusinessException("只能选择本店商品");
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
            if (item.getSoldCount() > 0 && requestItem.quota() < item.getSoldCount()) {
                throw new BusinessException("「" + spu.getTitle() + "」已售 "
                        + item.getSoldCount() + " 份，份数不能低于已售数量");
            }
            item.setQuota(requestItem.quota());
            item.setSortOrder(requestItem.sortOrder());
            dailyMenuItemRepository.save(item);
            keep.add(spu.getId());
        }
        for (Map.Entry<Long, DailyMenuItem> entry : existing.entrySet()) {
            if (!keep.contains(entry.getKey())) {
                dailyMenuItemRepository.delete(entry.getValue());
            }
        }
        return merchantMenu(date);
    }

    @Transactional(readOnly = true)
    public void assertOrderable(List<OrderItem> orderItems, LocalDateTime now) {
        DailyMenu menu = dailyMenuRepository.findByMenuDate(now.toLocalDate()).orElse(null);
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
        for (OrderItem orderItem : orderItems) {
            DailyMenuItem menuItem = menuItems.get(orderItem.getSpuId());
            if (menuItem == null) {
                continue;
            }
            int remaining = Math.max(0, menuItem.getQuota() - menuItem.getSoldCount());
            if (remaining < orderItem.getQuantity()) {
                throw new BusinessException("今日菜单份数不足：" + orderItem.getSpuTitle()
                        + (remaining == 0 ? " 已售罄" : " 仅剩 " + remaining + " 份"));
            }
        }
    }

    public void reserveForOrder(Order order) {
        if (order.getCreatedAt() == null) {
            return;
        }
        DailyMenu menu = dailyMenuRepository.findByMenuDate(order.getCreatedAt().toLocalDate()).orElse(null);
        if (menu == null || !menu.isPublished()) {
            return;
        }
        for (OrderItem orderItem : order.getItems()) {
            DailyMenuItem menuItem = dailyMenuItemRepository
                    .findByMenuIdAndSpuId(menu.getId(), orderItem.getSpuId()).orElse(null);
            if (menuItem == null) {
                continue;
            }
            int reserved = dailyMenuItemRepository.reserve(menu.getId(), orderItem.getSpuId(),
                    orderItem.getQuantity());
            if (reserved == 0) {
                throw new BusinessException("今日菜单份数不足，请重新下单：" + orderItem.getSpuTitle());
            }
        }
    }

    @Transactional(readOnly = true)
    public Optional<DailyMenu> publishedMenu(LocalDate date) {
        return dailyMenuRepository.findByMenuDate(date).filter(DailyMenu::isPublished);
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException("商家账号未绑定店铺");
        }
        return shopId;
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
