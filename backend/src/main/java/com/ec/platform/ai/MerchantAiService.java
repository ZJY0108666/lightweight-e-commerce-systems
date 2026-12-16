package com.ec.platform.ai;

import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.SkuRepository;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.menu.DailyMenuService;
import com.ec.platform.menu.MerchantDailyMenuDto;
import com.ec.platform.menu.MerchantDailyMenuItemDto;
import com.ec.platform.order.Order;
import com.ec.platform.order.OrderItem;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.review.Review;
import com.ec.platform.review.ReviewRepository;
import com.ec.platform.state.OrderStatus;
import com.ec.platform.subscription.MealSubscriptionService;
import com.ec.platform.subscription.MerchantSubscriptionDto;
import com.ec.platform.subscription.MerchantSubscriptionListDto;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class MerchantAiService {

    private static final Set<OrderStatus> REVENUE_STATUSES = EnumSet.of(
            OrderStatus.PENDING_SHIPMENT,
            OrderStatus.PENDING_RECEIPT,
            OrderStatus.COMPLETED,
            OrderStatus.AFTER_SALE
    );
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("M月d日");

    private final OrderRepository orderRepository;
    private final ReviewRepository reviewRepository;
    private final SkuRepository skuRepository;
    private final DailyMenuService dailyMenuService;
    private final MealSubscriptionService subscriptionService;
    private final AiTextService aiTextService;
    private final TransactionTemplate readOnlyTx;

    public MerchantAiService(OrderRepository orderRepository,
                             ReviewRepository reviewRepository,
                             SkuRepository skuRepository,
                             DailyMenuService dailyMenuService,
                             MealSubscriptionService subscriptionService,
                             AiTextService aiTextService,
                             PlatformTransactionManager transactionManager) {
        this.orderRepository = orderRepository;
        this.reviewRepository = reviewRepository;
        this.skuRepository = skuRepository;
        this.dailyMenuService = dailyMenuService;
        this.subscriptionService = subscriptionService;
        this.aiTextService = aiTextService;
        this.readOnlyTx = new TransactionTemplate(transactionManager);
        this.readOnlyTx.setReadOnly(true);
    }

    public AiDailyBriefDto dailyBrief(LocalDate date) {
        Long shopId = requireShopId();
        LocalDate today = date == null ? LocalDate.now() : date;
        DailyBriefContext ctx = readOnlyTx.execute(status -> loadDailyBriefContext(shopId, today));
        AiTextService.AiTextResult summary = aiTextService.generate(ctx.prompt(), ctx.fallbackSummary());

        return new AiDailyBriefDto(
                today,
                ctx.todayOrdersCount(),
                ctx.todayRevenue(),
                ctx.yesterdayOrdersCount(),
                ctx.yesterdayRevenue(),
                ctx.menuItemsCount(),
                ctx.soldPortions(),
                ctx.subscriptionPortions(),
                ctx.lowStockCount(),
                ctx.negativeReviews(),
                ctx.averageRating(),
                ctx.prepSuggestions(),
                ctx.topItems(),
                ctx.priorityReviews(),
                summary.text(),
                summary.generated()
        );
    }

    private DailyBriefContext loadDailyBriefContext(Long shopId, LocalDate today) {
        LocalDateTime start = today.minusDays(13).atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();
        List<Order> orders = orderRepository
                .findByShopIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
                        shopId, start, end);
        List<Order> todayOrders = orders.stream()
                .filter(order -> order.getCreatedAt().toLocalDate().equals(today))
                .toList();
        List<Order> yesterdayOrders = orders.stream()
                .filter(order -> order.getCreatedAt().toLocalDate().equals(today.minusDays(1)))
                .toList();
        long todayRevenue = sumRevenue(todayOrders);
        long yesterdayRevenue = sumRevenue(yesterdayOrders);

        Map<String, long[]> productTotals = new LinkedHashMap<>();
        Map<Long, Long> portionsBySpu = new LinkedHashMap<>();
        Map<Long, Set<LocalDate>> salesDaysBySpu = new LinkedHashMap<>();
        for (Order order : orders) {
            if (!REVENUE_STATUSES.contains(order.getStatus())) {
                continue;
            }
            for (OrderItem item : order.getItems()) {
                long[] product = productTotals.computeIfAbsent(item.getSpuTitle(), key -> new long[]{0, 0});
                product[0] += item.getQuantity();
                product[1] += item.getSubtotalCents();
                portionsBySpu.merge(item.getSpuId(), (long) item.getQuantity(), Long::sum);
                salesDaysBySpu.computeIfAbsent(item.getSpuId(), key -> new HashSet<>())
                        .add(order.getCreatedAt().toLocalDate());
            }
        }
        List<AiTopItemDto> topItems = productTotals.entrySet().stream()
                .map(entry -> new AiTopItemDto(entry.getKey(), entry.getValue()[0], entry.getValue()[1]))
                .sorted(Comparator.comparingLong(AiTopItemDto::revenueCents).reversed()
                        .thenComparing(AiTopItemDto::title))
                .limit(5)
                .toList();

        MerchantDailyMenuDto menu = dailyMenuService.merchantMenu(today);
        MerchantSubscriptionListDto subscriptions = subscriptionService.merchantList(today);
        Map<Long, Integer> subscriptionPortions = new LinkedHashMap<>();
        for (MerchantSubscriptionDto subscription : subscriptions.subscriptions()) {
            subscriptionPortions.merge(subscription.spuId(), subscription.quantity(), Integer::sum);
        }
        List<AiPrepSuggestionDto> prepSuggestions = new ArrayList<>();
        for (MerchantDailyMenuItemDto item : menu.items()) {
            long portions = portionsBySpu.getOrDefault(item.spuId(), 0L);
            int salesDays = salesDaysBySpu.getOrDefault(item.spuId(), Set.of()).size();
            double avgPerSalesDay = salesDays == 0 ? 0 : portions / (double) salesDays;
            int subs = subscriptionPortions.getOrDefault(item.spuId(), 0);
            int suggested = salesDays == 0
                    ? Math.max(1, subs)
                    : Math.max(1, (int) Math.ceil(avgPerSalesDay * 1.2) + subs);
            String confidence = salesDays >= 7 && portions >= 14
                    ? "HIGH" : salesDays >= 3 && portions >= 5 ? "MEDIUM" : "LOW";
            prepSuggestions.add(new AiPrepSuggestionDto(
                    item.spuId(),
                    item.title(),
                    BigDecimal.valueOf(avgPerSalesDay).setScale(1, RoundingMode.HALF_UP).doubleValue(),
                    salesDays,
                    confidence,
                    subs,
                    suggested,
                    item.quota(),
                    item.soldCount(),
                    item.remaining()
            ));
        }
        prepSuggestions.sort(Comparator.comparingInt(AiPrepSuggestionDto::suggestedPortions).reversed());

        List<Sku> lowStock = skuRepository.findLowStockByShop(shopId, 5);
        List<Review> recentReviews = reviewRepository.searchForMerchant(
                        shopId, null, null, PageRequest.of(0, 30, Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent().stream()
                .filter(review -> review.getCreatedAt().isAfter(today.minusDays(14).atStartOfDay()))
                .toList();
        double averageRating = recentReviews.stream().mapToInt(Review::getRating).average().orElse(0);
        int negativeReviews = (int) recentReviews.stream().filter(review -> review.getRating() <= 2).count();
        List<AiReviewInsightDto> priorityReviews = recentReviews.stream()
                .filter(review -> review.getRating() <= 3)
                .sorted(Comparator.comparingInt(Review::getRating)
                        .thenComparing(Review::getCreatedAt, Comparator.reverseOrder()))
                .limit(5)
                .map(review -> new AiReviewInsightDto(review.getId(), review.getSpuTitle(),
                        review.getRating(), review.getContent(), review.getCreatedAt()))
                .toList();

        int soldPortions = menu.items().stream().mapToInt(MerchantDailyMenuItemDto::soldCount).sum();
        String fallbackSummary = buildSummary(todayOrders.size(), todayRevenue,
                yesterdayOrders.size(), yesterdayRevenue, topItems, soldPortions,
                subscriptions.totalPortions(), lowStock.size(), negativeReviews, prepSuggestions);
        String prompt = "以下是轻食小店的经营数据，请用 3—4 句中文给出今天最值得做的经营建议，"
                + "必须基于数据、不要编造，不要使用 Markdown：\n"
                + fallbackSummary + "\n热销商品：" + topItems + "\n备货建议：" + prepSuggestions;

        return new DailyBriefContext(
                todayOrders.size(),
                todayRevenue,
                yesterdayOrders.size(),
                yesterdayRevenue,
                menu.items().size(),
                soldPortions,
                subscriptions.totalPortions(),
                lowStock.size(),
                negativeReviews,
                BigDecimal.valueOf(averageRating).setScale(1, RoundingMode.HALF_UP).doubleValue(),
                prepSuggestions,
                topItems,
                priorityReviews,
                fallbackSummary,
                prompt
        );
    }

    public AiReviewReplyDto reviewReply(Long reviewId) {
        Long shopId = requireShopId();
        ReviewPromptContext ctx = readOnlyTx.execute(status -> {
            Review review = reviewRepository.findById(reviewId)
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "评价不存在"));
            if (!review.getShopId().equals(shopId)) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "评价不存在");
            }
            String fallback = fallbackReply(review);
            String prompt = "你是一家轻食小店的店家。请针对下面这条顾客评价写一条 60 字以内的中文回复，"
                    + "真诚、具体、不推卸责任，不要使用 Markdown：\n"
                    + "商品：" + review.getSpuTitle() + "\n评分：" + review.getRating() + "\n评价：" + review.getContent();
            return new ReviewPromptContext(review.getId(), prompt, fallback);
        });
        AiTextService.AiTextResult draft = aiTextService.generate(ctx.prompt(), ctx.fallback());
        return new AiReviewReplyDto(ctx.reviewId(), draft.text(), draft.generated());
    }

    public AiPosterDto poster(LocalDate date) {
        requireShopId();
        LocalDate today = date == null ? LocalDate.now() : date;
        PosterPromptContext ctx = readOnlyTx.execute(status -> {
            MerchantDailyMenuDto menu = dailyMenuService.merchantMenu(today);
            String title = today.format(MONTH_DAY) + " 今日菜单";
            List<String> lines = menu.items().stream()
                    .map(item -> "· " + item.title() + "  " + yuan(item.priceCents())
                            + "（限 " + item.quota() + " 份）")
                    .toList();
            String cutoff = menu.cutoffAt() == null ? "" : menu.cutoffAt().format(TIME);
            String note = menu.pickupNote() == null || menu.pickupNote().isBlank()
                    ? "到店自提" : menu.pickupNote();
            String fallback = title + "\n" + String.join("\n", lines)
                    + (cutoff.isBlank() ? "" : "\n今日 " + cutoff + " 截单")
                    + "\n" + note + "\n#今日菜单 #轻食 #新鲜现做";
            String prompt = "请把下面这份今日菜单改写成适合发朋友圈的中文文案，保留价格和截单时间，"
                    + "不超过 120 字，不要使用 Markdown：\n" + fallback;
            return new PosterPromptContext(title, lines, prompt, fallback);
        });
        AiTextService.AiTextResult copy = aiTextService.generate(ctx.prompt(), ctx.fallback());
        return new AiPosterDto(today, ctx.title(), ctx.lines(), copy.text(), copy.generated());
    }

    private record DailyBriefContext(
            int todayOrdersCount,
            long todayRevenue,
            int yesterdayOrdersCount,
            long yesterdayRevenue,
            int menuItemsCount,
            int soldPortions,
            int subscriptionPortions,
            int lowStockCount,
            int negativeReviews,
            double averageRating,
            List<AiPrepSuggestionDto> prepSuggestions,
            List<AiTopItemDto> topItems,
            List<AiReviewInsightDto> priorityReviews,
            String fallbackSummary,
            String prompt
    ) {
    }

    private record ReviewPromptContext(Long reviewId, String prompt, String fallback) {
    }

    private record PosterPromptContext(String title, List<String> lines, String prompt, String fallback) {
    }

    private String buildSummary(int todayOrders, long todayRevenue, int yesterdayOrders,
                                long yesterdayRevenue, List<AiTopItemDto> topItems,
                                int soldPortions, int subscriptionPortions, int lowStock,
                                int negativeReviews, List<AiPrepSuggestionDto> prep) {
        StringBuilder text = new StringBuilder();
        text.append("今天已接 ").append(todayOrders).append(" 单，成交 ").append(yuan(todayRevenue))
                .append("；昨天 ").append(yesterdayOrders).append(" 单，成交 ").append(yuan(yesterdayRevenue))
                .append("。");
        if (!topItems.isEmpty()) {
            text.append("近 14 天卖得最好的是「").append(topItems.get(0).title())
                    .append("」").append(topItems.get(0).quantity()).append(" 份。");
        }
        text.append("今日菜单已售 ").append(soldPortions).append(" 份，订阅备餐 ")
                .append(subscriptionPortions).append(" 份。");
        if (lowStock > 0) {
            text.append("有 ").append(lowStock).append(" 个 SKU 库存低于 5 件，记得补货。");
        }
        if (negativeReviews > 0) {
            text.append("近 14 天有 ").append(negativeReviews).append(" 条低分评价，建议优先回复。");
        }
        if (!prep.isEmpty()) {
            AiPrepSuggestionDto first = prep.get(0);
            text.append("备货建议：").append(first.title()).append(" 约 ")
                    .append(first.suggestedPortions()).append(" 份");
            if (prep.size() > 1) {
                AiPrepSuggestionDto second = prep.get(1);
                text.append("，").append(second.title()).append(" 约 ")
                        .append(second.suggestedPortions()).append(" 份");
            }
            text.append("。");
            if (prep.stream().anyMatch(item -> "LOW".equals(item.confidence()))) {
                text.append("部分商品近 14 天销售样本较少，备货建议仅供参考。");
            }
        }
        return text.toString();
    }

    private String fallbackReply(Review review) {
        String prefix;
        if (review.getRating() >= 4) {
            prefix = "谢谢你喜欢「" + review.getSpuTitle() + "」，也谢谢你的认可！";
        } else if (review.getRating() == 3) {
            prefix = "感谢你选择「" + review.getSpuTitle() + "」，也谢谢你的反馈。";
        } else {
            prefix = "非常抱歉这次「" + review.getSpuTitle() + "」没有达到你的期待。";
        }
        String content = review.getContent() == null ? "" : review.getContent();
        String focus = "";
        if (content.contains("分量") || content.contains("少")) {
            focus = "分量的问题我们已经记录，会重新核对出品标准。";
        } else if (content.contains("口味") || content.contains("咸") || content.contains("淡")) {
            focus = "口味问题我们会和厨房一起调整，下次可以备注你的偏好。";
        } else if (content.contains("配送") || content.contains("包装")) {
            focus = "包装与配送体验我们也会继续优化。";
        }
        return prefix + focus + "欢迎再给我们一次机会，随时联系门店。";
    }

    private long sumRevenue(List<Order> orders) {
        return orders.stream()
                .filter(order -> REVENUE_STATUSES.contains(order.getStatus()))
                .mapToLong(Order::getTotalCents)
                .sum();
    }

    private String yuan(long cents) {
        return "¥" + BigDecimal.valueOf(cents).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        return shopId;
    }
}
