package com.example.emi.config;

import com.example.emi.entity.AppUser;
import com.example.emi.entity.CardAccount;
import com.example.emi.entity.Customer;
import com.example.emi.entity.Role;
import com.example.emi.repository.AppUserRepository;
import com.example.emi.repository.CardAccountRepository;
import com.example.emi.repository.CustomerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;

/**
 * Dev-only sample data (fictional): two customers with one card account each, plus three logins.
 *   admin / admin123          ADMIN
 *   customer1 / customer123   CUSTOMER, owns account 1 (limit 100000)
 *   customer2 / customer123   CUSTOMER, owns account 2 (limit 50000)
 * Never ship hard-coded passwords like these outside a local dev profile.
 */
@Configuration
@Profile({"dev", "seed"})
public class DevDataLoader {

    @Bean
    CommandLineRunner seed(CustomerRepository customers, CardAccountRepository accounts,
                           AppUserRepository users, PasswordEncoder encoder) {
        return args -> {
            if (customers.count() == 0) {
                Customer c1 = customers.save(new Customer("Test Customer", "test@example.com"));
                Customer c2 = customers.save(new Customer("Second Customer", "second@example.com"));
                accounts.save(new CardAccount(c1, new BigDecimal("100000.00")));
                accounts.save(new CardAccount(c2, new BigDecimal("50000.00")));

                users.save(new AppUser("admin", encoder.encode("admin123"), Role.ADMIN, null));
                users.save(new AppUser("customer1", encoder.encode("customer123"), Role.CUSTOMER, c1));
                users.save(new AppUser("customer2", encoder.encode("customer123"), Role.CUSTOMER, c2));
            }
        };
    }
}
