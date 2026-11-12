package com.ec.platform.review;

import com.ec.platform.audit.AdminAction;
import com.ec.platform.audit.OperationLogService;
import com.ec.platform.auth.EcUserPrincipal;
import com.ec.platform.catalog.ImageStorageService;
import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.message.MessageService;
import com.ec.platform.message.MessageType;
import com.ec.platform.order.AfterSale;
import com.ec.platform.order.AfterSaleRepository;
import com.ec.platform.order.AfterSaleType;
import com.ec.platform.order.Order;
import com.ec.platform.order.OrderItem;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.state.AfterSaleStatus;
import com.ec.platform.state.OrderStatus;
import com.ec.platform.user.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@Transactional
public class ReviewService {

    private static final Set<AfterSaleStatus> ACTIVE_AFTER_SALE = EnumSet.of(
            AfterSaleStatus.PENDING_MERCHANT_REVIEW,
            AfterSaleStatus.PENDING_BUYER_RETURN,
            AfterSaleStatus.PENDING_MERCHANT_RECEIPT,
            AfterSaleStatus.PENDING_RESHIP,
            AfterSaleStatus.REFUNDING
    );
    private static final int REVIEW_WINDOW_DAYS = 30;
    private static final int MAX_REVIEW_IMAGES = 3;
    private static final Pattern REVIEW_IMAGE_PATTERN =
            Pattern.compile("^/uploads/[0-9a-f]{32}\\.(jpg|jpeg|png|webp)$");

    private final ReviewRepository reviewRepository;
    private final ReviewReplyRepository reviewReplyRepository;
    private final ReviewReportRepository reviewReportRepository;
    private final OrderRepository orderRepository;
    private final AfterSaleRepository afterSaleRepository;
    private final MessageService messageService;
    private final OperationLogService operationLogService;
    private final ShopRepository shopRepository;
    private final SpuRepository spuRepository;
    private final ImageStorageService imageStorageService;

    public ReviewService(ReviewRepository reviewRepository,
                         ReviewReplyRepository reviewReplyRepository,
                         ReviewReportRepository reviewReportRepository,
                         OrderRepository orderRepository,
                         AfterSaleRepository afterSaleRepository,
                         MessageService messageService,
                         OperationLogService operationLogService,
                         ShopRepository shopRepository,
                         SpuRepository spuRepository,
                         ImageStorageService imageStorageService) {
        this.reviewRepository = reviewRepository;
        this.reviewReplyRepository = reviewReplyRepository;
        this.reviewReportRepository = reviewReportRepository;
        this.orderRepository = orderRepository;
        this.afterSaleRepository = afterSaleRepository;
        this.messageService = messageService;
        this.operationLogService = operationLogService;
        this.shopRepository = shopRepository;
        this.spuRepository = spuRepository;
        this.imageStorageService = imageStorageService;
    }

    public ReviewDto submit(String orderNo, SubmitReviewRequest request) {
        EcUserPrincipal principal = SecurityUtils.currentUser();
        // 锁住订单行：并发评价、评价与售后同时提交时串行化，避免重复评价或状态竞态
        Order order = orderRepository.findForUpdateByOrderNo(orderNo)
                .filter(candidate -> candidate.getUserId().equals(principal.getId()))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw new BusinessException("只有已完成且未退款的订单可以评价");
        }
        requireActiveShopForWrite(order.getShopId());

        LocalDateTime base = reviewBase(order);
        if (base == null) {
            throw new BusinessException("订单尚未完成，暂不能评价");
        }
        if (base.plusDays(REVIEW_WINDOW_DAYS).isBefore(LocalDateTime.now())) {
            throw new BusinessException("已超过完成后 30 天的评价期限");
        }
        Optional<AfterSale> afterSale = afterSaleRepository.findByOrderId(order.getId());
        if (afterSale.isPresent() && ACTIVE_AFTER_SALE.contains(afterSale.get().getStatus())) {
            throw new BusinessException("订单有进行中的售后，暂不能评价");
        }

