package com.ec.platform.address;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@PreAuthorize("hasRole('CONSUMER')")
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    @GetMapping
    public ApiResponse<List<AddressDto>> list() {
        return ApiResponse.ok(addressService.list());
    }

    @PostMapping
    public ApiResponse<AddressDto> create(@Valid @RequestBody AddressRequest request) {
        return ApiResponse.ok(addressService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<AddressDto> update(@PathVariable Long id,
                                          @Valid @RequestBody AddressRequest request) {
        return ApiResponse.ok(addressService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        addressService.delete(id);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/default")
    public ApiResponse<AddressDto> setDefault(@PathVariable Long id) {
        return ApiResponse.ok(addressService.setDefault(id));
    }
}
