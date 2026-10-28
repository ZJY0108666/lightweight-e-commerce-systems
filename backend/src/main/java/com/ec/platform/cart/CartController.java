package com.ec.platform.cart;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cart")
@PreAuthorize("hasRole('CONSUMER')")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ApiResponse<List<CartItemDto>> list() {
        return ApiResponse.ok(cartService.list());
    }

    @GetMapping("/count")
    public ApiResponse<Map<String, Long>> count() {
        return ApiResponse.ok(Map.of("count", cartService.count()));
    }

    @PostMapping
    public ApiResponse<CartItemDto> add(@Valid @RequestBody AddCartRequest request) {
        return ApiResponse.ok(cartService.add(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<CartItemDto> update(@PathVariable Long id,
                                           @Valid @RequestBody UpdateCartRequest request) {
        return ApiResponse.ok(cartService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> remove(@PathVariable Long id) {
        cartService.remove(id);
        return ApiResponse.ok();
    }
}
