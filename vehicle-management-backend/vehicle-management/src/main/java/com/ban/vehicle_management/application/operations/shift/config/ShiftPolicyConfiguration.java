package com.ban.vehicle_management.application.operations.shift.config;

import com.ban.vehicle_management.domain.operations.shifttemplate.policy.ShiftTemplatePolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ShiftPolicyConfiguration {

    @Bean
    public ShiftTemplatePolicy shiftTemplatePolicy() {
        return new ShiftTemplatePolicy();
    }
}
