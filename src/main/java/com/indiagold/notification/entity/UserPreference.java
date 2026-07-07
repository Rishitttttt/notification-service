package com.indiagold.notification.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "user_preferences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false)
    @Builder.Default
    private boolean emailOptIn = true;

    @Column(nullable = false)
    @Builder.Default
    private boolean smsOptIn = true;

    @Column(nullable = false)
    @Builder.Default
    private boolean pushOptIn = true;

    @Column(nullable = false)
    @Builder.Default
    private boolean inAppOptIn = true;
}
