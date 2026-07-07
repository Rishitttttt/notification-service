package com.indiagold.notification.service;

import com.indiagold.notification.channel.NotificationChannel;
import com.indiagold.notification.dto.ChannelResult;
import com.indiagold.notification.dto.NotificationHistoryItem;
import com.indiagold.notification.dto.NotificationRequest;
import com.indiagold.notification.dto.NotificationResponse;
import com.indiagold.notification.entity.NotificationLog;
import com.indiagold.notification.entity.User;
import com.indiagold.notification.entity.UserPreference;
import com.indiagold.notification.enums.ChannelType;
import com.indiagold.notification.enums.DeliveryStatus;
import com.indiagold.notification.exception.NotificationDeliveryException;
import com.indiagold.notification.exception.UserNotFoundException;
import com.indiagold.notification.repository.NotificationLogRepository;
import com.indiagold.notification.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Central routing hub: resolves a user's channel preferences, dispatches to
 * the requested channels that the user has actually opted into, and audits
 * every attempt (success, failure, or preference-skip) to notification_logs.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final UserRepository userRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final List<NotificationChannel> channelProviders;

    private Map<ChannelType, NotificationChannel> providersByType;

    @PostConstruct
    void indexProviders() {
        providersByType = channelProviders.stream()
                .collect(Collectors.toMap(NotificationChannel::getType, p -> p));
    }

    public NotificationResponse dispatch(NotificationRequest request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new UserNotFoundException(request.getUserId()));

        UserPreference preference = user.getPreference();
        Set<ChannelType> requestedChannels = new LinkedHashSet<>(request.getChannels());

        List<ChannelResult> results = new ArrayList<>();
        List<NotificationLog> logs = new ArrayList<>();

        for (ChannelType channel : requestedChannels) {
            if (!isOptedIn(preference, channel)) {
                results.add(new ChannelResult(channel, DeliveryStatus.SKIPPED_PREFERENCE,
                        "User has opted out of " + channel));
                logs.add(buildLog(user.getId(), channel, DeliveryStatus.SKIPPED_PREFERENCE,
                        request.getTitle(), request.getBody(), "opted out"));
                continue;
            }

            NotificationChannel provider = providersByType.get(channel);
            try {
                provider.send(user, request.getTitle(), request.getBody());
                results.add(new ChannelResult(channel, DeliveryStatus.SUCCESS, null));
                logs.add(buildLog(user.getId(), channel, DeliveryStatus.SUCCESS,
                        request.getTitle(), request.getBody(), null));
            } catch (NotificationDeliveryException ex) {
                log.warn("Dispatch failed for user={} channel={}: {}", user.getId(), channel, ex.getMessage());
                results.add(new ChannelResult(channel, DeliveryStatus.FAILED, ex.getMessage()));
                logs.add(buildLog(user.getId(), channel, DeliveryStatus.FAILED,
                        request.getTitle(), request.getBody(), ex.getMessage()));
            }
        }

        notificationLogRepository.saveAll(logs);

        return new NotificationResponse(user.getId(), request.getTitle(), results);
    }

    public List<NotificationHistoryItem> getHistory(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new UserNotFoundException(userId);
        }
        return notificationLogRepository.findByRecipientIdOrderByDispatchedAtDesc(userId).stream()
                .map(l -> new NotificationHistoryItem(l.getId(), l.getRecipientId(), l.getChannel(),
                        l.getStatus(), l.getTitle(), l.getFailureReason(), l.getDispatchedAt()))
                .collect(Collectors.toList());
    }

    private boolean isOptedIn(UserPreference preference, ChannelType channel) {
        if (preference == null) {
            return true;
        }
        return switch (channel) {
            case EMAIL -> preference.isEmailOptIn();
            case SMS -> preference.isSmsOptIn();
            case PUSH -> preference.isPushOptIn();
            case IN_APP -> preference.isInAppOptIn();
        };
    }

    private NotificationLog buildLog(Long recipientId, ChannelType channel, DeliveryStatus status,
                                      String title, String body, String failureReason) {
        return NotificationLog.builder()
                .recipientId(recipientId)
                .channel(channel)
                .status(status)
                .title(title)
                .body(body)
                .failureReason(failureReason)
                .build();
    }
}
