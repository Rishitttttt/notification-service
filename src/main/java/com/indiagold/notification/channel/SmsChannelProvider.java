package com.indiagold.notification.channel;

import com.indiagold.notification.entity.User;
import com.indiagold.notification.enums.ChannelType;
import com.indiagold.notification.exception.NotificationDeliveryException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
public class SmsChannelProvider implements NotificationChannel {

    @Override
    public ChannelType getType() {
        return ChannelType.SMS;
    }

    @Override
    public void send(User user, String title, String body) {
        if (!StringUtils.hasText(user.getPhone())) {
            throw new NotificationDeliveryException("User " + user.getId() + " has no phone number on file");
        }
        log.info("[SMS] to={} text=\"{}: {}\"", user.getPhone(), title, body);
    }
}
