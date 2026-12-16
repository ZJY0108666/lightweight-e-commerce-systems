package com.ec.platform.order;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.SkuDto;
import com.ec.platform.catalog.SkuRepository;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.DateRanges;
import com.ec.platform.common.PageResult;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.menu.DailyMenuService;
import com.ec.platform.message.MessageService;
import com.ec.platform.message.MessageType;
import com.ec.platform.state.AfterSaleStateMachine;
import com.ec.platform.stock.StockChangeSource;
import com.ec.platform.stock.StockLogService;
import com.ec.platform.state.AfterSaleStatus;
import com.ec.platform.state.OrderStateMachine;
import com.ec.platform.state.OrderStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@Transactional
public class AfterSaleService {

    private static final DateTimeFormatter NO_TIME =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final AfterSaleRepository afterSaleRepository;
    private final OrderRepository orderRepository;
    private final SkuRepository skuRepository;
    private final ShopRepository shopRepository;
    private final MessageService messageService;
    private final StockLogService stockLogService;
    private final DailyMenuService dailyMenuService;
    private final AfterSaleProperties afterSaleProperties;
    private final TransactionTemplate requiresNewTx;

    public AfterSaleService(AfterSaleRepository afterSaleRepository,
                            OrderRepository orderRepository,
                            SkuRepository skuRepository,
                            ShopRepository shopRepository,
                            MessageService messageService,
                            StockLogService stockLogService,
                            DailyMenuService dailyMenuService,
                            AfterSaleProperties afterSaleProperties,
                            PlatformTransactionManager transactionManager) {
        this.afterSaleRepository = afterSaleRepository;
        this.orderRepository = orderRepository;
        this.skuRepository = skuRepository;
        this.shopRepository = shopRepository;
        this.messageService = messageService;
        this.stockLogService = stockLogService;
        this.dailyMenuService = dailyMenuService;
        this.afterSaleProperties = afterSaleProperties;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public AfterSaleDto apply(String orderNo, ApplyAfterSaleRequest request) {
        Long userId = SecurityUtils.currentUserId();
        Order order = orderRepository.findForUpdateByOrderNo(orderNo)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        if (afterSaleRepository.findByOrderId(order.getId()).isPresent()) {
            throw new BusinessException("该订单已申请过售后，每笔订单最多一次");
        }

        AfterSaleType type = parseType(request.type());
        OrderStatus preStatus = order.getStatus();
        LocalDateTime now = LocalDateTime.now();

        if (preStatus == OrderStatus.PENDING_SHIPMENT) {
            if (type != AfterSaleType.ONLY_REFUND) {
                throw new BusinessException("待发货订单只能申请仅退款");
            }
        } else if (preStatus == OrderStatus.COMPLETED) {
            if (order.getCompletedAt() == null
                    || order.getCompletedAt().plusDays(7).isBefore(now)) {
                throw new BusinessException("已超过订单完成后的 7 天售后申请期限");
            }
        } else if (preStatus == OrderStatus.PENDING_RECEIPT) {
            throw new BusinessException("待收货期间不开放售后，请确认收货后再申请");
        } else {
            throw new BusinessException("当前订单状态不支持申请售后");
        }

        OrderStateMachine.assertTransition(preStatus, OrderStatus.AFTER_SALE);

        AfterSale afterSale = new AfterSale();
        afterSale.setAfterSaleNo(generateAfterSaleNo());
        afterSale.setOrderId(order.getId());
        afterSale.setOrderNo(order.getOrderNo());
        afterSale.setUserId(userId);
        afterSale.setShopId(order.getShopId());
        afterSale.setType(type);
        afterSale.setStatus(AfterSaleStatus.PENDING_MERCHANT_REVIEW);
        afterSale.setPreOrderStatus(preStatus);
        afterSale.setReason(request.reason().trim());
        afterSale.setRefundAmountCents(order.getTotalCents());
        afterSale.setReviewDeadline(now.plusMinutes(afterSaleProperties.getReviewDeadlineMinutes()));

        order.setStatus(OrderStatus.AFTER_SALE);
        orderRepository.save(order);
        AfterSale saved = afterSaleRepository.save(afterSale);
        messageService.sendToShop(order.getShopId(), MessageType.AFTER_SALE, "新的售后申请",
                "订单 " + order.getOrderNo() + " 收到「" + type.getLabel() + "」申请，请及时审核。",
                "/merchant/after-sales");
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public PageResult<AfterSaleDto> listForConsumer(String status, String keyword,
                                                    LocalDate from, LocalDate to,
                                                    int page, int size) {
        Long userId = SecurityUtils.currentUserId();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        DateRanges.validate(from, to);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<AfterSale> result = afterSaleRepository.searchForConsumer(
                userId, parseStatus(status), normalizedKeyword,
                DateRanges.startOfDay(from), DateRanges.startOfNextDay(to), pageable);
        return PageResult.of(toDtos(result.getContent()), result.getTotalElements(), safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public AfterSaleDto detailForConsumer(String afterSaleNo) {
        Long userId = SecurityUtils.currentUserId();
        AfterSale afterSale = afterSaleRepository.findByAfterSaleNoAndUserId(afterSaleNo, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在"));
        return toDto(afterSale);
    }

    @Transactional(readOnly = true)
    public AfterSaleDto findByOrderForConsumer(String orderNo) {
        Long userId = SecurityUtils.currentUserId();
        Order order = orderRepository.findByOrderNoAndUserId(orderNo, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        AfterSale afterSale = afterSaleRepository.findByOrderId(order.getId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "该订单没有售后记录"));
        return toDto(afterSale);
    }

    public AfterSaleDto cancel(String afterSaleNo) {
        Order order = lockOrderByAfterSaleNo(afterSaleNo);
        AfterSale afterSale = consumerForUpdate(afterSaleNo);
        if (afterSale.getStatus() != AfterSaleStatus.PENDING_MERCHANT_REVIEW) {
            throw new BusinessException("只有待商家审核的售后可以撤销");
        }
        AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.CLOSED);
        afterSale.setStatus(AfterSaleStatus.CLOSED);
        afterSale.setClosedAt(LocalDateTime.now());
        returnOrderToPreStatus(order, afterSale);
        AfterSale saved = afterSaleRepository.save(afterSale);
        messageService.sendToShop(afterSale.getShopId(), MessageType.AFTER_SALE, "售后申请已撤销",
                "订单 " + afterSale.getOrderNo() + " 的售后申请已由买家撤销。", "/merchant/after-sales");
        return toDto(saved);
    }

    public AfterSaleDto submitReturnLogistics(String afterSaleNo, ReturnLogisticsRequest request) {
        AfterSale afterSale = consumerForUpdate(afterSaleNo);
        if (afterSale.getStatus() != AfterSaleStatus.PENDING_BUYER_RETURN) {
            throw new BusinessException("当前售后状态不允许填写退货物流");
        }
        AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.PENDING_MERCHANT_RECEIPT);
        afterSale.setStatus(AfterSaleStatus.PENDING_MERCHANT_RECEIPT);
        afterSale.setReturnLogisticsCompany(request.logisticsCompany().trim());
        afterSale.setReturnLogisticsNo(request.logisticsNo().trim());
        afterSale.setReturnShippedAt(LocalDateTime.now());
        afterSale.setReceiptDeadline(LocalDateTime.now()
                .plusMinutes(afterSaleProperties.getReceiptDeadlineMinutes()));
        AfterSale saved = afterSaleRepository.save(afterSale);
        messageService.sendToShop(afterSale.getShopId(), MessageType.AFTER_SALE, "买家已寄回商品",
                "售后单 " + afterSale.getAfterSaleNo() + " 已填写退货物流：" + afterSale.getReturnLogisticsCompany()
                        + " " + afterSale.getReturnLogisticsNo() + "。", "/merchant/after-sales");
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public PageResult<AfterSaleDto> listForMerchant(String status, String keyword,
                                                    LocalDate from, LocalDate to,
                                                    int page, int size) {
        Long shopId = requireShopId();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        DateRanges.validate(from, to);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<AfterSale> result = afterSaleRepository.searchForMerchant(
                shopId, parseStatus(status), normalizedKeyword,
                DateRanges.startOfDay(from), DateRanges.startOfNextDay(to), pageable);
        return PageResult.of(toDtos(result.getContent()), result.getTotalElements(), safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public AfterSaleDto detailForMerchant(String afterSaleNo) {
        Long shopId = requireShopId();
        AfterSale afterSale = afterSaleRepository.findByAfterSaleNoAndShopId(afterSaleNo, shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在"));
        return toDto(afterSale);
    }

    @Transactional(readOnly = true)
    public List<SkuDto> exchangeOptions(String afterSaleNo) {
        Long shopId = requireShopId();
        AfterSale afterSale = afterSaleRepository.findByAfterSaleNoAndShopId(afterSaleNo, shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在"));
        Order order = orderRepository.findById(afterSale.getOrderId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        Set<Long> spuIds = orderSpuIds(order);
        return skuRepository.findActiveBySpuIds(spuIds).stream()
                .map(SkuDto::from)
                .toList();
    }

    public AfterSaleDto approve(String afterSaleNo) {
        AfterSale afterSale = merchantForUpdate(afterSaleNo);
        if (afterSale.getStatus() != AfterSaleStatus.PENDING_MERCHANT_REVIEW) {
            throw new BusinessException("只有待商家审核的售后可以审核");
        }
        LocalDateTime now = LocalDateTime.now();
        afterSale.setReviewedAt(now);
        if (afterSale.getType() == AfterSaleType.ONLY_REFUND) {
            AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.REFUNDING);
            afterSale.setStatus(AfterSaleStatus.REFUNDING);
        } else {
            AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.PENDING_BUYER_RETURN);
            afterSale.setStatus(AfterSaleStatus.PENDING_BUYER_RETURN);
            afterSale.setReturnAddress(returnAddressFor(afterSale));
            afterSale.setReturnDeadline(now.plusMinutes(afterSaleProperties.getReturnDeadlineMinutes()));
        }
        AfterSale saved = afterSaleRepository.save(afterSale);
        messageService.sendToUser(afterSale.getUserId(), MessageType.AFTER_SALE, "售后申请已同意",
                afterSale.getType() == AfterSaleType.ONLY_REFUND
                        ? "售后单 " + afterSale.getAfterSaleNo() + " 已同意，正在退款中。"
                        : "售后单 " + afterSale.getAfterSaleNo() + " 已同意，请填写退货物流。",
                "/shop/after-sales/" + afterSale.getAfterSaleNo());
        return toDto(saved);
    }

    public AfterSaleDto reject(String afterSaleNo, RejectAfterSaleRequest request) {
        Order order = lockOrderByAfterSaleNo(afterSaleNo);
        AfterSale afterSale = merchantForUpdate(afterSaleNo);
        if (afterSale.getStatus() != AfterSaleStatus.PENDING_MERCHANT_REVIEW) {
            throw new BusinessException("只有待商家审核的售后可以拒绝");
        }
        AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.REJECTED);
        afterSale.setStatus(AfterSaleStatus.REJECTED);
        afterSale.setRejectReason(request.reason().trim());
        afterSale.setReviewedAt(LocalDateTime.now());
        returnOrderToPreStatus(order, afterSale);
        AfterSale saved = afterSaleRepository.save(afterSale);
        messageService.sendToUser(afterSale.getUserId(), MessageType.AFTER_SALE, "售后申请被拒绝",
                "售后单 " + afterSale.getAfterSaleNo() + " 被商家拒绝。原因：" + request.reason().trim(),
                "/shop/after-sales/" + afterSale.getAfterSaleNo());
        return toDto(saved);
    }

    public AfterSaleDto receive(String afterSaleNo) {
        AfterSale afterSale = merchantForUpdate(afterSaleNo);
        if (afterSale.getStatus() != AfterSaleStatus.PENDING_MERCHANT_RECEIPT) {
            throw new BusinessException("当前售后状态不允许确认收货");
        }
        LocalDateTime now = LocalDateTime.now();
        afterSale.setReceivedAt(now);
        if (afterSale.getType() == AfterSaleType.RETURN_REFUND) {
            AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.REFUNDING);
            afterSale.setStatus(AfterSaleStatus.REFUNDING);
        } else if (afterSale.getType() == AfterSaleType.EXCHANGE) {
            AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.PENDING_RESHIP);
            afterSale.setStatus(AfterSaleStatus.PENDING_RESHIP);
            afterSale.setReshipRemindAt(now.plusMinutes(afterSaleProperties.getReshipRemindMinutes()));
        } else {
            throw new BusinessException("当前售后类型不支持确认收货");
        }
        AfterSale saved = afterSaleRepository.save(afterSale);
        messageService.sendToUser(afterSale.getUserId(), MessageType.AFTER_SALE, "商家已确认收到退货",
                afterSale.getType() == AfterSaleType.RETURN_REFUND
                        ? "售后单 " + afterSale.getAfterSaleNo() + " 已确认收货，正在退款中。"
                        : "售后单 " + afterSale.getAfterSaleNo() + " 已确认收货，商家将尽快补发。",
                "/shop/after-sales/" + afterSale.getAfterSaleNo());
        return toDto(saved);
    }

    public AfterSaleDto reship(String afterSaleNo, ReshipAfterSaleRequest request) {
        Order order = lockOrderByAfterSaleNo(afterSaleNo);
        AfterSale afterSale = merchantForUpdate(afterSaleNo);
        if (afterSale.getStatus() != AfterSaleStatus.PENDING_RESHIP) {
            throw new BusinessException("只有待商家补发的售后可以补发");
        }
        if (order.getStatus() != OrderStatus.AFTER_SALE) {
            throw new BusinessException("订单状态异常，无法补发");
        }

        Sku exchangeSku = skuRepository.findForUpdateByIdAndActiveTrue(request.exchangeSkuId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "换出 SKU 不存在或已下架"));
        if (!orderSpuIds(order).contains(exchangeSku.getSpu().getId())) {
            throw new BusinessException("换出 SKU 必须属于本订单商品");
        }
        int before = exchangeSku.getStock();
        if (before < request.quantity()) {
            throw new BusinessException("换出 SKU 库存不足");
        }
        int after = before - request.quantity();
        exchangeSku.setStock(after);
        skuRepository.save(exchangeSku);
        stockLogService.record(exchangeSku, before, after, StockChangeSource.EXCHANGE_RESHIP,
                "换货补发扣减：" + afterSale.getAfterSaleNo(), SecurityUtils.currentNicknameOrSystem());

        LocalDateTime now = LocalDateTime.now();
        afterSale.setExchangeSkuId(exchangeSku.getId());
        afterSale.setExchangeSkuName(exchangeSku.getName());
        afterSale.setExchangeQuantity(request.quantity());
        afterSale.setReshipLogisticsCompany(request.logisticsCompany().trim());
        afterSale.setReshipLogisticsNo(request.logisticsNo().trim());
        afterSale.setCompletedAt(now);
        AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.COMPLETED);
        afterSale.setStatus(AfterSaleStatus.COMPLETED);

        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.COMPLETED);
        order.setStatus(OrderStatus.COMPLETED);
        orderRepository.save(order);
        AfterSale saved = afterSaleRepository.save(afterSale);
        messageService.sendToUser(afterSale.getUserId(), MessageType.AFTER_SALE, "换货已补发",
                "售后单 " + afterSale.getAfterSaleNo() + " 已补发：" + afterSale.getReshipLogisticsCompany()
                        + " " + afterSale.getReshipLogisticsNo() + "。",
                "/shop/after-sales/" + afterSale.getAfterSaleNo());
        return toDto(saved);
    }

    public AfterSaleDto completeRefund(String afterSaleNo) {
        Order order = lockOrderByAfterSaleNo(afterSaleNo);
        AfterSale afterSale = merchantForUpdate(afterSaleNo);
        if (afterSale.getStatus() != AfterSaleStatus.REFUNDING) {
            throw new BusinessException("只有退款中的售后可以完成退款");
        }
        LocalDateTime now = LocalDateTime.now();
        AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.COMPLETED);
        afterSale.setStatus(AfterSaleStatus.COMPLETED);
        afterSale.setCompletedAt(now);

        if (order.getStatus() != OrderStatus.AFTER_SALE) {
            throw new BusinessException("订单状态异常，无法完成退款");
        }
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.REFUNDED);
        order.setStatus(OrderStatus.REFUNDED);
        orderRepository.save(order);

