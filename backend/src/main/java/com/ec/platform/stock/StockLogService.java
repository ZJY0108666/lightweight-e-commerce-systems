package com.ec.platform.stock;

import com.ec.platform.catalog.Sku;
import com.ec.platform.common.PageResult;
import com.ec.platform.common.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class StockLogService {

    private final StockLogRepository stockLogRepository;

    public StockLogService(StockLogRepository stockLogRepository) {
        this.stockLogRepository = stockLogRepository;
    }

    public void record(Sku sku, int beforeStock, int afterStock, StockChangeSource source, String reason) {
        record(sku, beforeStock, afterStock, source, reason, SecurityUtils.currentNicknameOrSystem());
    }

    public void record(Sku sku, int beforeStock, int afterStock, StockChangeSource source,
                       String reason, String operatorName) {
        StockLog log = new StockLog();
        log.setSkuId(sku.getId());
        log.setSpuId(sku.getSpu().getId());
        log.setShopId(sku.getSpu().getShop().getId());
        log.setSpuTitle(sku.getSpu().getTitle());
        log.setSkuName(sku.getName());
        log.setBeforeStock(beforeStock);
        log.setAfterStock(afterStock);
        log.setDelta(afterStock - beforeStock);
        log.setReason(reason);
        log.setSource(source);
        log.setOperatorUserId(SecurityUtils.currentUserOrNull() == null
                ? null : SecurityUtils.currentUserId());
        log.setOperatorName(operatorName);
        stockLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public PageResult<StockLogDto> listForMerchant(Long shopId, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<StockLog> result = stockLogRepository.findByShopIdOrderByCreatedAtDesc(shopId, pageable);
        return PageResult.of(result.map(StockLogDto::from).getContent(), result.getTotalElements(), safePage, safeSize);
    }
}
