package com.fluxora.controller;


import com.fluxora.dto.response.NotificationResponse;
import com.fluxora.enums.NotificationFilter;
import com.fluxora.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<Page<NotificationResponse>> findAll(
            @RequestParam(required = false)NotificationFilter filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication
            ) {
        if (page < 0 || size < 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be greater than zero"
            );
        }

        Pageable pageable = PageRequest.of(page, size);

        Page<NotificationResponse> notifications =
                notificationService.findAll(filter, pageable, authentication.getName());

        return ResponseEntity.ok(notifications);
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long id,
            Authentication authentication
    ) {
        NotificationResponse notification = notificationService.markAsRead(id, authentication.getName());

        return ResponseEntity.ok(notification);
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Integer> markAllAsRead(Authentication authentication) {
        int updated = notificationService.markAllAsRead(authentication.getName());

        return ResponseEntity.ok(updated);
    }

    @GetMapping("/unread/count")
    public ResponseEntity<Long> countUnread(Authentication authentication) {
        long count = notificationService.countUnread(authentication.getName());

        return ResponseEntity.ok(count);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            Authentication authentication
    ) {
        notificationService.delete(id, authentication.getName());

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Integer> deleteAll(Authentication authentication) {
        int deleted = notificationService.deleteAll(authentication.getName());

        return ResponseEntity.ok(deleted);
    }
}
