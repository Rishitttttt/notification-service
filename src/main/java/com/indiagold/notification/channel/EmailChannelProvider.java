package com.indiagold.notification.channel;

import com.indiagold.notification.entity.User;
import com.indiagold.notification.enums.ChannelType;
import com.indiagold.notification.exception.NotificationDeliveryException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
public class EmailChannelProvider implements NotificationChannel {

    @Override
    public ChannelType getType() {
        return ChannelType.EMAIL;
    }

    @Override
    public void send(User user, String title, String body) {
        if (!StringUtils.hasText(user.getEmail())) {
            throw new NotificationDeliveryException("User " + user.getId() + " has no email on file");
        }
        log.info("[EMAIL] to={} subject=\"{}\" body=\"{}\"", user.getEmail(), title, body);
    }
}
