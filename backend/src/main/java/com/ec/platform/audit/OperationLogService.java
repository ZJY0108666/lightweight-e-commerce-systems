package com.ec.platform.audit;

import com.ec.platform.auth.EcUserPrincipal;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.common.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class OperationLogService {

    private final OperationLogRepository operationLogRepository;

    public OperationLogService(OperationLogRepository operationLogRepository) {
        this.operationLogRepository = operationLogRepository;
    }

    public void record(AdminAction action, String targetType, Object targetId,
                       String targetName, String reason) {
        EcUserPrincipal operator = SecurityUtils.currentUserOrNull();
        if (operator == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "未登录或会话已失效");
        }
        OperationLog log = new OperationLog();
        log.setOperatorId(operator.getId());
        log.setOperatorName(operator.getNickname());
        log.setAction(action.name());
        log.setActionLabel(action.getLabel());
        log.setTargetType(targetType);
        log.setTargetId(targetId == null ? null : String.valueOf(targetId));
        log.setTargetName(targetName);
        log.setReason(reason);
        operationLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public PageResult<OperationLogDto> list(String action, LocalDate from, LocalDate to, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<OperationLog> result = operationLogRepository.search(
                normalizeAction(action), startOfDay(from), startOfNextDay(to), pageable);
        return PageResult.of(result.map(OperationLogDto::from).getContent(), result.getTotalElements(), safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public List<OperationLogDto> listAll(String action, LocalDate from, LocalDate to, int limit) {
        int safeLimit = Math.min(5000, Math.max(1, limit));
        Pageable pageable = PageRequest.of(0, safeLimit, Sort.by(Sort.Direction.DESC, "createdAt"));
        return operationLogRepository.search(normalizeAction(action), startOfDay(from), startOfNextDay(to), pageable)
                .map(OperationLogDto::from)
                .getContent();
    }

    private String normalizeAction(String action) {
        return action == null || action.isBlank() ? null : action.trim().toUpperCase();
    }

    private LocalDateTime startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    private LocalDateTime startOfNextDay(LocalDate to) {
        if (to == null) {
            return null;
        }
        return to.plusDays(1).atStartOfDay();
    }
}
