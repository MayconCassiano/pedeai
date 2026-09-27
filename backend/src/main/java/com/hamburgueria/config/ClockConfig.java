package com.hamburgueria.config;

import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    @Bean
    public ZoneId businessZone(@Value("${app.timezone}") String timezone) {
        return ZoneId.of(timezone);
    }

    @Bean
    public AdjustableClock clock(ZoneId businessZone) {
        return new AdjustableClock(businessZone);
    }
}
