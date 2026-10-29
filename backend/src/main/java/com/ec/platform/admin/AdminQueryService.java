package com.ec.platform.admin;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.order.AfterSale;
import com.ec.platform.order.AfterSaleDto;
import com.ec.platform.order.AfterSaleRepository;
import com.ec.platform.order.AfterSaleService;
import com.ec.platform.order.Order;
import com.ec.platform.order.OrderDto;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.order.OrderService;
import com.ec.platform.state.AfterSaleStatus;
import com.ec.platform.state.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class AdminQueryService {

    private final OrderRepository orderRepository;
    private final AfterSaleRepository afterSaleRepository;
    private final OrderService orderService;
    private final AfterSaleService afterSaleService;

    public AdminQueryService(OrderRepository orderRepository,
                             AfterSaleRepository afterSaleRepository,
                             OrderService orderService,
                             AfterSaleService afterSaleService) {
        this.orderRepository = orderRepository;
        this.afterSaleRepository = afterSaleRepository;
        this.orderService = orderService;
        this.afterSaleService = afterSaleService;
    }

    public PageResult<OrderDto> listOrders(String status, String keyword, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Order> result = orderRepository.searchForAdmin(parseOrderStatus(status),
                normalizeKeyword(keyword), pageable);
        return PageResult.of(result.map(orderService::toDto).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    public OrderDto getOrder(String orderNo) {
        Order order = orderRepository.findByOrderNo(orderNo)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        return orderService.toDto(order);
    }

    public PageResult<AfterSaleDto> listAfterSales(String status, String keyword, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<AfterSale> result = afterSaleRepository.searchForAdmin(parseAfterSaleStatus(status),
                normalizeKeyword(keyword), pageable);
        return PageResult.of(result.map(afterSaleService::toDto).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    public AfterSaleDto getAfterSale(String afterSaleNo) {
        AfterSale afterSale = afterSaleRepository.findByAfterSaleNo(afterSaleNo)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在"));
        return afterSaleService.toDto(afterSale);
    }

    private OrderStatus parseOrderStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return OrderStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("订单状态不正确");
        }
    }

    private AfterSaleStatus parseAfterSaleStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return AfterSaleStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("售后状态不正确");
        }
    }

    private String normalizeKeyword(String keyword) {
        return keyword == null || keyword.isBlank() ? null : keyword.trim();
    }
}
