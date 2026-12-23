package com.academicerp.fees.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stops startup with one clear message if a secret is not configured, before any bean is created.
 * Registered in META-INF/spring.factories; runs last, once .env and application.properties are loaded.
 */
public class RequiredSettingsValidator implements EnvironmentPostProcessor {

    /** Spring property -> environment variable that supplies it. */
    private static final Map<String, String> REQUIRED = new LinkedHashMap<>();
    static {
        REQUIRED.put("spring.datasource.password", "DB_PASSWORD");
        REQUIRED.put("app.jwt.secret", "JWT_SECRET");
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        List<String> missing = REQUIRED.entrySet().stream()
                .filter(e -> !StringUtils.hasText(environment.getProperty(e.getKey())))
                .map(Map.Entry::getValue).toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Missing required setting(s): " + String.join(", ", missing)
                    + ". Set them as environment variables or in a .env file (see .env.example).");
        }
    }
}
