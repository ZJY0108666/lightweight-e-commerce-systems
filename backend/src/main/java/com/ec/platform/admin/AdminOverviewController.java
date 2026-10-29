package com.ec.platform.admin;

import com.ec.platform.audit.OperationLogDto;
import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOverviewController {

    private final AdminOverviewService adminOverviewService;

    public AdminOverviewController(AdminOverviewService adminOverviewService) {
        this.adminOverviewService = adminOverviewService;
    }

    @GetMapping("/overview")
    public ApiResponse<AdminOverviewDto> overview() {
        return ApiResponse.ok(adminOverviewService.overview());
    }

    @GetMapping("/logs")
    public ApiResponse<PageResult<OperationLogDto>> logs(
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminOverviewService.logs(action, page, size));
    }
}
