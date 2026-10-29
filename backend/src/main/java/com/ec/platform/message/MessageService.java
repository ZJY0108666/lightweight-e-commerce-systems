package com.ec.platform.message;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.PageResult;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.user.Role;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class MessageService {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    public MessageService(MessageRepository messageRepository, UserRepository userRepository) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    public void sendToUser(Long userId, MessageType type, String title, String content, String link) {
        if (userId == null) {
            return;
        }
        Message message = new Message();
        message.setUserId(userId);
        message.setType(type);
        message.setTitle(title);
        message.setContent(content);
        message.setLink(link);
        messageRepository.save(message);
    }

    public void sendToShop(Long shopId, MessageType type, String title, String content, String link) {
        if (shopId == null) {
            return;
        }
        List<User> merchants = userRepository.findByShopIdAndRole(shopId, Role.MERCHANT);
        for (User merchant : merchants) {
            sendToUser(merchant.getId(), type, title, content, link);
        }
    }

    @Transactional(readOnly = true)
    public PageResult<MessageDto> list(String type, int page, int size) {
        Long userId = SecurityUtils.currentUserId();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Message> result = type == null || type.isBlank()
                ? messageRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                : messageRepository.findByUserIdAndTypeOrderByCreatedAtDesc(userId, parseType(type), pageable);
        return PageResult.of(result.map(MessageDto::from).getContent(), result.getTotalElements(), safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return messageRepository.countByUserIdAndReadFalse(SecurityUtils.currentUserId());
    }

    public MessageDto markRead(Long id) {
        Long userId = SecurityUtils.currentUserId();
        Message message = messageRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "消息不存在"));
        if (!message.isRead()) {
            message.setRead(true);
            messageRepository.save(message);
        }
        return MessageDto.from(message);
    }

    public int markAllRead() {
        return messageRepository.markAllRead(SecurityUtils.currentUserId());
    }

    private MessageType parseType(String type) {
        try {
            return MessageType.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("消息类型不正确");
        }
    }
}
