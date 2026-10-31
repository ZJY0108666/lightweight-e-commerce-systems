package com.ec.platform.admin;

import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.common.PageResult;
import com.ec.platform.audit.OperationLogDto;
import com.ec.platform.audit.OperationLogService;
import com.ec.platform.order.AfterSaleRepository;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.review.ReviewReportRepository;
import com.ec.platform.review.ReviewReportStatus;
import com.ec.platform.review.ReviewRepository;
import com.ec.platform.state.AfterSaleStatus;
import com.ec.platform.state.OrderStatus;
import com.ec.platform.user.Role;
import com.ec.platform.user.UserRepository;
import com.ec.platform.user.UserStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class AdminOverviewService {

    private static final List<OrderStatus> REVENUE_STATUSES = List.of(
            OrderStatus.PENDING_SHIPMENT,
            OrderStatus.PENDING_RECEIPT,
            OrderStatus.COMPLETED,
            OrderStatus.AFTER_SALE
    );

    private final UserRepository userRepository;
    private final SpuRepository spuRepository;
    private final OrderRepository orderRepository;
    private final AfterSaleRepository afterSaleRepository;
    private final ReviewRepository reviewRepository;
    private final ReviewReportRepository reviewReportRepository;
    private final OperationLogService operationLogService;

    public AdminOverviewService(UserRepository userRepository,
                                SpuRepository spuRepository,
                                OrderRepository orderRepository,
                                AfterSaleRepository afterSaleRepository,
                                ReviewRepository reviewRepository,
                                ReviewReportRepository reviewReportRepository,
                                OperationLogService operationLogService) {
        this.userRepository = userRepository;
        this.spuRepository = spuRepository;
        this.orderRepository = orderRepository;
        this.afterSaleRepository = afterSaleRepository;
        this.reviewRepository = reviewRepository;
        this.reviewReportRepository = reviewReportRepository;
        this.operationLogService = operationLogService;
    }

    public AdminOverviewDto overview() {
        Map<String, Long> ordersByStatus = new LinkedHashMap<>();
        long totalOrders = 0;
        for (OrderStatus status : OrderStatus.values()) {
            long count = orderRepository.countByStatus(status);
            ordersByStatus.put(status.name(), count);
            totalOrders += count;
        }
        Map<String, Long> afterSalesByStatus = new LinkedHashMap<>();
        long totalAfterSales = 0;
        for (AfterSaleStatus status : AfterSaleStatus.values()) {
            long count = afterSaleRepository.countByStatus(status);
            afterSalesByStatus.put(status.name(), count);
            totalAfterSales += count;
        }
        return new AdminOverviewDto(
                userRepository.countByRole(Role.CONSUMER),
                userRepository.countByRole(Role.MERCHANT),
                userRepository.countByStatus(UserStatus.DISABLED),
                spuRepository.countByStatus(SpuStatus.ON_SALE),
                spuRepository.countByStatus(SpuStatus.OFF_SALE),
                spuRepository.countByStatus(SpuStatus.FORCED_OFF),
                totalOrders,
                ordersByStatus,
                totalAfterSales,
                afterSalesByStatus,
                reviewRepository.count(),
                reviewRepository.countByHiddenTrue(),
                reviewReportRepository.countByStatus(ReviewReportStatus.PENDING),
                orderRepository.sumRevenue(REVENUE_STATUSES)
        );
    }

    public PageResult<OperationLogDto> logs(String action, LocalDate from,
                                            LocalDate to, int page, int size) {
        return operationLogService.list(action, from, to, page, size);
    }

    public List<OperationLogDto> logsForExport(String action, LocalDate from, LocalDate to) {
        return operationLogService.listAll(action, from, to, 5000);
    }
}
