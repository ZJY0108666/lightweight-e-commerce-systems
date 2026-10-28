package com.ec.platform.address;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class AddressService {

    private final AddressRepository addressRepository;

    public AddressService(AddressRepository addressRepository) {
        this.addressRepository = addressRepository;
    }

    @Transactional(readOnly = true)
    public List<AddressDto> list() {
        return addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(SecurityUtils.currentUserId())
                .stream()
                .map(AddressDto::from)
                .toList();
    }

    public AddressDto create(AddressRequest request) {
        Long userId = SecurityUtils.currentUserId();
        boolean firstAddress = addressRepository.countByUserId(userId) == 0;
        boolean makeDefault = firstAddress || request.isDefault();
        if (makeDefault) {
            addressRepository.clearDefault(userId);
        }

        Address address = new Address();
        address.setUserId(userId);
        address.setReceiver(request.receiver().trim());
        address.setPhone(request.phone().trim());
        address.setAddressLine(request.addressLine().trim());
        address.setDefault(makeDefault);
        return AddressDto.from(addressRepository.save(address));
    }

    public AddressDto update(Long id, AddressRequest request) {
        Long userId = SecurityUtils.currentUserId();
        Address address = getOwned(id, userId);
        if (request.isDefault()) {
            addressRepository.clearDefault(userId);
            address.setDefault(true);
        }
        address.setReceiver(request.receiver().trim());
        address.setPhone(request.phone().trim());
        address.setAddressLine(request.addressLine().trim());
        return AddressDto.from(addressRepository.save(address));
    }

    public void delete(Long id) {
        Long userId = SecurityUtils.currentUserId();
        Address address = getOwned(id, userId);
        boolean wasDefault = address.isDefault();
        addressRepository.delete(address);
        addressRepository.flush();

        if (wasDefault) {
            List<Address> remaining = addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(userId);
            if (!remaining.isEmpty()) {
                Address next = remaining.getFirst();
                next.setDefault(true);
                addressRepository.save(next);
            }
        }
    }

    public AddressDto setDefault(Long id) {
        Long userId = SecurityUtils.currentUserId();
        Address address = getOwned(id, userId);
        addressRepository.clearDefault(userId);
        address.setDefault(true);
        return AddressDto.from(addressRepository.save(address));
    }

    private Address getOwned(Long id, Long userId) {
        return addressRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "收货地址不存在"));
    }
}
