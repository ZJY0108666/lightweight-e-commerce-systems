package com.ec.platform.config;

import com.ec.platform.auth.EcUserPrincipal;
import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.common.ApiResponse;
import com.ec.platform.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class ShopStatusFilter extends OncePerRequestFilter {

    private final ShopRepository shopRepository;
    private final ObjectMapper objectMapper;

    public ShopStatusFilter(ShopRepository shopRepository, ObjectMapper objectMapper) {
        this.shopRepository = shopRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (request.getRequestURI().startsWith("/api/merchant/")) {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null
                    && authentication.getPrincipal() instanceof EcUserPrincipal principal
                    && principal.getRole() == Role.MERCHANT
                    && principal.getShopId() != null) {
                Shop shop = shopRepository.findById(principal.getShopId()).orElse(null);
                if (shop == null || shop.getStatus() != ShopStatus.ACTIVE) {
                    response.setStatus(HttpStatus.FORBIDDEN.value());
                    response.setContentType("application/json;charset=UTF-8");
                    objectMapper.writeValue(response.getWriter(),
                            ApiResponse.error(HttpStatus.FORBIDDEN.value(), "店铺已停用"));
                    return;
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
