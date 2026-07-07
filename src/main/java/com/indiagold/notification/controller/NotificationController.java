package com.indiagold.notification.controller;

import com.indiagold.notification.dto.NotificationHistoryItem;
import com.indiagold.notification.dto.NotificationRequest;
import com.indiagold.notification.dto.NotificationResponse;
import com.indiagold.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @PostMapping
    public ResponseEntity<NotificationResponse> send(@Valid @RequestBody NotificationRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(notificationService.dispatch(request));
    }

    @GetMapping("/history/{userId}")
    public ResponseEntity<List<NotificationHistoryItem>> history(@PathVariable Long userId) {
        return ResponseEntity.ok(notificationService.getHistory(userId));
    }
}
