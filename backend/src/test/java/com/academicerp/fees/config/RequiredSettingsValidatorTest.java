package com.academicerp.fees.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequiredSettingsValidatorTest {

    private final RequiredSettingsValidator validator = new RequiredSettingsValidator();

    @Test
    void startupFailsAndNamesEveryMissingSecret() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.datasource.password", "").withProperty("app.jwt.secret", " ");
        assertThatThrownBy(() -> validator.postProcessEnvironment(env, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_PASSWORD, JWT_SECRET");

        env.setProperty("spring.datasource.password", "x");
        assertThatThrownBy(() -> validator.postProcessEnvironment(env, null))
                .hasMessageContaining("JWT_SECRET").hasMessageNotContaining("DB_PASSWORD");
    }

    @Test
    void startupContinuesWhenBothSecretsAreSet() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.datasource.password", "x").withProperty("app.jwt.secret", "y");
        assertThatCode(() -> validator.postProcessEnvironment(env, null)).doesNotThrowAnyException();
    }
}
