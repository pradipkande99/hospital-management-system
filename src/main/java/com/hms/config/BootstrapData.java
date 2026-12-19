package com.hms.config;

import com.hms.service.HmsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class BootstrapData implements ApplicationRunner {
    private final HmsService service;
    private final String adminEmail;
    private final String adminPassword;

    public BootstrapData(HmsService service,
                         @Value("${HMS_ADMIN_EMAIL:}") String adminEmail,
                         @Value("${HMS_ADMIN_PASSWORD:}") String adminPassword) {
        this.service = service;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        service.seedDepartment("Cardiology");
        service.seedDepartment("General Medicine");
        service.seedDepartment("Orthopedics");
        service.seedDepartment("Pediatrics");
        if (!adminEmail.isBlank() && !adminPassword.isBlank()) {
            if (adminPassword.length() < 12) {
                throw new IllegalStateException("HMS_ADMIN_PASSWORD must contain at least 12 characters");
            }
            service.seedAdmin(adminEmail, adminPassword);
        }
    }
}
