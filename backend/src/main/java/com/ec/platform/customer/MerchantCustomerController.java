package com.ec.platform.customer;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/merchant/customers")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantCustomerController {

    private final MerchantCustomerService customerService;

    public MerchantCustomerController(MerchantCustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping("/segments")
    public ApiResponse<CustomerSegmentListDto> segments() {
        return ApiResponse.ok(customerService.segments());
    }

    @PostMapping("/remind")
    public ApiResponse<Map<String, Integer>> remind(@Valid @RequestBody RemindCustomersRequest request) {
        return ApiResponse.ok(Map.of("sent", customerService.remind(request)));
    }
}
