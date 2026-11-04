package com.ec.platform.admin;

import com.ec.platform.audit.AdminAction;
import com.ec.platform.audit.OperationLogService;
import com.ec.platform.auth.LoginAttemptService;
import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.user.Role;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import com.ec.platform.user.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
@Transactional
public class AdminAccountService {

    private final UserRepository userRepository;
    private final ShopRepository shopRepository;
    private final PasswordEncoder passwordEncoder;
    private final OperationLogService operationLogService;
    private final LoginAttemptService loginAttemptService;

    public AdminAccountService(UserRepository userRepository,
                               ShopRepository shopRepository,
                               PasswordEncoder passwordEncoder,
                               OperationLogService operationLogService,
                               LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.shopRepository = shopRepository;
        this.passwordEncoder = passwordEncoder;
        this.operationLogService = operationLogService;
        this.loginAttemptService = loginAttemptService;
    }

    @Transactional(readOnly = true)
    public PageResult<AdminUserDto> list(String role, String keyword, String status, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "id"));
        Role parsedRole = parseRole(role);
        UserStatus parsedStatus = parseStatus(status, false);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<User> result = userRepository.searchByRole(parsedRole, parsedStatus, normalizedKeyword, pageable);
        return PageResult.of(result.map(user -> AdminUserDto.from(user, shopName(user.getShopId())))
                        .getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    public AdminUserDto updateStatus(Long id, UpdateUserStatusRequest request) {
        User user = manageableUser(id);
        UserStatus status = parseStatus(request.status(), true);
        if (user.getStatus() == status) {
            throw new BusinessException("账号已经是该状态，无需重复操作");
        }
        user.setStatus(status);
        user.setStatusReason(request.reason().trim());
        user.setStatusChangedAt(LocalDateTime.now());
        User saved = userRepository.save(user);
        operationLogService.record(status == UserStatus.DISABLED
                        ? AdminAction.DISABLE_USER : AdminAction.RESTORE_USER,
                "USER", user.getId(),
                user.getUsername() + " / " + user.getRole().getLabel(),
                request.reason().trim());
        return AdminUserDto.from(saved, shopName(saved.getShopId()));
    }

    public AdminUserDto resetPassword(Long id, ResetPasswordRequest request) {
        User user = manageableUser(id);
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        User saved = userRepository.save(user);
        loginAttemptService.reset(user.getUsername());
        operationLogService.record(AdminAction.RESET_PASSWORD, "USER", user.getId(),
                user.getUsername() + " / " + user.getRole().getLabel(), "管理员重置账号密码");
        return AdminUserDto.from(saved, shopName(saved.getShopId()));
    }

    public AdminUserDto createMerchant(CreateMerchantRequest request) {
        String username = request.username().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException(HttpStatus.CONFLICT, "用户名已存在");
        }
        if (request.shopId() == null) {
            throw new BusinessException("请选择店铺");
        }
        Shop shop = shopRepository.findById(request.shopId())
                .orElseThrow(() -> new BusinessException("店铺不存在"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException("店铺已停用，不能绑定商家");
        }
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.MERCHANT);
        user.setNickname(request.nickname().trim());
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        user.setStatus(UserStatus.ACTIVE);
        user.setShopId(shop.getId());
        User saved = userRepository.save(user);
        operationLogService.record(AdminAction.CREATE_MERCHANT, "USER", saved.getId(),
                saved.getUsername() + " → " + shop.getName(),
                "管理员创建商家账号并绑定店铺 #" + shop.getId() + " " + shop.getName());
        return AdminUserDto.from(saved, shop.getName());
    }

    private String shopName(Long shopId) {
        if (shopId == null) {
            return null;
        }
        return shopRepository.findById(shopId).map(Shop::getName).orElse(null);
    }

    private User manageableUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "账号不存在"));
        if (user.getRole() == Role.ADMIN) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "管理员账号不在治理范围内");
        }
        return user;
    }

    private Role parseRole(String role) {
        if (role == null || role.isBlank()) {
            throw new BusinessException("请指定账号角色");
        }
        try {
            Role parsed = Role.valueOf(role.trim().toUpperCase(Locale.ROOT));
            if (parsed == Role.ADMIN) {
                throw new BusinessException("管理员账号不在治理范围内");
            }
            return parsed;
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("账号角色不正确");
        }
    }

    private UserStatus parseStatus(String status, boolean required) {
        if (status == null || status.isBlank()) {
            if (required) {
                throw new BusinessException("账号状态不能为空");
            }
            return null;
        }
        try {
            return UserStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("账号状态不正确");
        }
    }
}
