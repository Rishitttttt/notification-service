package com.indiagold.notification.service;

import com.indiagold.notification.channel.NotificationChannel;
import com.indiagold.notification.dto.ChannelResult;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationLogRepository notificationLogRepository;

    @Mock
    private NotificationChannel emailChannel;

    @Mock
    private NotificationChannel smsChannel;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        when(emailChannel.getType()).thenReturn(ChannelType.EMAIL);
        when(smsChannel.getType()).thenReturn(ChannelType.SMS);

        notificationService = new NotificationService(
                userRepository, notificationLogRepository, List.of(emailChannel, smsChannel));
        notificationService.indexProviders();
    }

    private User userWithPreference(boolean emailOptIn, boolean smsOptIn) {
        User user = User.builder().id(1L).name("Alice").email("alice@indiagold.co").phone("+91-900").build();
        UserPreference preference = UserPreference.builder()
                .user(user).emailOptIn(emailOptIn).smsOptIn(smsOptIn).pushOptIn(true).inAppOptIn(true).build();
        user.setPreference(preference);
        return user;
    }

    @Test
    void skipsChannelWhenUserHasOptedOut() {
        User user = userWithPreference(true, false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        NotificationRequest request = new NotificationRequest(1L, "Hi", "Body", List.of(ChannelType.SMS));
        NotificationResponse response = notificationService.dispatch(request);

        assertThat(response.getResults()).hasSize(1);
        ChannelResult result = response.getResults().get(0);
        assertThat(result.getStatus()).isEqualTo(DeliveryStatus.SKIPPED_PREFERENCE);
        verify(smsChannel, never()).send(any(), any(), any());
    }

    @Test
    void dispatchesToOptedInChannelAndLogsSuccess() {
        User user = userWithPreference(true, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        NotificationRequest request = new NotificationRequest(1L, "Hi", "Body", List.of(ChannelType.EMAIL));
        NotificationResponse response = notificationService.dispatch(request);

        assertThat(response.getResults().get(0).getStatus()).isEqualTo(DeliveryStatus.SUCCESS);
        verify(emailChannel, times(1)).send(eq(user), eq("Hi"), eq("Body"));

        ArgumentCaptor<List<NotificationLog>> captor = ArgumentCaptor.forClass(List.class);
        verify(notificationLogRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().get(0).getStatus()).isEqualTo(DeliveryStatus.SUCCESS);
    }

    @Test
    void marksChannelFailedWhenProviderThrows() {
        User user = userWithPreference(true, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        doThrow(new NotificationDeliveryException("no phone on file"))
                .when(smsChannel).send(any(), any(), any());

        NotificationRequest request = new NotificationRequest(1L, "Hi", "Body", List.of(ChannelType.SMS));
        NotificationResponse response = notificationService.dispatch(request);

        ChannelResult result = response.getResults().get(0);
        assertThat(result.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(result.getReason()).isEqualTo("no phone on file");
    }

    @Test
    void throwsWhenUserDoesNotExist() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        NotificationRequest request = new NotificationRequest(99L, "Hi", "Body", List.of(ChannelType.EMAIL));

        assertThatThrownBy(() -> notificationService.dispatch(request))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void dedupesDuplicateChannelsInRequest() {
        User user = userWithPreference(true, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        NotificationRequest request = new NotificationRequest(
                1L, "Hi", "Body", List.of(ChannelType.EMAIL, ChannelType.EMAIL));
        NotificationResponse response = notificationService.dispatch(request);

        assertThat(response.getResults()).hasSize(1);
        verify(emailChannel, times(1)).send(any(), any(), any());
    }
}