        OrderItem item = order.getItems().stream()
                .filter(candidate -> candidate.getId().equals(request.orderItemId()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("订单明细不存在"));
        if (item.isReviewed() || reviewRepository.existsByOrderItemId(item.getId())) {
            throw new BusinessException("该订单明细已经评价过，每件商品只能评价一次");
        }

        String content = request.content().trim();
        if (content.isEmpty()) {
            throw new BusinessException("评价内容不能为空");
        }
        List<String> images = normalizeImages(request.images());

        Review review = new Review();
        review.setOrderItemId(item.getId());
        review.setOrderId(order.getId());
        review.setOrderNo(order.getOrderNo());
        review.setUserId(principal.getId());
        review.setUserNickname(principal.getNickname());
        review.setShopId(order.getShopId());
        review.setSpuId(item.getSpuId());
        review.setSkuId(item.getSkuId());
        review.setSpuTitle(item.getSpuTitle());
        review.setSkuName(item.getSkuName());
        review.setMainImage(item.getMainImage());
        review.setRating(request.rating());
        review.setContent(content);
        review.setImages(images.isEmpty() ? null : String.join(",", images));
        Review saved = reviewRepository.save(review);

        item.setReviewed(true);
        messageService.sendToShop(order.getShopId(), MessageType.REVIEW, "收到新的商品评价",
                "订单 " + order.getOrderNo() + " 的「" + item.getSpuTitle() + "」收到 "
                        + request.rating() + " 星评价。", "/merchant/reviews");
        return toDto(saved, principal);
    }

    @Transactional(readOnly = true)
    public List<ReviewDto> listForOrder(String orderNo) {
        Long userId = SecurityUtils.currentUserId();
        Order order = orderRepository.findByOrderNoAndUserId(orderNo, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        EcUserPrincipal viewer = SecurityUtils.currentUserOrNull();
        return reviewRepository.findByOrderIdAndUserIdOrderByIdAsc(order.getId(), userId).stream()
                .map(review -> toDto(review, viewer))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResult<ReviewDto> myReviews(int page, int size) {
        EcUserPrincipal viewer = SecurityUtils.currentUser();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Review> result = reviewRepository.findByUserIdOrderByCreatedAtDesc(viewer.getId(), pageable);
        return PageResult.of(result.map(review -> toDto(review, viewer)).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public ProductReviewsDto productReviews(Long spuId, int page, int size) {
        Shop shop = shopRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"));
        return productReviews(shop.getId(), spuId, page, size);
    }

    @Transactional(readOnly = true)
    public ProductReviewsDto productReviews(Long shopId, Long spuId, int page, int size) {
        requireActiveShop(shopId);
        spuRepository.findByIdAndShopIdAndStatus(spuId, shopId, SpuStatus.ON_SALE)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品不存在或已下架"));
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Review> result = reviewRepository.findBySpuIdAndHiddenFalseOrderByCreatedAtDesc(spuId, pageable);
        EcUserPrincipal viewer = SecurityUtils.currentUserOrNull();
        List<ReviewDto> items = result.getContent().stream()
                .map(review -> toDto(review, viewer))
                .toList();
        Double average = reviewRepository.averageRating(spuId);
        double rounded = average == null ? 0.0 : Math.round(average * 10) / 10.0;
        return new ProductReviewsDto(rounded, result.getTotalElements(), safePage, safeSize, items);
    }

    private Shop requireActiveShop(Long shopId) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在");
        }
        return shop;
    }

    private void requireActiveShopForWrite(Long shopId) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException("店铺已停用"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException("店铺已停用");
        }
    }

    public ReviewDto report(Long reviewId, ReportReviewRequest request) {
        EcUserPrincipal principal = SecurityUtils.currentUser();
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "评价不存在"));
        if (review.isHidden()) {
            throw new BusinessException("该评价已被隐藏，无需举报");
        }
        if (review.getUserId().equals(principal.getId())) {
            throw new BusinessException("不能举报自己的评价");
        }
        if (reviewReportRepository.findByReviewIdAndReporterId(reviewId, principal.getId()).isPresent()) {
            throw new BusinessException("你已经举报过这条评价，每人每条评价只能举报一次");
        }

