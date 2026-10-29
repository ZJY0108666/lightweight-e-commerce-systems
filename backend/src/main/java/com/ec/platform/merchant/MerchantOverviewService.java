package com.ec.platform.merchant;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.order.AfterSaleRepository;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.review.ReviewRepository;
import com.ec.platform.state.AfterSaleStatus;
import com.ec.platform.state.OrderStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class MerchantOverviewService {

    private static final Set<AfterSaleStatus> ACTIVE_AFTER_SALE = EnumSet.of(
            AfterSaleStatus.PENDING_MERCHANT_REVIEW,
            AfterSaleStatus.PENDING_BUYER_RETURN,
            AfterSaleStatus.PENDING_MERCHANT_RECEIPT,
            AfterSaleStatus.PENDING_RESHIP,
            AfterSaleStatus.REFUNDING
    );
    private static final List<OrderStatus> REVENUE_STATUSES = List.of(
            OrderStatus.PENDING_SHIPMENT,
            OrderStatus.PENDING_RECEIPT,
            OrderStatus.COMPLETED,
            OrderStatus.AFTER_SALE
    );

    private final OrderRepository orderRepository;
    private final AfterSaleRepository afterSaleRepository;
    private final ReviewRepository reviewRepository;

    public MerchantOverviewService(OrderRepository orderRepository,
                                   AfterSaleRepository afterSaleRepository,
                                   ReviewRepository reviewRepository) {
        this.orderRepository = orderRepository;
        this.afterSaleRepository = afterSaleRepository;
        this.reviewRepository = reviewRepository;
    }

    public MerchantOverviewDto overview() {
        Long shopId = requireShopId();
        return new MerchantOverviewDto(
                orderRepository.countByShopId(shopId),
                orderRepository.countByShopIdAndStatus(shopId, OrderStatus.PENDING_SHIPMENT),
                orderRepository.countByShopIdAndStatus(shopId, OrderStatus.PENDING_RECEIPT),
                orderRepository.countByShopIdAndStatus(shopId, OrderStatus.COMPLETED),
                orderRepository.countByShopIdAndStatus(shopId, OrderStatus.REFUNDED),
                afterSaleRepository.countByShopIdAndStatusIn(shopId, ACTIVE_AFTER_SALE),
                reviewRepository.countByShopId(shopId),
                reviewRepository.countUnrepliedByShopId(shopId),
                orderRepository.sumRevenueByShop(shopId, REVENUE_STATUSES)
        );
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        return shopId;
    }
}
