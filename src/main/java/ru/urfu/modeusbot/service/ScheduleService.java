package ru.urfu.modeusbot.service;

import org.springframework.stereotype.Service;
import ru.urfu.modeusbot.client.ModeusClient;
import ru.urfu.modeusbot.dto.Lesson;
import ru.urfu.modeusbot.dto.ScheduleResponse;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjuster;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;

@Service
public class ScheduleService {
    private final ModeusClient modeusClient;
    private static final ZoneId ZONE =  ZoneId.of("Asia/Yekaterinburg");

    public ScheduleService(ModeusClient modeusClient) {
        this.modeusClient = modeusClient;
    }

    public List<Lesson> getScheduleByDate(LocalDate date) {
        return getScheduleByPeriod(date, date.plusDays(1));
    }

    public List<Lesson> getToday() {
        return getScheduleByDate(LocalDate.now(ZONE));
    }

    public List<Lesson> getTomorrow() {
        return getScheduleByDate(LocalDate.now(ZONE).plusDays(1));
    }

    public List<Lesson> getCurrentWeek() {
        LocalDate monday = LocalDate.now(ZONE).with(
                TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
        );
        LocalDate nextMonday = monday.plusWeeks(1);

        return getScheduleByPeriod(monday, nextMonday);
    }

    private List<Lesson> getScheduleByPeriod(
            LocalDate from, LocalDate to) {
        ScheduleResponse response =  modeusClient.getSchedule(
                from.atStartOfDay(ZONE).toInstant(),
                to.atStartOfDay(ZONE).toInstant()
        );

        if (response == null || response.embedded() == null
                || response.embedded().events() == null) {
            return List.of();
        }

        return response.embedded().events().stream()
                .sorted(Comparator.comparing(Lesson::start))
                .toList();
    }
}
