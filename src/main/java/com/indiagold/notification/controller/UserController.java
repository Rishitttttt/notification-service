package com.indiagold.notification.controller;

import com.indiagold.notification.dto.PreferenceUpdateRequest;
import com.indiagold.notification.dto.UserRequest;
import com.indiagold.notification.dto.UserResponse;
import com.indiagold.notification.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createUser(request));
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> list() {
        return ResponseEntity.ok(userService.listUsers());
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUser(id));
    }

    @PutMapping("/{id}/preferences")
    public ResponseEntity<UserResponse> updatePreferences(@PathVariable Long id,
                                                            @RequestBody PreferenceUpdateRequest request) {
        return ResponseEntity.ok(userService.updatePreferences(id, request));
    }
}
