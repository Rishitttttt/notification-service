package com.indiagold.notification.dto;

import com.indiagold.notification.enums.ChannelType;
import com.indiagold.notification.enums.DeliveryStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NotificationHistoryItem {
    private Long id;
    private Long recipientId;
    private ChannelType channel;
    private DeliveryStatus status;
    private String title;
    private String failureReason;
    private LocalDateTime dispatchedAt;
}
