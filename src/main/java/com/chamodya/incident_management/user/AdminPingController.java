package com.chamodya.incident_management.user;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminPingController {

    @GetMapping("/ping")
    public Map<String, String> ping() {
        return Map.of("message", "Hello, admin. Your role is allowed here.");
    }
}