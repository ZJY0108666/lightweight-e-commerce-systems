package com.ec.platform.admin;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.DateRanges;
import com.ec.platform.order.AfterSale;
import com.ec.platform.order.AfterSaleRepository;
import com.ec.platform.order.Order;
import com.ec.platform.order.OrderItem;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.state.OrderStatus;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class AdminTrendService {

    private static final int DEFAULT_DAYS = 7;
    private static final int MAX_DAYS = 90;
    private static final Set<OrderStatus> REVENUE_STATUSES = EnumSet.of(
            OrderStatus.PENDING_SHIPMENT,
            OrderStatus.PENDING_RECEIPT,
            OrderStatus.COMPLETED,
            OrderStatus.AFTER_SALE
    );

    private final OrderRepository orderRepository;
    private final AfterSaleRepository afterSaleRepository;
    private final UserRepository userRepository;
    private final ShopRepository shopRepository;

    public AdminTrendService(OrderRepository orderRepository,
                             AfterSaleRepository afterSaleRepository,
                             UserRepository userRepository,
                             ShopRepository shopRepository) {
        this.orderRepository = orderRepository;
        this.afterSaleRepository = afterSaleRepository;
        this.userRepository = userRepository;
        this.shopRepository = shopRepository;
    }

    public AdminTrendDto trends(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1) : from;
        DateRanges.validate(start, end);
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > MAX_DAYS) {
            throw new BusinessException("趋势区间最多 " + MAX_DAYS + " 天");
        }

        LocalDateTime fromTime = DateRanges.startOfDay(start);
        LocalDateTime toTime = DateRanges.startOfNextDay(end);
        List<Order> orders = orderRepository
                .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(fromTime, toTime);
        List<AfterSale> afterSales = afterSaleRepository
                .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(fromTime, toTime);
        List<User> users = userRepository
                .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(fromTime, toTime);

        Map<LocalDate, long[]> daily = new LinkedHashMap<>();
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            daily.put(date, new long[]{0, 0, 0, 0});
        }

        long revenue = 0;
        Map<String, long[]> productTotals = new LinkedHashMap<>();
        Map<String, Long> productSpuIds = new LinkedHashMap<>();
        Map<String, Long> productShopIds = new LinkedHashMap<>();
        Map<String, String> productTitles = new LinkedHashMap<>();
        for (Order order : orders) {
            long[] row = daily.get(order.getCreatedAt().toLocalDate());
            if (row == null) {
                continue;
            }
            row[0]++;
            if (!REVENUE_STATUSES.contains(order.getStatus())) {
                continue;
            }
            row[1] += order.getTotalCents();
            revenue += order.getTotalCents();
            for (OrderItem item : order.getItems()) {
                String key = order.getShopId() + ":" + item.getSpuId();
                long[] product = productTotals.computeIfAbsent(key, ignored -> new long[]{0, 0});
                product[0] += item.getQuantity();
                product[1] += item.getSubtotalCents();
                productSpuIds.putIfAbsent(key, item.getSpuId());
                productShopIds.putIfAbsent(key, order.getShopId());
                productTitles.putIfAbsent(key, item.getSpuTitle());
            }
        }
        for (AfterSale afterSale : afterSales) {
            long[] row = daily.get(afterSale.getCreatedAt().toLocalDate());
            if (row != null) {
                row[3]++;
            }
        }
        for (User user : users) {
            long[] row = daily.get(user.getCreatedAt().toLocalDate());
            if (row != null) {
                row[2]++;
            }
        }

        List<AdminDailyTrendDto> dailyRows = new ArrayList<>();
        daily.forEach((date, values) -> dailyRows.add(
                new AdminDailyTrendDto(date, values[0], values[1], values[2], values[3])));

        List<AdminTopProductDto> topProducts = productTotals.entrySet().stream()
                .map(entry -> {
                    Long shopId = productShopIds.get(entry.getKey());
                    String shopName = shopRepository.findById(shopId)
                            .map(Shop::getName).orElse(null);
                    return new AdminTopProductDto(
                            productSpuIds.get(entry.getKey()),
                            productTitles.get(entry.getKey()),
                            shopId,
                            shopName,
                            entry.getValue()[0],
                            entry.getValue()[1]);
                })
                .sorted(Comparator.comparingLong(AdminTopProductDto::revenueCents).reversed()
                        .thenComparing(AdminTopProductDto::shopId, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(AdminTopProductDto::title))
                .limit(5)
                .toList();

        return new AdminTrendDto(start, end, orders.size(), revenue, users.size(), afterSales.size(),
                dailyRows, topProducts);
    }
}
