package com.ec.platform.pickup;

import com.ec.platform.common.BusinessException;
import com.ec.platform.order.OrderRepository;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDate;

/**
 * 6 位取餐码：同店同一天内，订阅取餐码与订单取餐码统一避免冲突。
 */
@Service
public class PickupCodeGenerator {

    private final SubscriptionPickupRepository subscriptionPickupRepository;
    private final OrderRepository orderRepository;
    private final SecureRandom random = new SecureRandom();

    public PickupCodeGenerator(SubscriptionPickupRepository subscriptionPickupRepository,
                               OrderRepository orderRepository) {
        this.subscriptionPickupRepository = subscriptionPickupRepository;
        this.orderRepository = orderRepository;
    }

    public String generate(Long shopId, LocalDate date) {
        for (int attempt = 0; attempt < 30; attempt++) {
            String code = String.valueOf(100000 + random.nextInt(900000));
            boolean taken = subscriptionPickupRepository
                    .existsByShopIdAndPickupDateAndCode(shopId, date, code)
                    || orderRepository.existsByShopIdAndPickupDateAndPickupCode(shopId, date, code);
            if (!taken) {
                return code;
            }
        }
        throw new BusinessException("取餐码生成失败，请稍后重试");
    }
}
