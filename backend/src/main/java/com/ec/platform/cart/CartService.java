package com.ec.platform.cart;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.SkuRepository;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final SkuRepository skuRepository;
    private final ShopRepository shopRepository;

    public CartService(CartItemRepository cartItemRepository, SkuRepository skuRepository,
                       ShopRepository shopRepository) {
        this.cartItemRepository = cartItemRepository;
        this.skuRepository = skuRepository;
        this.shopRepository = shopRepository;
    }

    @Transactional(readOnly = true)
    public List<CartItemDto> list() {
        Long userId = SecurityUtils.currentUserId();
        List<CartItem> items = cartItemRepository.findByUserIdOrderByIdDesc(userId);
        if (items.isEmpty()) {
            return List.of();
        }
        Set<Long> shopIds = items.stream()
                .map(item -> item.getSku().getSpu().getShop().getId())
                .collect(Collectors.toSet());
        Map<Long, Shop> shopsById = shopRepository.findAllById(shopIds).stream()
                .collect(Collectors.toMap(Shop::getId, Function.identity(), (a, b) -> a));
        return items.stream()
                .map(item -> toDto(item, shopsById.get(item.getSku().getSpu().getShop().getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public long count() {
        return cartItemRepository.findByUserIdOrderByIdDesc(SecurityUtils.currentUserId())
                .stream()
                .mapToLong(CartItem::getQuantity)
                .sum();
    }

    public CartItemDto add(AddCartRequest request) {
        Long userId = SecurityUtils.currentUserId();
        Sku sku = skuRepository.findByIdAndActiveTrue(request.skuId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品规格不存在或已下架"));
        Spu spu = sku.getSpu();
        if (spu.getStatus() != SpuStatus.ON_SALE) {
            throw new BusinessException("商品已下架");
        }
        if (!isShopActive(spu)) {
            throw new BusinessException("店铺已停用，无法加入购物车");
        }
        if (sku.getStock() <= 0) {
            throw new BusinessException("该规格已售罄");
        }

        CartItem item = cartItemRepository.findByUserIdAndSkuId(userId, sku.getId())
                .orElseGet(() -> {
                    CartItem created = new CartItem();
                    created.setUserId(userId);
                    created.setSku(sku);
                    created.setQuantity(0);
                    return created;
                });

        int newQuantity = item.getQuantity() + request.quantity();
        if (newQuantity > 99) {
            throw new BusinessException("单件商品最多 99 件");
        }
        if (newQuantity > sku.getStock()) {
            throw new BusinessException("库存不足，当前仅剩 " + sku.getStock() + " 件");
        }
        item.setQuantity(newQuantity);
        cartItemRepository.save(item);
        return toDto(item);
    }

    public CartItemDto update(Long id, UpdateCartRequest request) {
        Long userId = SecurityUtils.currentUserId();
        CartItem item = cartItemRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "购物车条目不存在"));
        Sku sku = item.getSku();
        if (!sku.isActive() || sku.getSpu().getStatus() != SpuStatus.ON_SALE) {
            throw new BusinessException("商品已失效，请移除后重试");
        }
        if (request.quantity() > sku.getStock()) {
            throw new BusinessException("库存不足，当前仅剩 " + sku.getStock() + " 件");
        }
        item.setQuantity(request.quantity());
        cartItemRepository.save(item);
        return toDto(item);
    }

    public void remove(Long id) {
        Long userId = SecurityUtils.currentUserId();
        CartItem item = cartItemRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "购物车条目不存在"));
        cartItemRepository.delete(item);
    }

    private CartItemDto toDto(CartItem item) {
        Shop shop = shopRepository.findById(item.getSku().getSpu().getShop().getId()).orElse(null);
        return toDto(item, shop);
    }

    private CartItemDto toDto(CartItem item, Shop shop) {
        Sku sku = item.getSku();
        Spu spu = sku.getSpu();
        boolean shopActive = shop != null && shop.getStatus() == ShopStatus.ACTIVE;
        boolean valid = sku.isActive() && spu.getStatus() == SpuStatus.ON_SALE && shopActive;
        String invalidReason = !sku.isActive() ? "规格已下架"
                : spu.getStatus() != SpuStatus.ON_SALE ? "商品已下架"
                : !shopActive ? "店铺已停用" : null;
        return new CartItemDto(
                item.getId(),
                sku.getId(),
                spu.getId(),
                spu.getShop().getId(),
                spu.getShop().getName(),
                shopActive,
                spu.getTitle(),
                sku.getName(),
                spu.getMainImage(),
                sku.getPriceCents(),
                item.getQuantity(),
                sku.getStock(),
                valid,
                invalidReason,
                sku.getPriceCents() * item.getQuantity(),
                spu.getCalories()
        );
    }

    private boolean isShopActive(Spu spu) {
        Shop shop = shopRepository.findById(spu.getShop().getId()).orElse(null);
        return shop != null && shop.getStatus() == ShopStatus.ACTIVE;
    }
}
