package ru.company.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
/** Сервис со скрытым binding и конфигурацией в себе: 1 срабатывание SRP (@Service) + 1 OCP (@Value вне @Configuration). */
public class ReportNotificationService {

    @Value("${notification.email}")
    private String email;

    public void notify(String message) {
        System.out.println("notify " + email + ": " + message);
    }
}
