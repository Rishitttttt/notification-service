package com.indiagold.notification.channel;

import com.indiagold.notification.entity.User;
import com.indiagold.notification.enums.ChannelType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class InAppChannelProvider implements NotificationChannel {

    @Override
    public ChannelType getType() {
        return ChannelType.IN_APP;
    }

    @Override
    public void send(User user, String title, String body) {
        log.info("[IN_APP] userId={} title=\"{}\" body=\"{}\"", user.getId(), title, body);
    }
}
