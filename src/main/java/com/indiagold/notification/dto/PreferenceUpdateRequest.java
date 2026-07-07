package com.indiagold.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PreferenceUpdateRequest {
    private Boolean emailOptIn;
    private Boolean smsOptIn;
    private Boolean pushOptIn;
    private Boolean inAppOptIn;
}
