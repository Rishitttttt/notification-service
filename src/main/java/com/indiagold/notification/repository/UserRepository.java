package com.indiagold.notification.repository;

import com.indiagold.notification.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
