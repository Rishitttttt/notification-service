package com.indiagold.notification.channel;

import com.indiagold.notification.entity.User;
import com.indiagold.notification.enums.ChannelType;
import com.indiagold.notification.exception.NotificationDeliveryException;

/**
 * Contract every channel provider (Email, SMS, Push, In-App) must implement.
 * New channels plug in by adding an implementation - the router discovers it
 * automatically via Spring's component scan, no switch-statement changes needed.
 */
public interface NotificationChannel {

    ChannelType getType();

    void send(User user, String title, String body) throws NotificationDeliveryException;
}
