package com.ec.platform.admin;

import com.ec.platform.audit.AdminAction;
import com.ec.platform.audit.OperationLogService;
import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.catalog.UpdateShopRequest;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.order.AfterSaleRepository;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.state.AfterSaleStatus;
import com.ec.platform.state.OrderStatus;
import com.ec.platform.subscription.MealSubscriptionRepository;
import com.ec.platform.subscription.SubscriptionStatus;
import com.ec.platform.user.Role;
import com.ec.platform.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class AdminShopService {

    private static final List<OrderStatus> OPEN_ORDER_STATUSES = List.of(
            OrderStatus.PENDING_PAYMENT,
            OrderStatus.PENDING_SHIPMENT,
            OrderStatus.PENDING_RECEIPT,
            OrderStatus.AFTER_SALE
    );
    private static final List<AfterSaleStatus> OPEN_AFTER_SALE_STATUSES = List.of(
            AfterSaleStatus.PENDING_MERCHANT_REVIEW,
            AfterSaleStatus.PENDING_BUYER_RETURN,
            AfterSaleStatus.PENDING_MERCHANT_RECEIPT,
            AfterSaleStatus.PENDING_RESHIP,
            AfterSaleStatus.REFUNDING
    );

    private final ShopRepository shopRepository;
    private final UserRepository userRepository;
    // list order: newest shop first, so a newly created shop is visible on page 1
    private final SpuRepository spuRepository;
    private final OrderRepository orderRepository;
    private final AfterSaleRepository afterSaleRepository;
    private final MealSubscriptionRepository mealSubscriptionRepository;
    private final OperationLogService operationLogService;

    public AdminShopService(ShopRepository shopRepository,
                            UserRepository userRepository,
                            SpuRepository spuRepository,
                            OrderRepository orderRepository,
                            AfterSaleRepository afterSaleRepository,
                            MealSubscriptionRepository mealSubscriptionRepository,
                            OperationLogService operationLogService) {
        this.shopRepository = shopRepository;
        this.userRepository = userRepository;
        this.spuRepository = spuRepository;
        this.orderRepository = orderRepository;
        this.afterSaleRepository = afterSaleRepository;
        this.mealSubscriptionRepository = mealSubscriptionRepository;
        this.operationLogService = operationLogService;
    }

    @Transactional(readOnly = true)
    public PageResult<AdminShopDto> list(String status, String keyword, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "id"));
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<Shop> result = shopRepository.searchForAdmin(parseStatus(status), normalizedKeyword, pageable);
        return PageResult.of(result.map(this::toDto).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    public AdminShopDto create(UpdateShopRequest request) {
        Shop shop = new Shop();
        applyFields(shop, request);
        shop.setStatus(ShopStatus.ACTIVE);
        Shop saved = shopRepository.save(shop);
        operationLogService.record(AdminAction.CREATE_SHOP, "SHOP", saved.getId(),
                saved.getName(), "管理员创建店铺");
        return toDto(saved);
    }

    public AdminShopDto update(Long id, UpdateShopRequest request) {
        Shop shop = requireShop(id);
        applyFields(shop, request);
        Shop saved = shopRepository.save(shop);
        operationLogService.record(AdminAction.UPDATE_SHOP, "SHOP", saved.getId(),
                saved.getName(), "管理员编辑店铺资料");
        return toDto(saved);
    }

    public AdminShopDto updateStatus(Long id, UpdateShopStatusRequest request) {
        Shop shop = requireShop(id);
        ShopStatus target = parseStatus(request.status());
        if (target == null) {
            throw new BusinessException("店铺状态不能为空");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (target == ShopStatus.DISABLED && reason.isEmpty()) {
            throw new BusinessException("停用店铺必须填写原因");
        }
        if (target == ShopStatus.DISABLED && shop.getStatus() == ShopStatus.ACTIVE) {
            assertNoOpenTransactions(shop.getId());
        }
        if (shop.getStatus() == target) {
            return toDto(shop);
        }
        shop.setStatus(target);
        shop.setStatusReason(reason.isEmpty() ? null : reason);
        shop.setStatusChangedAt(LocalDateTime.now());
        Shop saved = shopRepository.save(shop);
        operationLogService.record(target == ShopStatus.DISABLED
                        ? AdminAction.DISABLE_SHOP : AdminAction.ENABLE_SHOP,
                "SHOP", saved.getId(), saved.getName(),
                reason.isEmpty() ? "管理员启用店铺" : reason);
        return toDto(saved);
    }

    private void assertNoOpenTransactions(Long shopId) {
        long openOrders = orderRepository.countByShopIdAndStatusIn(shopId, OPEN_ORDER_STATUSES);
        long openAfterSales = afterSaleRepository.countByShopIdAndStatusIn(shopId, OPEN_AFTER_SALE_STATUSES);
        long activeSubscriptions = mealSubscriptionRepository
                .countByShopIdAndStatus(shopId, SubscriptionStatus.ACTIVE);
        if (openOrders > 0 || openAfterSales > 0 || activeSubscriptions > 0) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "店铺存在未完成订单、未关闭售后或生效中订阅，请先处理后再停用");
        }
    }

    private Shop requireShop(Long id) {
        return shopRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"));
    }

    private void applyFields(Shop shop, UpdateShopRequest request) {
        shop.setName(request.name().trim());
        shop.setIntro(trimToNull(request.intro()));
        shop.setContact(trimToNull(request.contact()));
        shop.setReturnAddress(trimToNull(request.returnAddress()));
    }

    private ShopStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return ShopStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("店铺状态不正确");
        }
    }

    private AdminShopDto toDto(Shop shop) {
        long merchantCount = userRepository.findByShopIdAndRole(shop.getId(), Role.MERCHANT).size();
        long productCount = spuRepository.countByShopId(shop.getId());
        return AdminShopDto.from(shop, merchantCount, productCount);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
