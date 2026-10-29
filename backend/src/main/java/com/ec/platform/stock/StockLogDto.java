package com.ec.platform.stock;

import java.time.LocalDateTime;

public record StockLogDto(
        Long id,
        Long skuId,
        Long spuId,
        String spuTitle,
        String skuName,
        int beforeStock,
        int afterStock,
        int delta,
        String reason,
        StockChangeSource source,
        String sourceLabel,
        String operatorName,
        LocalDateTime createdAt
) {
    public static StockLogDto from(StockLog log) {
        return new StockLogDto(
                log.getId(),
                log.getSkuId(),
                log.getSpuId(),
                log.getSpuTitle(),
                log.getSkuName(),
                log.getBeforeStock(),
                log.getAfterStock(),
                log.getDelta(),
                log.getReason(),
                log.getSource(),
                log.getSource().getLabel(),
                log.getOperatorName(),
                log.getCreatedAt()
        );
    }
}
