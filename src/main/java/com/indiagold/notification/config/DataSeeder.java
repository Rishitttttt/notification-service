package com.indiagold.notification.config;

import com.indiagold.notification.entity.User;
import com.indiagold.notification.entity.UserPreference;
import com.indiagold.notification.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds a handful of demo users on startup so the endpoints can be exercised
 * immediately via curl/Postman without a separate signup step.
 */
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        seed("Alice Sharma", "alice@indiagold.co", "+91-9000000001", true, true, true, true);
        seed("Bob Verma", "bob@indiagold.co", "+91-9000000002", true, false, true, true);
        seed("Carol Iyer", "carol@indiagold.co", "+91-9000000003", true, true, false, false);
        seed("Dave Singh", "dave@indiagold.co", "", true, true, true, true);
    }

    private void seed(String name, String email, String phone,
                       boolean emailOptIn, boolean smsOptIn, boolean pushOptIn, boolean inAppOptIn) {
        User user = User.builder().name(name).email(email).phone(phone).build();
        UserPreference preference = UserPreference.builder()
                .user(user)
                .emailOptIn(emailOptIn)
                .smsOptIn(smsOptIn)
                .pushOptIn(pushOptIn)
                .inAppOptIn(inAppOptIn)
                .build();
        user.setPreference(preference);
        userRepository.save(user);
    }
}
