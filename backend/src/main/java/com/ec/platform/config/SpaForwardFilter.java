package com.ec.platform.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 前端使用 history 路由，打包为单体 jar 后刷新 /orders 等深链接会落到后端。
 * 非 API、非静态资源的 GET 请求统一转发到 index.html，由前端路由接管。
 */
@Component
public class SpaForwardFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean pageRequest = "GET".equals(request.getMethod())
                && !path.contains(".")
                && !path.startsWith("/api/")
                && !path.startsWith("/h2-console")
                && !path.startsWith("/uploads/")
                && !path.startsWith("/v3/")
                && !path.startsWith("/swagger-ui")
                && !"/error".equals(path);
        if (pageRequest) {
            request.getRequestDispatcher("/index.html").forward(request, response);
            return;
        }
        chain.doFilter(request, response);
    }
}
