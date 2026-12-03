package com.banking.system2.config;

import com.banking.system2.entity.Card;
import com.banking.system2.entity.Role;
import com.banking.system2.entity.User;
import com.banking.system2.repository.CardRepository;
import com.banking.system2.repository.UserRepository;
import com.banking.system2.util.PinHashUtil;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private final CardRepository cardRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            CardRepository cardRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.cardRepository = cardRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (cardRepository.count() == 0) {
            Card card1 = new Card(
                "4111111111111111",
                PinHashUtil.hashPin("1234"),
                "Alice Johnson",
                new BigDecimal("5000.00"),
                "CUST-1001"
            );

            Card card2 = new Card(
                "5500000000000002",
                PinHashUtil.hashPin("5678"),
                "Bob Smith",
                new BigDecimal("1500.00"),
                "CUST-1002"
            );

            cardRepository.saveAll(List.of(card1, card2));
        }

        if (userRepository.count() == 0) {
            User admin = new User(
                "admin",
                "admin@bank.local",
                passwordEncoder.encode("admin123"),
                Role.SUPER_ADMIN,
                null
            );

            User alice = new User(
                "alice",
                "alice@bank.local",
                passwordEncoder.encode("alice123"),
                Role.CUSTOMER,
                "CUST-1001"
            );

            User bob = new User(
                "bob",
                "bob@bank.local",
                passwordEncoder.encode("bob123"),
                Role.CUSTOMER,
                "CUST-1002"
            );

            userRepository.saveAll(List.of(admin, alice, bob));
        }
    }
}
