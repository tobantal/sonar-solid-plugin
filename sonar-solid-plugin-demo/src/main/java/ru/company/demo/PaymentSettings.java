package ru.company.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payment")
/** Настройки вне @Configuration: 1 срабатывание OCP (@ConfigurationProperties вне конфигурации). */
public class PaymentSettings {

    private int recentDays;

    public int getRecentDays() {
        return recentDays;
    }

    public void setRecentDays(int recentDays) {
        this.recentDays = recentDays;
    }
}
