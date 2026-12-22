package ru.urfu.modeusbot.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ScheduleConfig {
    @Bean
    public Clock scheduleClock() {
        return Clock.system(ZoneId.of("Asia/Yekaterinburg"));
    }
}
