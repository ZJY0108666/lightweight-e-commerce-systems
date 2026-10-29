package com.ec.platform.message;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/messages")
@PreAuthorize("hasAnyRole('CONSUMER','MERCHANT')")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    public ApiResponse<PageResult<MessageDto>> list(
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(messageService.list(type, page, size));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount() {
        return ApiResponse.ok(Map.of("count", messageService.unreadCount()));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<MessageDto> markRead(@PathVariable Long id) {
        return ApiResponse.ok(messageService.markRead(id));
    }

    @PostMapping("/read-all")
    public ApiResponse<Map<String, Integer>> markAllRead() {
        return ApiResponse.ok(Map.of("updated", messageService.markAllRead()));
    }
}