        ReviewReport report = new ReviewReport();
        report.setReviewId(reviewId);
        report.setReporterId(principal.getId());
        report.setReporterNickname(principal.getNickname());
        report.setReason(request.reason().trim());
        report.setStatus(ReviewReportStatus.PENDING);
        reviewReportRepository.save(report);

        messageService.sendToShop(review.getShopId(), MessageType.REPORT, "店铺评价被举报",
                "评价「" + review.getSpuTitle() + "」收到消费者举报，等待平台处理。", "/merchant/reviews");
        return toDto(review, principal);
    }

    @Transactional(readOnly = true)
    public PageResult<ReviewDto> listForMerchant(String replyStatus, String keyword, int page, int size) {
        Long shopId = requireShopId();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Boolean replied = parseReplied(replyStatus);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<Review> result = reviewRepository.searchForMerchant(shopId, replied, normalizedKeyword, pageable);
        EcUserPrincipal viewer = SecurityUtils.currentUserOrNull();
        return PageResult.of(result.map(review -> toDto(review, viewer)).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    public ReviewDto reply(Long reviewId, ReplyReviewRequest request) {
        Long shopId = requireShopId();
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "评价不存在"));
        if (!review.getShopId().equals(shopId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "评价不存在");
        }
        if (review.isHidden()) {
            throw new BusinessException("评价已被平台隐藏，不能回复");
        }
        if (reviewReplyRepository.existsByReviewId(reviewId)) {
            throw new BusinessException("每条评价只能回复一次");
        }

        ReviewReply reply = new ReviewReply();
        reply.setReviewId(reviewId);
        reply.setShopId(shopId);
        reply.setContent(request.content().trim());
        reviewReplyRepository.save(reply);

        messageService.sendToUser(review.getUserId(), MessageType.REVIEW, "商家回复了你的评价",
                "你对「" + review.getSpuTitle() + "」的评价收到商家回复。",
                "/shops/" + review.getShopId() + "/products/" + review.getSpuId());
        return toDto(review, SecurityUtils.currentUserOrNull());
    }

    @Transactional(readOnly = true)
    public PageResult<ReviewDto> listForAdmin(Boolean hidden, String keyword, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<Review> result = reviewRepository.searchForAdmin(hidden, normalizedKeyword, pageable);
        EcUserPrincipal viewer = SecurityUtils.currentUserOrNull();
        return PageResult.of(result.map(review -> toDto(review, viewer)).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    public ReviewDto hideReview(Long reviewId, HideReviewRequest request) {
        EcUserPrincipal admin = SecurityUtils.currentUser();
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "评价不存在"));
        if (review.isHidden()) {
            throw new BusinessException("该评价已经是隐藏状态，隐藏为终态且本期不恢复");
        }
        applyHide(review, request.reason().trim(), admin);
        resolvePendingReports(review, request.reason().trim(), admin);
        operationLogService.record(AdminAction.HIDE_REVIEW, "REVIEW", review.getId(),
                review.getSpuTitle() + " / " + maskNickname(review.getUserNickname()), request.reason().trim());
        notifyHidden(review, request.reason().trim());
        return toDto(review, admin);
    }

    @Transactional(readOnly = true)
    public PageResult<ReportDto> listReports(String status, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        ReviewReportStatus parsed = parseReportStatus(status);
        Page<ReviewReport> result = parsed == null
                ? reviewReportRepository.findAllByOrderByCreatedAtDesc(pageable)
                : reviewReportRepository.findByStatusOrderByCreatedAtDesc(parsed, pageable);
        return PageResult.of(result.map(this::toReportDto).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    public ReportDto handleReport(Long reportId, HandleReportRequest request) {
        EcUserPrincipal admin = SecurityUtils.currentUser();
        ReviewReport report = reviewReportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "举报记录不存在"));
        if (report.getStatus() != ReviewReportStatus.PENDING) {
            throw new BusinessException("该举报已处理，不能重复处理");
        }
        Review review = reviewRepository.findById(report.getReviewId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "评价不存在"));

        String action = request.action().trim().toUpperCase();
        String reason = request.reason().trim();
        LocalDateTime now = LocalDateTime.now();
        if ("HIDE_REVIEW".equals(action)) {
            boolean newlyHidden = !review.isHidden();
            if (newlyHidden) {
                applyHide(review, reason, admin);
                operationLogService.record(AdminAction.HIDE_REVIEW, "REVIEW", review.getId(),
                        review.getSpuTitle() + " / " + maskNickname(review.getUserNickname()), reason);
            }
            List<ReviewReport> pending = reviewReportRepository.findByReviewIdAndStatus(
                    review.getId(), ReviewReportStatus.PENDING);
            for (ReviewReport item : pending) {
                item.setStatus(ReviewReportStatus.HIDDEN);
                item.setHandledBy(admin.getId());
                item.setHandledByName(admin.getNickname());
                item.setHandleReason(reason);
                item.setHandledAt(now);
                reviewReportRepository.save(item);
                notifyReporter(item, true, reason);
            }
            if (newlyHidden) {
                notifyHidden(review, reason);
            }
        } else if ("REJECT".equals(action)) {
            report.setStatus(ReviewReportStatus.REJECTED);
            report.setHandledBy(admin.getId());
            report.setHandledByName(admin.getNickname());
            report.setHandleReason(reason);
            report.setHandledAt(now);
            reviewReportRepository.save(report);
            notifyReporter(report, false, reason);
        } else {
            throw new BusinessException("处理动作只能是 HIDE_REVIEW 或 REJECT");
        }

        operationLogService.record(AdminAction.HANDLE_REPORT, "REPORT", report.getId(),
                review.getSpuTitle() + " / " + maskNickname(report.getReporterNickname()), reason);
        return toReportDto(report);
    }

    private void applyHide(Review review, String reason, EcUserPrincipal admin) {
        review.setHidden(true);
        review.setHiddenReason(reason);
        review.setHiddenAt(LocalDateTime.now());
        review.setHiddenBy(admin.getId());
        reviewRepository.save(review);
    }

    private void resolvePendingReports(Review review, String reason, EcUserPrincipal admin) {
        List<ReviewReport> pending = reviewReportRepository.findByReviewIdAndStatus(
                review.getId(), ReviewReportStatus.PENDING);
        LocalDateTime now = LocalDateTime.now();
        for (ReviewReport report : pending) {
            report.setStatus(ReviewReportStatus.HIDDEN);
            report.setHandledBy(admin.getId());
            report.setHandledByName(admin.getNickname());
            report.setHandleReason(reason);
            report.setHandledAt(now);
            reviewReportRepository.save(report);
            notifyReporter(report, true, reason);
        }
    }

    private void notifyHidden(Review review, String reason) {
        messageService.sendToUser(review.getUserId(), MessageType.REVIEW, "评价已被平台隐藏",
                "你对「" + review.getSpuTitle() + "」的评价已被平台隐藏。原因：" + reason,
                "/shops/" + review.getShopId() + "/products/" + review.getSpuId());
        messageService.sendToShop(review.getShopId(), MessageType.REVIEW, "本店评价被平台隐藏",
                "「" + review.getSpuTitle() + "」的一条评价已被平台隐藏。原因：" + reason,
                "/merchant/reviews");
    }

    private void notifyReporter(ReviewReport report, boolean hidden, String reason) {
        messageService.sendToUser(report.getReporterId(), MessageType.REPORT, "举报处理结果",
                hidden ? "你对一条评价的举报已处理：评价已隐藏。原因：" + reason
                        : "你对一条评价的举报已处理：举报被驳回。原因：" + reason,
                hidden ? "/shop/profile?tab=messages" : "/shop/profile?tab=messages");
    }

    private ReviewDto toDto(Review review, EcUserPrincipal viewer) {
        ReviewReplyDto replyDto = reviewReplyRepository.findByReviewId(review.getId())
                .map(ReviewReplyDto::from)
                .orElse(null);
        ReviewReport myReport = viewer == null ? null
                : reviewReportRepository.findByReviewIdAndReporterId(review.getId(), viewer.getId()).orElse(null);
        boolean canReport = viewer != null
                && viewer.getRole() == Role.CONSUMER
                && !review.isHidden()
                && !review.getUserId().equals(viewer.getId())
                && myReport == null;
        long pendingReports = reviewReportRepository.countByReviewIdAndStatus(
                review.getId(), ReviewReportStatus.PENDING);
        return new ReviewDto(
                review.getId(),
                review.getOrderItemId(),
                review.getOrderNo(),
                review.getSpuId(),
                review.getSpuTitle(),
                review.getSkuName(),
                review.getMainImage(),
                maskNickname(review.getUserNickname()),
                review.getRating(),
                review.getContent(),
                splitImages(review.getImages()),
                review.isHidden(),
                review.getHiddenReason(),
                review.getCreatedAt(),
                replyDto,
                myReport != null,
                canReport,
                myReport == null ? null : myReport.getStatus().name(),
                myReport == null ? null : myReport.getStatus().getLabel(),
                pendingReports,
                review.getShopId(),
                shopRepository.findById(review.getShopId()).map(Shop::getName).orElse(null)
        );
    }

    private ReportDto toReportDto(ReviewReport report) {
        Review review = reviewRepository.findById(report.getReviewId()).orElse(null);
        return new ReportDto(
                report.getId(),
                report.getReviewId(),
                review == null ? "（评价已不存在）" : review.getSpuTitle(),
                review == null ? "—" : review.getContent(),
                review == null ? 0 : review.getRating(),
                review == null ? "—" : maskNickname(review.getUserNickname()),
                maskNickname(report.getReporterNickname()),
                report.getReason(),
                report.getStatus(),
                report.getStatus().getLabel(),
                report.getHandledByName(),
                report.getHandleReason(),
                report.getHandledAt(),
                report.getCreatedAt(),
                review != null && review.isHidden(),
                review == null ? null : review.getHiddenReason()
        );
    }

    private LocalDateTime reviewBase(Order order) {
        LocalDateTime base = order.getCompletedAt();
        Optional<AfterSale> afterSale = afterSaleRepository.findByOrderId(order.getId());
        if (afterSale.isPresent()) {
            AfterSale record = afterSale.get();
            if (record.getType() == AfterSaleType.EXCHANGE
                    && record.getStatus() == AfterSaleStatus.COMPLETED
                    && record.getCompletedAt() != null
                    && (base == null || record.getCompletedAt().isAfter(base))) {
                base = record.getCompletedAt();
            }
        }
        return base;
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        return shopId;
    }

    private Boolean parseReplied(String replyStatus) {
        if (replyStatus == null || replyStatus.isBlank()) {
            return null;
        }
        return switch (replyStatus.trim().toUpperCase()) {
            case "UNREPLIED" -> false;
            case "REPLIED" -> true;
            default -> throw new BusinessException("回复状态筛选值不正确");
        };
    }

    private ReviewReportStatus parseReportStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return ReviewReportStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("举报状态不正确");
        }
    }

    private String maskNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            return "匿名用户";
        }
        String trimmed = nickname.trim();
        return trimmed.substring(0, 1) + "**";
    }

    public String uploadImage(MultipartFile file) {
        return imageStorageService.store(file);
    }

    private List<String> normalizeImages(List<String> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        if (images.size() > MAX_REVIEW_IMAGES) {
            throw new BusinessException("最多上传 3 张图片");
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String image : images) {
            if (image == null || image.isBlank()) {
                continue;
            }
            String url = image.trim();
            if (!REVIEW_IMAGE_PATTERN.matcher(url).matches()) {
                throw new BusinessException("评价图片地址不合法，请重新上传");
            }
            unique.add(url);
        }
        return new ArrayList<>(unique);
    }

    private List<String> splitImages(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(image -> !image.isEmpty())
                .toList();
    }
}
