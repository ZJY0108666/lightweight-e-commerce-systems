package com.ec.platform.catalog;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.review.ReviewRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final ShopRepository shopRepository;
    private final CategoryRepository categoryRepository;
    private final SpuRepository spuRepository;
    private final ReviewRepository reviewRepository;

    public CatalogService(ShopRepository shopRepository,
                          CategoryRepository categoryRepository,
                          SpuRepository spuRepository,
                          ReviewRepository reviewRepository) {
        this.shopRepository = shopRepository;
        this.categoryRepository = categoryRepository;
        this.spuRepository = spuRepository;
        this.reviewRepository = reviewRepository;
    }

    public List<CategoryDto> listCategories() {
        return categoryRepository.findByActiveTrueOrderBySortOrderAscIdAsc()
                .stream()
                .map(CategoryDto::from)
                .toList();
    }

    public ShopDto getShop() {
        Shop shop = shopRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"));
        return ShopDto.from(shop);
    }

    public PageResult<ProductSummaryDto> listProducts(String keyword,
                                                      Long categoryId,
                                                      String sort,
                                                      Long minPriceCents,
                                                      Long maxPriceCents,
                                                      Boolean inStock,
                                                      String goal,
                                                      String dietTag,
                                                      int page,
                                                      int size) {
        if ((minPriceCents != null && minPriceCents < 0)
                || (maxPriceCents != null && maxPriceCents < 0)
                || (minPriceCents != null && maxPriceCents != null && minPriceCents > maxPriceCents)) {
            throw new BusinessException("价格区间不正确");
        }
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<Spu> products;
        if (normalizedKeyword == null && categoryId == null) {
            products = spuRepository.findByStatusOrderByIdDesc(SpuStatus.ON_SALE);
        } else if (normalizedKeyword == null) {
            products = spuRepository.findByStatusAndCategoryIdOrderByIdDesc(SpuStatus.ON_SALE, categoryId);
        } else if (categoryId == null) {
            products = spuRepository.searchByKeywordOnly(SpuStatus.ON_SALE, normalizedKeyword);
        } else {
            products = spuRepository.searchByKeyword(SpuStatus.ON_SALE, normalizedKeyword, categoryId);
        }

        if (minPriceCents != null || maxPriceCents != null || Boolean.TRUE.equals(inStock)
                || hasText(goal) || hasText(dietTag)) {
            products = new ArrayList<>(products.stream()
                    .filter(spu -> minPriceCents == null || minPrice(spu) >= minPriceCents)
                    .filter(spu -> maxPriceCents == null || minPrice(spu) <= maxPriceCents)
                    .filter(spu -> !Boolean.TRUE.equals(inStock) || totalStock(spu) > 0)
                    .filter(spu -> matchesTag(spu.getGoalTags(), goal))
                    .filter(spu -> matchesTag(spu.getDietTags(), dietTag))
                    .toList());
        }

        Comparator<Spu> comparator = switch (sort == null ? "newest" : sort) {
            case "priceAsc" -> Comparator.comparingLong(this::minPrice);
            case "priceDesc" -> Comparator.comparingLong(this::minPrice).reversed();
            default -> Comparator.comparing(Spu::getId).reversed();
        };
        products.sort(comparator);

        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        int from = Math.min((safePage - 1) * safeSize, products.size());
        int to = Math.min(from + safeSize, products.size());

        List<ProductSummaryDto> items = products.subList(from, to).stream()
                .map(this::toSummary)
                .toList();
        return PageResult.of(items, products.size(), safePage, safeSize);
    }

    public ProductDetailDto getProduct(Long id) {
        Spu spu = spuRepository.findByIdAndStatus(id, SpuStatus.ON_SALE)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品不存在或已下架"));
        List<SkuDto> skus = spu.getSkus().stream()
                .filter(Sku::isActive)
                .map(SkuDto::from)
                .toList();
        Double average = reviewRepository.averageRating(spu.getId());
        long reviewCount = reviewRepository.countBySpuIdAndHiddenFalse(spu.getId());
        return new ProductDetailDto(
                spu.getId(),
                spu.getTitle(),
                spu.getSubtitle(),
                spu.getDescription(),
                spu.getMainImage(),
                spu.getCategory().getId(),
                spu.getCategory().getName(),
                spu.getShop().getName(),
                minPrice(spu),
                totalStock(spu),
                totalStock(spu) <= 0,
                skus,
                average == null ? 0.0 : Math.round(average * 10) / 10.0,
                reviewCount,
                spu.getCalories(),
                spu.getProteinGrams(),
                spu.getCarbsGrams(),
                spu.getFatGrams(),
                spu.getAllergens(),
                spu.getDietTags(),
                spu.getGoalTags()
        );
    }

    public ProductSummaryDto toSummary(Spu spu) {
        int stock = totalStock(spu);
        return new ProductSummaryDto(
                spu.getId(),
                spu.getTitle(),
                spu.getSubtitle(),
                spu.getMainImage(),
                minPrice(spu),
                stock,
                stock <= 0,
                spu.getStatus() == SpuStatus.ON_SALE,
                spu.getCategory().getId(),
                spu.getCategory().getName(),
                spu.getCalories(),
                spu.getProteinGrams(),
                spu.getDietTags(),
                spu.getGoalTags()
        );
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private boolean matchesTag(String csv, String tag) {
        if (!hasText(tag)) {
            return true;
        }
        if (csv == null || csv.isBlank()) {
            return false;
        }
        String normalizedCsv = "," + csv.replace(" ", "").toUpperCase() + ",";
        return normalizedCsv.contains("," + tag.trim().toUpperCase() + ",");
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
}
