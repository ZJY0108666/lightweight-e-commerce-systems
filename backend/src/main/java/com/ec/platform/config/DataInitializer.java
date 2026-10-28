package com.ec.platform.config;

import com.ec.platform.user.Role;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import com.ec.platform.user.UserStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Demo users already exist, skip seeding");
            return;
        }

        userRepository.save(createUser("consumer", "Consumer@123", Role.CONSUMER, "小达", null));
        userRepository.save(createUser("merchant", "Merchant@123", Role.MERCHANT, "轻食小铺", 1L));
        userRepository.save(createUser("admin", "Admin@123", Role.ADMIN, "平台管理员", null));

        log.info("Seeded demo users: consumer / merchant / admin");
    }

    private User createUser(String username, String rawPassword, Role role, String nickname, Long shopId) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setNickname(nickname);
        user.setStatus(UserStatus.ACTIVE);
        user.setShopId(shopId);
        return user;
    }
}
