package com.ec.platform.profile;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public ProfileService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public ProfileDto getProfile() {
        return toDto(currentUser());
    }

    @Transactional
    public ProfileDto updateNickname(UpdateProfileRequest request) {
        User user = currentUser();
        user.setNickname(request.nickname().trim());
        return toDto(userRepository.save(user));
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        User user = currentUser();
        if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
            throw new BusinessException("旧密码不正确");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessException("新密码不能与旧密码相同");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    private User currentUser() {
        return userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "用户不存在"));
    }

    private ProfileDto toDto(User user) {
        return new ProfileDto(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                maskPhone(user.getPhone()),
                user.getRole().getLabel(),
                user.getShopId()
        );
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return "未绑定";
        }
        String trimmed = phone.trim();
        if (trimmed.length() < 7) {
            return "***";
        }
        return trimmed.substring(0, 3) + "****" + trimmed.substring(trimmed.length() - 4);
    }
}
