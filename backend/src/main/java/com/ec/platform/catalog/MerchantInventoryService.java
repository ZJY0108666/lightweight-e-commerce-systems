package com.ec.platform.catalog;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.stock.StockChangeSource;
import com.ec.platform.stock.StockLogDto;
import com.ec.platform.stock.StockLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MerchantInventoryService {

    private final SkuRepository skuRepository;
    private final StockLogService stockLogService;

    public MerchantInventoryService(SkuRepository skuRepository, StockLogService stockLogService) {
        this.skuRepository = skuRepository;
        this.stockLogService = stockLogService;
    }

    @Transactional(readOnly = true)
    public PageResult<MerchantInventoryDto> list(String keyword, String stockState, int page, int size) {
        Long shopId = requireShopId();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "spu.id"));
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        String normalizedState = normalizeStockState(stockState);
        Page<Sku> result = skuRepository.searchForMerchant(shopId, normalizedKeyword, normalizedState, pageable);
        return PageResult.of(result.map(MerchantInventoryDto::from).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    private String normalizeStockState(String stockState) {
        if (stockState == null || stockState.isBlank()) {
            return null;
        }
        String normalized = stockState.trim().toUpperCase();
        if (!normalized.equals("LOW") && !normalized.equals("OUT")) {
            throw new BusinessException("库存筛选条件不正确");
        }
        return normalized;
    }

    public MerchantInventoryDto adjustStock(Long skuId, UpdateStockRequest request) {
        Long shopId = requireShopId();
        Sku sku = skuRepository.findById(skuId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "SKU 不存在"));
        if (!sku.getSpu().getShop().getId().equals(shopId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "SKU 不存在");
        }
        int before = sku.getStock();
        if (before == request.stock()) {
            throw new BusinessException("库存没有变化，无需调整");
        }
        sku.setStock(request.stock());
        Sku saved = skuRepository.save(sku);
        stockLogService.record(saved, before, request.stock(), StockChangeSource.MANUAL,
                request.reason().trim(), SecurityUtils.currentNicknameOrSystem());
        return MerchantInventoryDto.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResult<StockLogDto> logs(int page, int size) {
        return stockLogService.listForMerchant(requireShopId(), page, size);
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        return shopId;
    }
}
