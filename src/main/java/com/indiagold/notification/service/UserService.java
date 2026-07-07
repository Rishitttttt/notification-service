package com.indiagold.notification.service;

import com.indiagold.notification.dto.PreferenceUpdateRequest;
import com.indiagold.notification.dto.UserRequest;
import com.indiagold.notification.dto.UserResponse;
import com.indiagold.notification.entity.User;
import com.indiagold.notification.entity.UserPreference;
import com.indiagold.notification.exception.UserNotFoundException;
import com.indiagold.notification.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    @Transactional
    public UserResponse createUser(UserRequest request) {
        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .build();

        UserPreference preference = UserPreference.builder()
                .user(user)
                .emailOptIn(true)
                .smsOptIn(true)
                .pushOptIn(true)
                .inAppOptIn(true)
                .build();
        user.setPreference(preference);

        return toResponse(userRepository.save(user));
    }

    public List<UserResponse> listUsers() {
        return userRepository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public UserResponse getUser(Long id) {
        return toResponse(userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id)));
    }

    @Transactional
    public UserResponse updatePreferences(Long id, PreferenceUpdateRequest request) {
        User user = userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
        UserPreference preference = user.getPreference();

        if (request.getEmailOptIn() != null) {
            preference.setEmailOptIn(request.getEmailOptIn());
        }
        if (request.getSmsOptIn() != null) {
            preference.setSmsOptIn(request.getSmsOptIn());
        }
        if (request.getPushOptIn() != null) {
            preference.setPushOptIn(request.getPushOptIn());
        }
        if (request.getInAppOptIn() != null) {
            preference.setInAppOptIn(request.getInAppOptIn());
        }

        return toResponse(user);
    }

    private UserResponse toResponse(User user) {
        UserPreference p = user.getPreference();
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .emailOptIn(p == null || p.isEmailOptIn())
                .smsOptIn(p == null || p.isSmsOptIn())
                .pushOptIn(p == null || p.isPushOptIn())
                .inAppOptIn(p == null || p.isInAppOptIn())
                .build();
    }
}
