package com.ec.platform.customer;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.message.MessageService;
import com.ec.platform.message.MessageType;
import com.ec.platform.order.Order;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.state.OrderStatus;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class MerchantCustomerService {

    private static final Set<OrderStatus> SPENT_STATUSES = EnumSet.of(
            OrderStatus.PENDING_SHIPMENT,
            OrderStatus.PENDING_RECEIPT,
            OrderStatus.COMPLETED,
            OrderStatus.AFTER_SALE
    );

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final MessageService messageService;

    public MerchantCustomerService(OrderRepository orderRepository,
                                   UserRepository userRepository,
                                   MessageService messageService) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.messageService = messageService;
    }

    @Transactional(readOnly = true)
    public CustomerSegmentListDto segments() {
        Long shopId = requireShopId();
        Map<Long, List<Order>> byUser = new LinkedHashMap<>();
        for (Order order : orderRepository.findByShopId(shopId)) {
            if (SPENT_STATUSES.contains(order.getStatus())) {
                byUser.computeIfAbsent(order.getUserId(), key -> new ArrayList<>()).add(order);
            }
        }
        Map<Long, User> users = new LinkedHashMap<>();
        userRepository.findAllById(byUser.keySet()).forEach(user -> users.put(user.getId(), user));

        LocalDate today = LocalDate.now();
        List<CustomerSegmentDto> customers = new ArrayList<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("NEW", 0L);
        counts.put("REGULAR", 0L);
        counts.put("DORMANT", 0L);
        counts.put("VIP", 0L);

        for (Map.Entry<Long, List<Order>> entry : byUser.entrySet()) {
            List<Order> orders = entry.getValue();
            Order latest = orders.stream()
                    .max(Comparator.comparing(Order::getCreatedAt))
                    .orElseThrow();
            User user = users.get(entry.getKey());
            long spent = orders.stream().mapToLong(Order::getTotalCents).sum();
            long days = ChronoUnit.DAYS.between(latest.getCreatedAt().toLocalDate(), today);
            Segment segment = classify(orders.size(), spent, days);
            counts.merge(segment.name(), 1L, Long::sum);
            customers.add(new CustomerSegmentDto(
                    entry.getKey(),
                    user == null ? "（用户已删除）" : user.getNickname(),
                    latest.getPhone(),
                    orders.size(),
                    spent,
                    latest.getCreatedAt(),
                    Math.max(0, days),
                    segment.name(),
                    segment.label
            ));
        }
        customers.sort(Comparator.comparing(CustomerSegmentDto::lastOrderAt).reversed());
        return new CustomerSegmentListDto(counts, customers);
    }

    public int remind(RemindCustomersRequest request) {
        Long shopId = requireShopId();
        Set<Long> customerIds = new HashSet<>();
        for (Order order : orderRepository.findByShopId(shopId)) {
            customerIds.add(order.getUserId());
        }
        int sent = 0;
        for (Long userId : request.userIds()) {
            if (!customerIds.contains(userId)) {
                continue;
            }
            messageService.sendToUser(userId, MessageType.SYSTEM, "今日菜单已更新",
                    "今天的小店已经备好新鲜菜单，来看看今天吃什么吧。",
                    "/shops/" + shopId + "/menu");
            sent++;
        }
        return sent;
    }

    private Segment classify(int orderCount, long spentCents, long daysSinceLastOrder) {
        if (orderCount >= 5 || spentCents >= 50_000) {
            return Segment.VIP;
        }
        if (daysSinceLastOrder > 30) {
            return Segment.DORMANT;
        }
        if (orderCount >= 2) {
            return Segment.REGULAR;
        }
        return Segment.NEW;
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        return shopId;
    }

    private enum Segment {
        NEW("新客"),
        REGULAR("常客"),
        DORMANT("沉睡客"),
        VIP("高价值");

        private final String label;

        Segment(String label) {
            this.label = label;
        }
    }
}
