package com.indiagold.notification.dto;

import com.indiagold.notification.enums.ChannelType;
import com.indiagold.notification.enums.DeliveryStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChannelResult {
    private ChannelType channel;
    private DeliveryStatus status;
    private String reason;
}
