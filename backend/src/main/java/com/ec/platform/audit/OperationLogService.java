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
    public PageResult<OperationLogDto> list(String action, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<OperationLog> result = action == null || action.isBlank()
                ? operationLogRepository.findAllByOrderByCreatedAtDesc(pageable)
                : operationLogRepository.findByActionOrderByCreatedAtDesc(action.trim().toUpperCase(), pageable);
        return PageResult.of(result.map(OperationLogDto::from).getContent(), result.getTotalElements(), safePage, safeSize);
    }
}
