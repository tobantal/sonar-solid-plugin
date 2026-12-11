package ru.company.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
/** Контрольный composition root: @Value внутри @Configuration легален, OCP не срабатывает. */
public class PaymentConfig {

    @Value("${payment.recent-days:7}")
    private int recentDays;

    @Bean(name = "auditProcessor")
    public AuditProcessor inMemoryAuditProcessor() {
        return new InMemoryAuditProcessor();
    }

    public int getRecentDays() {
        return recentDays;
    }
}
