package com.ec.platform.config;

import com.ec.platform.auth.EcUserPrincipal;
import com.ec.platform.common.ApiResponse;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import com.ec.platform.user.UserStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class AccountStatusFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public AccountStatusFilter(UserRepository userRepository, ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/assets/")
                || uri.startsWith("/uploads/")
                || uri.startsWith("/products/")
                || "/api/health".equals(uri)
                || "/favicon.ico".equals(uri)
                || "/favicon.svg".equals(uri)
                || "/icons.svg".equals(uri);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof EcUserPrincipal principal) {
            User user = userRepository.findById(principal.getId()).orElse(null);
            if (user == null || user.getStatus() != UserStatus.ACTIVE) {
                reject(request, response, "账号已被禁用，请联系管理员");
                return;
            }
            if (!user.getPasswordHash().equals(principal.getPassword())) {
                reject(request, response, "密码已变更，请重新登录");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, String message)
            throws IOException {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(),
                ApiResponse.error(HttpStatus.UNAUTHORIZED.value(), message));
    }
}
