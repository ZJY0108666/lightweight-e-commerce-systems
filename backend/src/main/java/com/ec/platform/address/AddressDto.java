package com.ec.platform.address;

public record AddressDto(Long id, String receiver, String phone, String addressLine, boolean isDefault) {

    public static AddressDto from(Address address) {
        return new AddressDto(
                address.getId(),
                address.getReceiver(),
                address.getPhone(),
                address.getAddressLine(),
                address.isDefault()
        );
    }
}
