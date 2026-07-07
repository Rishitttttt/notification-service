package com.indiagold.notification.repository;

import com.indiagold.notification.entity.NotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {
    List<NotificationLog> findByRecipientIdOrderByDispatchedAtDesc(Long recipientId);
}
