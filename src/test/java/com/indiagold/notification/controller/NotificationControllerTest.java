package com.indiagold.notification.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.indiagold.notification.dto.ChannelResult;
import com.indiagold.notification.dto.NotificationRequest;
import com.indiagold.notification.dto.NotificationResponse;
import com.indiagold.notification.enums.ChannelType;
import com.indiagold.notification.enums.DeliveryStatus;
import com.indiagold.notification.exception.UserNotFoundException;
import com.indiagold.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private NotificationService notificationService;

    @Test
    void returns400WhenRequiredFieldsMissing() throws Exception {
        Map<String, Object> incomplete = Map.of("title", "Hello");

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(incomplete)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returns404WhenUserMissing() throws Exception {
        when(notificationService.dispatch(any())).thenThrow(new UserNotFoundException(42L));

        NotificationRequest request = new NotificationRequest(42L, "Hi", "Body", List.of(ChannelType.EMAIL));

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void returns200WithRoutingResultsOnValidRequest() throws Exception {
        NotificationRequest request = new NotificationRequest(
                1L, "Hi", "Body", List.of(ChannelType.EMAIL, ChannelType.SMS));

        NotificationResponse response = new NotificationResponse(1L, "Hi", List.of(
                new ChannelResult(ChannelType.EMAIL, DeliveryStatus.SUCCESS, null),
                new ChannelResult(ChannelType.SMS, DeliveryStatus.SKIPPED_PREFERENCE, "User has opted out of SMS")
        ));
        when(notificationService.dispatch(any())).thenReturn(response);

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$.results[1].status").value("SKIPPED_PREFERENCE"));
    }
}
