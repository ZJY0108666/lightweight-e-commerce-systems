package com.ec.platform.catalog;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.stock.StockChangeSource;
import com.ec.platform.stock.StockLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class MerchantCatalogService {

    private final ShopRepository shopRepository;
    private final CategoryRepository categoryRepository;
    private final SpuRepository spuRepository;
    private final SkuRepository skuRepository;
    private final StockLogService stockLogService;
    private final ImageStorageService imageStorageService;

    public MerchantCatalogService(ShopRepository shopRepository,
                                  CategoryRepository categoryRepository,
                                  SpuRepository spuRepository,
                                  SkuRepository skuRepository,
                                  StockLogService stockLogService,
                                  ImageStorageService imageStorageService) {
        this.shopRepository = shopRepository;
        this.categoryRepository = categoryRepository;
        this.spuRepository = spuRepository;
        this.skuRepository = skuRepository;
        this.stockLogService = stockLogService;
        this.imageStorageService = imageStorageService;
    }

    @Transactional(readOnly = true)
    public MerchantShopDto getShop() {
        return MerchantShopDto.from(requireShop());
    }

    public MerchantShopDto updateShop(UpdateShopRequest request) {
        Shop shop = requireShop();
        shop.setName(request.name().trim());
        shop.setIntro(trimToNull(request.intro()));
        shop.setContact(trimToNull(request.contact()));
        shop.setReturnAddress(trimToNull(request.returnAddress()));
        return MerchantShopDto.from(shopRepository.save(shop));
    }

    @Transactional(readOnly = true)
    public PageResult<MerchantProductSummaryDto> listProducts(String status, String keyword, int page, int size) {
        Long shopId = requireShopId();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "id"));
        SpuStatus parsedStatus = parseFilterStatus(status);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<Spu> result = spuRepository.searchForMerchant(shopId, parsedStatus, normalizedKeyword, pageable);
        return PageResult.of(result.map(this::toSummary).getContent(), result.getTotalElements(), safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public MerchantProductDetailDto getProduct(Long id) {
        Spu spu = ownSpu(id);
        return toDetail(spu);
    }

    public MerchantProductDetailDto create(SaveProductRequest request) {
        Shop shop = requireShop();
        Category category = activeCategory(request.categoryId());
        SpuStatus status = parseSaveStatus(request.status(), true);
        validateSkuNames(request.skus());

        Spu spu = new Spu();
        spu.setShop(shop);
        spu.setCategory(category);
        applyFields(spu, request);
        spu.setStatus(status);
        List<StockChange> changes = new ArrayList<>();
        for (SaveSkuRequest skuRequest : request.skus()) {
            Sku sku = new Sku();
            sku.setName(skuRequest.name().trim());
            sku.setPriceCents(skuRequest.priceCents());
            sku.setStock(skuRequest.stock());
            sku.setActive(skuRequest.active() == null || skuRequest.active());
            spu.addSku(sku);
            if (sku.getStock() > 0) {
                changes.add(new StockChange(sku, 0, sku.getStock(),
                        StockChangeSource.PRODUCT_CREATE, "新建商品初始化库存"));
            }
        }
        ensureActiveSku(spu);
        Spu saved = spuRepository.saveAndFlush(spu);
        recordChanges(changes);
        return toDetail(saved);
    }

    public MerchantProductDetailDto update(Long id, SaveProductRequest request) {
        Spu spu = ownSpu(id);
        Category category;
        if (!spu.getCategory().getId().equals(request.categoryId())) {
            category = activeCategory(request.categoryId());
        } else {
            category = spu.getCategory();
        }
        validateSkuNames(request.skus());
        applyStatus(spu, request.status());
        spu.setCategory(category);
        applyFields(spu, request);

        Map<Long, Sku> existing = new LinkedHashMap<>();
        for (Sku sku : spu.getSkus()) {
            existing.put(sku.getId(), sku);
        }
        List<StockChange> changes = new ArrayList<>();
        for (SaveSkuRequest skuRequest : request.skus()) {
            boolean active = skuRequest.active() == null || skuRequest.active();
            if (skuRequest.id() == null) {
                Sku sku = new Sku();
                sku.setName(skuRequest.name().trim());
                sku.setPriceCents(skuRequest.priceCents());
                sku.setStock(skuRequest.stock());
                sku.setActive(active);
                spu.addSku(sku);
                if (sku.getStock() > 0) {
                    changes.add(new StockChange(sku, 0, sku.getStock(),
                            StockChangeSource.PRODUCT_CREATE, "商品编辑新增 SKU 库存"));
                }
                continue;
            }
            Sku sku = existing.get(skuRequest.id());
            if (sku == null) {
                throw new BusinessException("SKU 不属于当前商品：" + skuRequest.id());
            }
            sku.setName(skuRequest.name().trim());
            sku.setPriceCents(skuRequest.priceCents());
            if (sku.getStock() != skuRequest.stock()) {
                changes.add(new StockChange(sku, sku.getStock(), skuRequest.stock(),
                        StockChangeSource.PRODUCT_EDIT, "商品编辑调整库存"));
                sku.setStock(skuRequest.stock());
            }
            sku.setActive(active);
        }
        ensureActiveSku(spu);
        Spu saved = spuRepository.saveAndFlush(spu);
        recordChanges(changes);
        return toDetail(saved);
    }

    public MerchantProductDetailDto updateStatus(Long id, UpdateProductStatusRequest request) {
        Spu spu = ownSpu(id);
        if (spu.getStatus() == SpuStatus.FORCED_OFF) {
            throw new BusinessException("平台强制下架期间，商家不能自行修改上架状态");
        }
        SpuStatus status = parseSaveStatus(request.status(), false);
        if (status == SpuStatus.ON_SALE && spu.getSkus().stream().noneMatch(Sku::isActive)) {
            throw new BusinessException("至少需要一个启用的 SKU 才能上架");
        }
        spu.setStatus(status);
        return toDetail(spuRepository.save(spu));
    }

    public Map<String, String> uploadImage(MultipartFile file) {
        return Map.of("url", imageStorageService.store(file));
    }

    private void applyFields(Spu spu, SaveProductRequest request) {
        spu.setTitle(request.title().trim());
        spu.setSubtitle(trimToNull(request.subtitle()));
        spu.setDescription(trimToNull(request.description()));
        spu.setMainImage(request.mainImage().trim());
        spu.setCalories(Math.max(0, request.calories() == null ? 0 : request.calories()));
        spu.setProteinGrams(Math.max(0, request.proteinGrams() == null ? 0 : request.proteinGrams()));
        spu.setCarbsGrams(Math.max(0, request.carbsGrams() == null ? 0 : request.carbsGrams()));
        spu.setFatGrams(Math.max(0, request.fatGrams() == null ? 0 : request.fatGrams()));
        spu.setAllergens(trimToNull(request.allergens()));
        spu.setDietTags(normalizeTags(request.dietTags()));
        spu.setGoalTags(normalizeTags(request.goalTags()));
    }

    private String normalizeTags(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.replace(" ", "").toUpperCase();
    }

    private void applyStatus(Spu spu, String requestedStatus) {
        if (requestedStatus == null || requestedStatus.isBlank()) {
            return;
        }
        SpuStatus requested = parseAnyStatus(requestedStatus);
        if (requested == SpuStatus.FORCED_OFF) {
            if (spu.getStatus() != SpuStatus.FORCED_OFF) {
                throw new BusinessException("强制下架只能由平台管理员执行");
            }
            return;
        }
        if (spu.getStatus() == SpuStatus.FORCED_OFF) {
            throw new BusinessException("平台强制下架期间，商家不能自行修改上架状态");
        }
        spu.setStatus(requested);
    }

    private void validateSkuNames(List<SaveSkuRequest> skus) {
        Set<String> names = new HashSet<>();
        for (SaveSkuRequest sku : skus) {
            String normalized = sku.name().trim().toLowerCase(Locale.ROOT);
            if (normalized.isEmpty()) {
                throw new BusinessException("SKU 名称不能为空");
            }
            if (!names.add(normalized)) {
                throw new BusinessException("SKU 名称不能重复：" + sku.name().trim());
            }
        }
    }

    private void ensureActiveSku(Spu spu) {
        if (spu.getSkus().isEmpty()) {
            throw new BusinessException("至少需要一个 SKU");
        }
        if (spu.getSkus().stream().noneMatch(Sku::isActive)) {
            throw new BusinessException("至少需要一个启用的 SKU");
        }
    }

    private void recordChanges(List<StockChange> changes) {
        for (StockChange change : changes) {
            stockLogService.record(change.sku(), change.before(), change.after(),
                    change.source(), change.reason(), SecurityUtils.currentNicknameOrSystem());
        }
    }

    private Spu ownSpu(Long id) {
        Long shopId = requireShopId();
        return spuRepository.findByIdAndShopId(id, shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品不存在"));
    }

    private Shop requireShop() {
        Long shopId = requireShopId();
        return shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"));
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        return shopId;
    }

    private Category activeCategory(Long categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "分类不存在"));
        if (!category.isActive()) {
            throw new BusinessException("分类已停用，不能选用");
        }
        return category;
    }

    private SpuStatus parseSaveStatus(String status, boolean allowDefault) {
        if (status == null || status.isBlank()) {
            if (allowDefault) {
                return SpuStatus.ON_SALE;
            }
            throw new BusinessException("商品状态不能为空");
        }
        SpuStatus parsed = parseAnyStatus(status);
        if (parsed == SpuStatus.FORCED_OFF) {
            throw new BusinessException("强制下架只能由平台管理员执行");
        }
        return parsed;
    }

    private SpuStatus parseFilterStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        return parseAnyStatus(status);
    }

    private SpuStatus parseAnyStatus(String status) {
        try {
            return SpuStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("商品状态不正确");
        }
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private MerchantProductSummaryDto toSummary(Spu spu) {
        return new MerchantProductSummaryDto(
                spu.getId(),
                spu.getTitle(),
                spu.getSubtitle(),
                spu.getMainImage(),
                spu.getCategory().getId(),
                spu.getCategory().getName(),
                spu.getStatus(),
                spu.getStatus().getLabel(),
                spu.getForceOffReason(),
                minPrice(spu),
                totalStock(spu),
                spu.getSkus().size(),
                spu.getCreatedAt()
        );
    }

    private MerchantProductDetailDto toDetail(Spu spu) {
        List<MerchantSkuDto> skus = spu.getSkus().stream().map(MerchantSkuDto::from).toList();
        return new MerchantProductDetailDto(
                spu.getId(),
                spu.getTitle(),
                spu.getSubtitle(),
                spu.getDescription(),
                spu.getMainImage(),
                spu.getCategory().getId(),
                spu.getCategory().getName(),
                spu.getStatus(),
                spu.getStatus().getLabel(),
                spu.getForceOffReason(),
                spu.getCreatedAt(),
                spu.getCalories(),
                spu.getProteinGrams(),
                spu.getCarbsGrams(),
                spu.getFatGrams(),
                spu.getAllergens(),
                spu.getDietTags(),
                spu.getGoalTags(),
                skus
        );
    }

    private long minPrice(Spu spu) {
        return spu.getSkus().stream()
                .filter(Sku::isActive)
                .mapToLong(Sku::getPriceCents)
                .min()
                .orElse(0L);
    }

    private int totalStock(Spu spu) {
        return spu.getSkus().stream()
                .filter(Sku::isActive)
                .mapToInt(Sku::getStock)
                .sum();
    }

    private record StockChange(Sku sku, int before, int after,
                               StockChangeSource source, String reason) {
    }
}
