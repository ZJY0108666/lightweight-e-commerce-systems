package com.ec.platform.admin;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.DateRanges;
import com.ec.platform.order.AfterSaleRepository;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.state.OrderStatus;
import com.ec.platform.user.UserRepository;
import org.springframework.data.domain.PageRequest;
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
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class AdminTrendService {

    private static final int DEFAULT_DAYS = 7;
    private static final int MAX_DAYS = 90;
    private static final int TOP_PRODUCT_LIMIT = 5;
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

        Map<LocalDate, long[]> daily = new LinkedHashMap<>();
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            daily.put(date, new long[]{0, 0, 0, 0});
        }

        long totalOrders = 0;
        long totalRevenue = 0;
        for (Object[] row : orderRepository.aggregateDailyOrdersAndRevenue(fromTime, toTime, REVENUE_STATUSES)) {
            LocalDate date = toLocalDate(row[0]);
            long orderCount = toLong(row[1]);
            long dayRevenue = toLong(row[2]);
            long[] bucket = daily.get(date);
            if (bucket != null) {
                bucket[0] += orderCount;
                bucket[1] += dayRevenue;
            }
            totalOrders += orderCount;
            totalRevenue += dayRevenue;
        }

        long totalUsers = 0;
        for (Object[] row : userRepository.aggregateDailyCount(fromTime, toTime)) {
            LocalDate date = toLocalDate(row[0]);
            long userCount = toLong(row[1]);
            long[] bucket = daily.get(date);
            if (bucket != null) {
                bucket[2] += userCount;
            }
            totalUsers += userCount;
        }

        long totalAfterSales = 0;
        for (Object[] row : afterSaleRepository.aggregateDailyCount(fromTime, toTime)) {
            LocalDate date = toLocalDate(row[0]);
            long afterSaleCount = toLong(row[1]);
            long[] bucket = daily.get(date);
            if (bucket != null) {
                bucket[3] += afterSaleCount;
            }
            totalAfterSales += afterSaleCount;
        }

        List<AdminDailyTrendDto> dailyRows = new ArrayList<>();
        daily.forEach((date, values) -> dailyRows.add(
                new AdminDailyTrendDto(date, values[0], values[1], values[2], values[3])));

        List<Object[]> topRows = orderRepository.aggregateTopProducts(
                fromTime, toTime, REVENUE_STATUSES, PageRequest.of(0, TOP_PRODUCT_LIMIT));
        Set<Long> shopIds = topRows.stream()
                .map(row -> toLongObj(row[0]))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> shopNames = shopIds.isEmpty()
                ? Map.of()
                : shopRepository.findAllById(shopIds).stream()
                        .collect(Collectors.toMap(Shop::getId, Shop::getName, (a, b) -> a));

        List<AdminTopProductDto> topProducts = topRows.stream()
                .map(row -> {
                    Long shopId = toLongObj(row[0]);
                    Long spuId = toLongObj(row[1]);
                    String title = row[2] == null ? "" : row[2].toString();
                    long quantity = toLong(row[3]);
                    long revenueCents = toLong(row[4]);
                    return new AdminTopProductDto(spuId, title, shopId, shopNames.get(shopId), quantity, revenueCents);
                })
                .sorted(Comparator.comparingLong(AdminTopProductDto::revenueCents).reversed()
                        .thenComparing(AdminTopProductDto::shopId, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(AdminTopProductDto::title))
                .limit(TOP_PRODUCT_LIMIT)
                .toList();

        return new AdminTrendDto(start, end, totalOrders, totalRevenue, totalUsers, totalAfterSales,
                dailyRows, topProducts);
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate localDate) {
            return localDate;
        }
        if (value instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return LocalDate.parse(value.toString());
    }

    private long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private Long toLongObj(Object value) {
        return value instanceof Number number ? number.longValue() : null;
    }
}
