package com.ec.platform.catalog;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.review.ReviewRepository;
import com.ec.platform.catalog.ShopStatus;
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

    public List<ShopDto> listShops() {
        return shopRepository.findByStatusOrderByIdAsc(ShopStatus.ACTIVE).stream()
                .map(ShopDto::from)
                .toList();
    }

    public ShopDto getShop() {
        return getShop(defaultShopId());
    }

    public ShopDto getShop(Long shopId) {
        return ShopDto.from(requireActiveShop(shopId));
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
        return listProducts(defaultShopId(), keyword, categoryId, sort,
                minPriceCents, maxPriceCents, inStock, goal, dietTag, page, size);
    }

    public PageResult<ProductSummaryDto> listProducts(Long shopId,
                                                      String keyword,
                                                      Long categoryId,
                                                      String sort,
                                                      Long minPriceCents,
                                                      Long maxPriceCents,
                                                      Boolean inStock,
                                                      String goal,
                                                      String dietTag,
                                                      int page,
                                                      int size) {
        return listProducts(shopId, keyword, categoryId, sort, minPriceCents, maxPriceCents,
                inStock, goal, dietTag, null, null, page, size);
    }

    public PageResult<ProductSummaryDto> listProducts(Long shopId,
                                                      String keyword,
                                                      Long categoryId,
                                                      String sort,
                                                      Long minPriceCents,
                                                      Long maxPriceCents,
                                                      Boolean inStock,
                                                      String goal,
                                                      String dietTag,
                                                      Integer maxCalories,
                                                      Integer minProteinGrams,
                                                      int page,
                                                      int size) {
        requireActiveShop(shopId);
        validatePriceRange(minPriceCents, maxPriceCents);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<Spu> products;
        if (normalizedKeyword == null && categoryId == null) {
            products = spuRepository.findByShopIdAndStatusOrderByIdDesc(shopId, SpuStatus.ON_SALE);
        } else if (normalizedKeyword == null) {
            products = spuRepository.findByShopIdAndStatusAndCategoryIdOrderByIdDesc(
                    shopId, SpuStatus.ON_SALE, categoryId);
        } else if (categoryId == null) {
            products = spuRepository.searchByKeywordOnlyForShop(
                    shopId, SpuStatus.ON_SALE, normalizedKeyword);
        } else {
            products = spuRepository.searchByKeywordForShop(
                    shopId, SpuStatus.ON_SALE, normalizedKeyword, categoryId);
        }

        return filterSortAndPage(products, sort, minPriceCents, maxPriceCents, inStock,
                goal, dietTag, maxCalories, minProteinGrams, page, size);
    }

    public PageResult<ProductSummaryDto> searchAllShops(String keyword,
                                                        Long categoryId,
                                                        String sort,
                                                        Long minPriceCents,
                                                        Long maxPriceCents,
                                                        Boolean inStock,
                                                        String goal,
                                                        String dietTag,
                                                        Integer maxCalories,
                                                        Integer minProteinGrams,
                                                        int page,
                                                        int size) {
        validatePriceRange(minPriceCents, maxPriceCents);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<Spu> products = spuRepository.searchAcrossActiveShops(
                SpuStatus.ON_SALE, normalizedKeyword, categoryId);
        return filterSortAndPage(products, sort, minPriceCents, maxPriceCents, inStock,
                goal, dietTag, maxCalories, minProteinGrams, page, size);
    }

    private void validatePriceRange(Long minPriceCents, Long maxPriceCents) {
        if ((minPriceCents != null && minPriceCents < 0)
                || (maxPriceCents != null && maxPriceCents < 0)
                || (minPriceCents != null && maxPriceCents != null && minPriceCents > maxPriceCents)) {
            throw new BusinessException("价格区间不正确");
        }
    }

    private PageResult<ProductSummaryDto> filterSortAndPage(List<Spu> rawProducts,
                                                            String sort,
                                                            Long minPriceCents,
                                                            Long maxPriceCents,
                                                            Boolean inStock,
                                                            String goal,
                                                            String dietTag,
                                                            Integer maxCalories,
                                                            Integer minProteinGrams,
                                                            int page,
                                                            int size) {
        List<Spu> products = new ArrayList<>(rawProducts.stream()
                .filter(spu -> minPriceCents == null || minPrice(spu) >= minPriceCents)
                .filter(spu -> maxPriceCents == null || minPrice(spu) <= maxPriceCents)
                .filter(spu -> !Boolean.TRUE.equals(inStock) || totalStock(spu) > 0)
                .filter(spu -> matchesTag(spu.getGoalTags(), goal))
                .filter(spu -> matchesTag(spu.getDietTags(), dietTag))
                .filter(spu -> maxCalories == null || (spu.getCalories() > 0 && spu.getCalories() <= maxCalories))
                .filter(spu -> minProteinGrams == null || spu.getProteinGrams() >= minProteinGrams)
                .toList());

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
        return getProduct(defaultShopId(), id);
    }

    public ProductDetailDto getProduct(Long shopId, Long id) {
        requireActiveShop(shopId);
        Spu spu = spuRepository.findByIdAndShopIdAndStatus(id, shopId, SpuStatus.ON_SALE)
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
                spu.getGoalTags(),
                spu.getShop().getId(),
                spu.getShop().getName(),
                spu.getAllergens()
        );
    }

    private Long defaultShopId() {
        return shopRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"))
                .getId();
    }

    private Shop requireActiveShop(Long shopId) {
        if (shopId == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在");
        }
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在");
        }
        return shop;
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
