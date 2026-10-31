package com.ec.platform.audit;

import com.ec.platform.common.DateRanges;
import com.ec.platform.common.PageResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class LoginAuditService {

    private final LoginAuditRepository loginAuditRepository;

    public LoginAuditService(LoginAuditRepository loginAuditRepository) {
        this.loginAuditRepository = loginAuditRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String username, Long userId, boolean success,
                       String ip, String userAgent, String failureReason) {
        LoginAudit audit = new LoginAudit();
        audit.setUsername(truncate(username, 50));
        audit.setUserId(userId);
        audit.setSuccess(success);
        audit.setIp(truncate(ip, 45));
        audit.setUserAgent(truncate(userAgent, 300));
        audit.setFailureReason(truncate(failureReason, 120));
        loginAuditRepository.save(audit);
    }

    @Transactional(readOnly = true)
    public PageResult<LoginAuditDto> list(String username, Boolean success,
                                          LocalDate from, LocalDate to,
                                          int page, int size) {
        DateRanges.validate(from, to);
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        String normalizedUsername = username == null || username.isBlank() ? null : username.trim();
        Page<LoginAudit> result = loginAuditRepository.search(normalizedUsername, success,
                DateRanges.startOfDay(from), DateRanges.startOfNextDay(to), pageable);
        return PageResult.of(result.map(LoginAuditDto::from).getContent(),
                result.getTotalElements(), safePage, safeSize);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
