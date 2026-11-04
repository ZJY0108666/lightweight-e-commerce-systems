package com.ec.platform.favorite;

import com.ec.platform.catalog.CatalogService;
import com.ec.platform.catalog.ProductSummaryDto;
import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class FavoriteService {

    private final FavoriteRepository favoriteRepository;
    private final SpuRepository spuRepository;
    private final CatalogService catalogService;
    private final ShopRepository shopRepository;

    public FavoriteService(FavoriteRepository favoriteRepository,
                           SpuRepository spuRepository,
                           CatalogService catalogService,
                           ShopRepository shopRepository) {
        this.favoriteRepository = favoriteRepository;
        this.spuRepository = spuRepository;
        this.catalogService = catalogService;
        this.shopRepository = shopRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductSummaryDto> list() {
        Long userId = SecurityUtils.currentUserId();
        return favoriteRepository.findByUserIdOrderByIdDesc(userId).stream()
                .map(Favorite::getSpu)
                .map(catalogService::toSummary)
                .toList();
    }

    public ProductSummaryDto add(Long spuId) {
        Long userId = SecurityUtils.currentUserId();
        Spu spu = spuRepository.findByIdAndStatus(spuId, SpuStatus.ON_SALE)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品不存在或已下架"));
        Shop shop = shopRepository.findById(spu.getShop().getId())
                .orElseThrow(() -> new BusinessException("店铺已停用"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException("店铺已停用");
        }
        if (!favoriteRepository.existsByUserIdAndSpuId(userId, spuId)) {
            Favorite favorite = new Favorite();
            favorite.setUserId(userId);
            favorite.setSpu(spu);
            favoriteRepository.save(favorite);
        }
        return catalogService.toSummary(spu);
    }

    public void remove(Long spuId) {
        favoriteRepository.deleteByUserIdAndSpuId(SecurityUtils.currentUserId(), spuId);
    }
}
