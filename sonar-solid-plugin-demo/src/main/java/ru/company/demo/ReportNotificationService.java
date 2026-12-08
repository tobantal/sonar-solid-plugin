package ru.company.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ReportNotificationService {

    @Value("${notification.email}")
    private String email;

    public void notify(String message) {
        System.out.println("notify " + email + ": " + message);
    }
}
