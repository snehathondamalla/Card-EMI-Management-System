package com.example.emi.config;

import com.example.emi.entity.CardAccount;
import com.example.emi.entity.Customer;
import com.example.emi.repository.CardAccountRepository;
import com.example.emi.repository.CustomerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.math.BigDecimal;

/** Inserts one fictional customer and card account so you can test with Postman straight away. */
@Configuration
@Profile("dev")
public class DevDataLoader {

    @Bean
    CommandLineRunner seed(CustomerRepository customers, CardAccountRepository accounts) {
        return args -> {
            if (customers.count() == 0) {
                Customer c = customers.save(new Customer("Test Customer", "test@example.com"));
                accounts.save(new CardAccount(c, new BigDecimal("100000.00")));
            }
        };
    }
}
