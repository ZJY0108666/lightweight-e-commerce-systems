package com.ec.platform.admin;

import com.ec.platform.audit.AdminAction;
import com.ec.platform.audit.OperationLogService;
import com.ec.platform.catalog.Category;
import com.ec.platform.catalog.CategoryRepository;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.common.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class AdminCatalogService {

    private final CategoryRepository categoryRepository;
    private final SpuRepository spuRepository;
    private final OperationLogService operationLogService;

    public AdminCatalogService(CategoryRepository categoryRepository,
                               SpuRepository spuRepository,
                               OperationLogService operationLogService) {
        this.categoryRepository = categoryRepository;
        this.spuRepository = spuRepository;
        this.operationLogService = operationLogService;
    }

    @Transactional(readOnly = true)
    public List<AdminCategoryDto> listCategories() {
        return categoryRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(category -> AdminCategoryDto.from(category,
                        spuRepository.countByCategoryId(category.getId())))
                .toList();
    }

    public AdminCategoryDto createCategory(SaveCategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessException(HttpStatus.CONFLICT, "分类名称已存在");
        }
        Category category = new Category();
        category.setName(name);
        category.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        category.setActive(request.active() == null || request.active());
        Category saved = categoryRepository.save(category);
        operationLogService.record(AdminAction.CREATE_CATEGORY, "CATEGORY", saved.getId(),
                saved.getName(), "新增一级分类");
        return AdminCategoryDto.from(saved, 0);
    }

    public AdminCategoryDto updateCategory(Long id, SaveCategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "分类不存在"));
        String name = request.name().trim();
        categoryRepository.findByNameIgnoreCase(name).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new BusinessException(HttpStatus.CONFLICT, "分类名称已存在");
            }
        });
        category.setName(name);
        if (request.sortOrder() != null) {
            category.setSortOrder(request.sortOrder());
        }
        if (request.active() != null) {
            category.setActive(request.active());
        }
        Category saved = categoryRepository.save(category);
        operationLogService.record(AdminAction.UPDATE_CATEGORY, "CATEGORY", saved.getId(),
                saved.getName(), request.active() != null && !request.active()
                        ? "停用一级分类" : "编辑一级分类");
        return AdminCategoryDto.from(saved, spuRepository.countByCategoryId(saved.getId()));
    }

    @Transactional(readOnly = true)
    public PageResult<AdminProductDto> listProducts(String status, String keyword, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "id"));
        SpuStatus parsedStatus = parseStatus(status);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<Spu> result = spuRepository.searchForAdmin(parsedStatus, normalizedKeyword, pageable);
        return PageResult.of(result.map(AdminProductDto::from).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    public AdminProductDto forceOff(Long id, ForceOffProductRequest request) {
        Spu spu = findSpu(id);
        if (spu.getStatus() == SpuStatus.FORCED_OFF) {
            throw new BusinessException("商品已经是平台强制下架状态");
        }
        spu.setPreForceStatus(spu.getStatus());
        spu.setStatus(SpuStatus.FORCED_OFF);
        spu.setForceOffReason(request.reason().trim());
        spu.setForceOffAt(LocalDateTime.now());
        spu.setForcedOffBy(SecurityUtils.currentUserId());
        Spu saved = spuRepository.save(spu);
        operationLogService.record(AdminAction.FORCE_OFF_PRODUCT, "PRODUCT", saved.getId(),
                saved.getTitle(), request.reason().trim());
        return AdminProductDto.from(saved);
    }

    public AdminProductDto restore(Long id, ForceOffProductRequest request) {
        Spu spu = findSpu(id);
        if (spu.getStatus() != SpuStatus.FORCED_OFF) {
            throw new BusinessException("商品不在平台强制下架状态，无需恢复");
        }
        SpuStatus restoreStatus = spu.getPreForceStatus() == null
                ? SpuStatus.OFF_SALE : spu.getPreForceStatus();
        spu.setStatus(restoreStatus);
        spu.setPreForceStatus(null);
        spu.setForceOffReason(null);
        spu.setForceOffAt(null);
        spu.setForcedOffBy(null);
        Spu saved = spuRepository.save(spu);
        operationLogService.record(AdminAction.RESTORE_PRODUCT, "PRODUCT", saved.getId(),
                saved.getTitle(), request.reason().trim());
        return AdminProductDto.from(saved);
    }

    private Spu findSpu(Long id) {
        return spuRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品不存在"));
    }

    private SpuStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return SpuStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("商品状态不正确");
        }
    }
}