        boolean restoreStock = afterSale.getType() == AfterSaleType.RETURN_REFUND
                || (afterSale.getType() == AfterSaleType.ONLY_REFUND
                    && afterSale.getPreOrderStatus() == OrderStatus.PENDING_SHIPMENT);
        if (restoreStock) {
            restoreStock(order, afterSale);
            dailyMenuService.releaseForOrder(order);
        }
        AfterSale saved = afterSaleRepository.save(afterSale);
        messageService.sendToUser(afterSale.getUserId(), MessageType.AFTER_SALE, "退款已完成",
                "售后单 " + afterSale.getAfterSaleNo() + " 已完成退款。",
                "/shop/after-sales/" + afterSale.getAfterSaleNo());
        return toDto(saved);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int autoApproveExpired(LocalDateTime now) {
        List<AfterSale> candidates = afterSaleRepository
                .findTop100ByStatusAndReviewDeadlineBefore(AfterSaleStatus.PENDING_MERCHANT_REVIEW, now);
        int count = 0;
        for (AfterSale candidate : candidates) {
            try {
                Boolean done = requiresNewTx.execute(status -> {
                    Optional<AfterSale> locked = afterSaleRepository.findForUpdateByAfterSaleNo(candidate.getAfterSaleNo());
                    if (locked.isEmpty()) {
                        return Boolean.FALSE;
                    }
                    AfterSale afterSale = locked.get();
                    if (afterSale.getStatus() != AfterSaleStatus.PENDING_MERCHANT_REVIEW) {
                        return Boolean.FALSE;
                    }
                    afterSale.setReviewedAt(now);
                    boolean missingReturnAddress = false;
                    if (afterSale.getType() == AfterSaleType.ONLY_REFUND) {
                        AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.REFUNDING);
                        afterSale.setStatus(AfterSaleStatus.REFUNDING);
                    } else {
                        String returnAddress;
                        try {
                            returnAddress = returnAddressFor(afterSale);
                        } catch (BusinessException ex) {
                            missingReturnAddress = true;
                            returnAddress = "商家暂未配置退货地址，请联系商家或平台客服";
                            log.warn("售后 {} 自动同意使用兜底退货地址：店铺 {} 未配置退货地址",
                                    afterSale.getAfterSaleNo(), afterSale.getShopId());
                        }
                        AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.PENDING_BUYER_RETURN);
                        afterSale.setStatus(AfterSaleStatus.PENDING_BUYER_RETURN);
                        afterSale.setReturnAddress(returnAddress);
                        afterSale.setReturnDeadline(now.plusMinutes(afterSaleProperties.getReturnDeadlineMinutes()));
                    }
                    afterSaleRepository.save(afterSale);
                    messageService.sendToUser(afterSale.getUserId(), MessageType.AFTER_SALE, "售后申请已超时自动同意",
                            afterSale.getType() == AfterSaleType.ONLY_REFUND
                                    ? "售后单 " + afterSale.getAfterSaleNo() + " 超过审核时限，已自动同意并进入退款中。"
                                    : "售后单 " + afterSale.getAfterSaleNo() + " 超过审核时限，已自动同意，请填写退货物流。",
                            "/shop/after-sales/" + afterSale.getAfterSaleNo());
                    if (missingReturnAddress) {
                        messageService.sendToShop(afterSale.getShopId(), MessageType.AFTER_SALE, "请尽快配置店铺退货地址",
                                "售后单 " + afterSale.getAfterSaleNo() + " 已超时自动同意，但店铺未配置退货地址，请及时在店铺设置中补充并联系买家。",
                                "/merchant/shop");
                    }
                    return Boolean.TRUE;
                });
                if (Boolean.TRUE.equals(done)) {
                    count++;
                }
            } catch (Exception ex) {
                log.error("售后超时自动同意失败：{}", candidate.getAfterSaleNo(), ex);
            }
        }
        return count;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int closeExpiredReturns(LocalDateTime now) {
        List<AfterSale> candidates = afterSaleRepository
                .findTop100ByStatusAndReturnDeadlineBefore(AfterSaleStatus.PENDING_BUYER_RETURN, now);
        int count = 0;
        for (AfterSale candidate : candidates) {
            try {
                Boolean done = requiresNewTx.execute(status -> {
                    Optional<Order> lockedOrder = orderRepository.findForUpdateByOrderNo(candidate.getOrderNo());
                    Optional<AfterSale> locked = afterSaleRepository.findForUpdateByAfterSaleNo(candidate.getAfterSaleNo());
                    if (lockedOrder.isEmpty() || locked.isEmpty()) {
                        return Boolean.FALSE;
                    }
                    Order order = lockedOrder.get();
                    AfterSale afterSale = locked.get();
                    if (afterSale.getStatus() != AfterSaleStatus.PENDING_BUYER_RETURN) {
                        return Boolean.FALSE;
                    }
                    AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.CLOSED);
                    afterSale.setStatus(AfterSaleStatus.CLOSED);
                    afterSale.setClosedAt(now);
                    returnOrderToPreStatus(order, afterSale);
                    afterSaleRepository.save(afterSale);
                    messageService.sendToUser(afterSale.getUserId(), MessageType.AFTER_SALE, "售后单已关闭",
                            "售后单 " + afterSale.getAfterSaleNo() + " 超过 7 天未填写退货物流，已自动关闭。",
                            "/shop/after-sales/" + afterSale.getAfterSaleNo());
                    return Boolean.TRUE;
                });
                if (Boolean.TRUE.equals(done)) {
                    count++;
                }
            } catch (Exception ex) {
                log.error("关闭超时未退货售后单失败：{}", candidate.getAfterSaleNo(), ex);
            }
        }
        return count;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int autoConfirmExpiredReceipts(LocalDateTime now) {
        List<AfterSale> candidates = afterSaleRepository
                .findTop100ByStatusAndReceiptDeadlineBefore(AfterSaleStatus.PENDING_MERCHANT_RECEIPT, now);
        int count = 0;
        for (AfterSale candidate : candidates) {
            try {
                Boolean done = requiresNewTx.execute(status -> {
                    Optional<AfterSale> locked = afterSaleRepository.findForUpdateByAfterSaleNo(candidate.getAfterSaleNo());
                    if (locked.isEmpty()) {
                        return Boolean.FALSE;
                    }
                    AfterSale afterSale = locked.get();
                    if (afterSale.getStatus() != AfterSaleStatus.PENDING_MERCHANT_RECEIPT) {
                        return Boolean.FALSE;
                    }
                    afterSale.setReceivedAt(now);
                    if (afterSale.getType() == AfterSaleType.RETURN_REFUND) {
                        AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.REFUNDING);
                        afterSale.setStatus(AfterSaleStatus.REFUNDING);
                    } else if (afterSale.getType() == AfterSaleType.EXCHANGE) {
                        AfterSaleStateMachine.assertTransition(afterSale.getStatus(), AfterSaleStatus.PENDING_RESHIP);
                        afterSale.setStatus(AfterSaleStatus.PENDING_RESHIP);
                        afterSale.setReshipRemindAt(now.plusMinutes(afterSaleProperties.getReshipRemindMinutes()));
                    } else {
                        return Boolean.FALSE;
                    }
                    afterSaleRepository.save(afterSale);
                    messageService.sendToUser(afterSale.getUserId(), MessageType.AFTER_SALE, "商家已自动确认收到退货",
                            afterSale.getType() == AfterSaleType.RETURN_REFUND
                                    ? "售后单 " + afterSale.getAfterSaleNo() + " 已自动确认收货，正在退款中。"
                                    : "售后单 " + afterSale.getAfterSaleNo() + " 已自动确认收货，商家将尽快补发。",
                            "/shop/after-sales/" + afterSale.getAfterSaleNo());
                    return Boolean.TRUE;
                });
                if (Boolean.TRUE.equals(done)) {
                    count++;
                }
            } catch (Exception ex) {
                log.error("售后超时自动确认收货失败：{}", candidate.getAfterSaleNo(), ex);
            }
        }
        return count;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int remindExpiredReships(LocalDateTime now) {
        List<AfterSale> candidates = afterSaleRepository
                .findTop100ByStatusAndReshipRemindAtBeforeAndReshipRemindedFalse(
                        AfterSaleStatus.PENDING_RESHIP, now);
        int count = 0;
        for (AfterSale candidate : candidates) {
            try {
                Boolean done = requiresNewTx.execute(status -> {
                    Optional<AfterSale> locked = afterSaleRepository.findForUpdateByAfterSaleNo(candidate.getAfterSaleNo());
                    if (locked.isEmpty()) {
                        return Boolean.FALSE;
                    }
                    AfterSale afterSale = locked.get();
                    if (afterSale.getStatus() != AfterSaleStatus.PENDING_RESHIP || afterSale.isReshipReminded()) {
                        return Boolean.FALSE;
                    }
                    afterSale.setReshipReminded(true);
                    afterSaleRepository.save(afterSale);
                    messageService.sendToShop(afterSale.getShopId(), MessageType.AFTER_SALE, "换货补发超时提醒",
                            "售后单 " + afterSale.getAfterSaleNo() + " 已等待补发超过 48 小时，请尽快处理。",
                            "/merchant/after-sales");
                    log.info("换货补发超时提醒：{}（订单 {}）", afterSale.getAfterSaleNo(), afterSale.getOrderNo());
                    return Boolean.TRUE;
                });
                if (Boolean.TRUE.equals(done)) {
                    count++;
                }
            } catch (Exception ex) {
                log.error("换货补发超时提醒失败：{}", candidate.getAfterSaleNo(), ex);
            }
        }
        return count;
    }

    private AfterSale consumerForUpdate(String afterSaleNo) {
        Long userId = SecurityUtils.currentUserId();
        AfterSale afterSale = afterSaleRepository.findForUpdateByAfterSaleNo(afterSaleNo)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在"));
        if (!afterSale.getUserId().equals(userId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在");
        }
        return afterSale;
    }

    private AfterSale merchantForUpdate(String afterSaleNo) {
        Long shopId = requireShopId();
        AfterSale afterSale = afterSaleRepository.findForUpdateByAfterSaleNo(afterSaleNo)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在"));
        if (!afterSale.getShopId().equals(shopId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在");
        }
        return afterSale;
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        return shopId;
    }

    private Order lockOrderByAfterSaleNo(String afterSaleNo) {
        AfterSale lookup = afterSaleRepository.findByAfterSaleNo(afterSaleNo)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在"));
        return orderRepository.findForUpdateByOrderNo(lookup.getOrderNo())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
    }

    private void returnOrderToPreStatus(Order order, AfterSale afterSale) {
        if (order == null || order.getStatus() != OrderStatus.AFTER_SALE) {
            return;
        }
        OrderStateMachine.assertTransition(order.getStatus(), afterSale.getPreOrderStatus());
        order.setStatus(afterSale.getPreOrderStatus());
        orderRepository.save(order);
    }

    private void restoreStock(Order order, AfterSale afterSale) {
        List<OrderItem> sortedItems = order.getItems().stream()
                .sorted(Comparator.comparing(OrderItem::getSkuId))
                .toList();
        for (OrderItem item : sortedItems) {
            Sku sku = skuRepository.findForUpdateById(item.getSkuId()).orElse(null);
            if (sku != null) {
                int before = sku.getStock();
                int after = before + item.getQuantity();
                sku.setStock(after);
                skuRepository.save(sku);
                stockLogService.record(sku, before, after,
                        StockChangeSource.AFTER_SALE_RESTORE,
                        "售后退款回补：" + afterSale.getAfterSaleNo(),
                        SecurityUtils.currentNicknameOrSystem());
            }
        }
    }

    private Set<Long> orderSpuIds(Order order) {
        Set<Long> spuIds = new LinkedHashSet<>();
        for (OrderItem item : order.getItems()) {
            spuIds.add(item.getSpuId());
        }
        return spuIds;
    }

    private String returnAddressFor(AfterSale afterSale) {
        return shopRepository.findById(afterSale.getShopId())
                .map(Shop::getReturnAddress)
                .filter(address -> address != null && !address.isBlank())
                .orElseThrow(() -> new BusinessException("请先在店铺设置中填写退货地址"));
    }

    private AfterSaleStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return AfterSaleStatus.valueOf(status);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("售后状态不正确");
        }
    }

    private AfterSaleType parseType(String type) {
        try {
            return AfterSaleType.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("售后类型不正确");
        }
    }

    private String generateAfterSaleNo() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String candidate = "AS"
                    + NO_TIME.format(LocalDateTime.now())
                    + String.format("%04d", ThreadLocalRandom.current().nextInt(10_000));
            if (afterSaleRepository.findByAfterSaleNo(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new BusinessException("售后单号生成失败，请重试");
    }

    public List<AfterSaleDto> toDtos(List<AfterSale> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        Set<Long> orderIds = list.stream()
                .map(AfterSale::getOrderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Order> ordersById = orderIds.isEmpty()
                ? Map.of()
                : orderRepository.findAllById(orderIds).stream()
                        .collect(Collectors.toMap(Order::getId, Function.identity(), (a, b) -> a));

        Set<Long> shopIds = list.stream()
                .map(AfterSale::getShopId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> shopNames = shopIds.isEmpty()
                ? Map.of()
                : shopRepository.findAllById(shopIds).stream()
                        .collect(Collectors.toMap(Shop::getId, Shop::getName, (a, b) -> a));

        return list.stream()
                .map(afterSale -> {
                    Order order = ordersById.get(afterSale.getOrderId());
                    if (order == null) {
                        throw new BusinessException(HttpStatus.NOT_FOUND, "订单不存在");
                    }
                    return toDto(afterSale, order, shopNames.get(afterSale.getShopId()));
                })
                .toList();
    }

    public AfterSaleDto toDto(AfterSale afterSale) {
        Order order = orderRepository.findById(afterSale.getOrderId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        String shopName = shopRepository.findById(afterSale.getShopId()).map(Shop::getName).orElse(null);
        return toDto(afterSale, order, shopName);
    }

    private AfterSaleDto toDto(AfterSale afterSale, Order order, String shopName) {
        List<OrderItemDto> items = order.getItems().stream()
                .map(item -> new OrderItemDto(
                        item.getId(),
                        item.getSpuId(),
                        item.getSkuId(),
                        item.getSpuTitle(),
                        item.getSkuName(),
                        item.getMainImage(),
                        item.getPriceCents(),
                        item.getQuantity(),
                        item.getSubtotalCents(),
                        item.isReviewed()))
                .toList();
        return new AfterSaleDto(
                afterSale.getAfterSaleNo(),
                afterSale.getOrderNo(),
                afterSale.getType(),
                afterSale.getType().getLabel(),
                afterSale.getStatus(),
                afterSale.getStatus().getLabel(),
                afterSale.getReason(),
                afterSale.getRefundAmountCents(),
                afterSale.getPreOrderStatus(),
                order.getReceiver(),
                order.getPhone(),
                order.getAddressLine(),
                afterSale.getReturnAddress(),
                afterSale.getReturnLogisticsCompany(),
                afterSale.getReturnLogisticsNo(),
                afterSale.getExchangeSkuId(),
                afterSale.getExchangeSkuName(),
                afterSale.getExchangeQuantity(),
                afterSale.getReshipLogisticsCompany(),
                afterSale.getReshipLogisticsNo(),
                afterSale.getRejectReason(),
                afterSale.getCreatedAt(),
                afterSale.getReviewedAt(),
                afterSale.getReturnShippedAt(),
                afterSale.getReceivedAt(),
                afterSale.getCompletedAt(),
                afterSale.getClosedAt(),
                afterSale.getReviewDeadline(),
                afterSale.getReturnDeadline(),
                afterSale.getReceiptDeadline(),
                afterSale.getReshipRemindAt(),
                items,
                afterSale.getShopId(),
                shopName
        );
    }
}
