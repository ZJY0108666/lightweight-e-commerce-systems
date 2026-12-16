package com.ec.platform.auth;

import com.ec.platform.audit.LoginAuditService;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.user.Role;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import com.ec.platform.user.UserStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttemptService;
    private final LoginAuditService loginAuditService;

    public AuthService(AuthenticationManager authenticationManager,
                       SecurityContextRepository securityContextRepository,
                       UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       LoginAttemptService loginAttemptService,
                       LoginAuditService loginAuditService) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.loginAttemptService = loginAttemptService;
        this.loginAuditService = loginAuditService;
    }

    @Transactional
    public AuthUserDto register(RegisterRequest request,
                                HttpServletRequest httpRequest,
                                HttpServletResponse httpResponse) {
        String username = request.username().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException(HttpStatus.CONFLICT, "用户名已存在");
        }

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.CONSUMER);
        user.setNickname(request.nickname().trim());
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        user.setStatus(UserStatus.ACTIVE);
        userRepository.saveAndFlush(user);

        return login(new LoginRequest(username, request.password()), httpRequest, httpResponse);
    }

    public AuthUserDto login(LoginRequest request,
                             HttpServletRequest httpRequest,
                             HttpServletResponse httpResponse) {
        String username = request.username().trim();
        String ip = clientIp(httpRequest);
        String userAgent = httpRequest.getHeader("User-Agent");

        try {
            loginAttemptService.assertNotLocked(username);
        } catch (BusinessException ex) {
            loginAuditService.record(username, null, false, ip, userAgent, "账号锁定期间尝试登录");
            throw ex;
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, request.password()));
        } catch (BadCredentialsException ex) {
            boolean locked = loginAttemptService.recordFailure(username);
            loginAuditService.record(username, null, false, ip, userAgent,
                    locked ? "连续失败已锁定" : "用户名或密码错误");
            if (locked) {
                throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS,
                        "登录失败次数过多，请 5 分钟后再试");
            }
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        } catch (DisabledException ex) {
            loginAuditService.record(username, null, false, ip, userAgent, "账号已被禁用");
            throw ex;
        }

        loginAttemptService.reset(username);
        httpRequest.getSession(true);
        httpRequest.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        EcUserPrincipal principal = (EcUserPrincipal) authentication.getPrincipal();
        loginAuditService.record(username, principal.getId(), true, ip, userAgent, null);
        return AuthUserDto.from(principal);
    }

    public void logout(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    public AuthUserDto me() {
        return AuthUserDto.from(SecurityUtils.currentUser());
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
