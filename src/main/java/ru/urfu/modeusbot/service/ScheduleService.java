package ru.urfu.modeusbot.service;

import org.springframework.stereotype.Service;
import ru.urfu.modeusbot.client.ModeusClient;
import ru.urfu.modeusbot.dto.Lesson;
import ru.urfu.modeusbot.dto.ScheduleResponse;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;

@Service
public class ScheduleService {
    private final ModeusClient modeusClient;
    private final Clock clock;

    public ScheduleService(ModeusClient modeusClient, Clock clock) {
        this.modeusClient = modeusClient;
        this.clock = clock;
    }

    public List<Lesson> getScheduleByDate(LocalDate date) {
        return getScheduleByPeriod(date, date.plusDays(1));
    }

    public List<Lesson> getToday() {
        return getScheduleByDate(LocalDate.now(clock));
    }

    public List<Lesson> getTomorrow() {
        return getScheduleByDate(LocalDate.now(clock).plusDays(1));
    }

    public List<Lesson> getCurrentWeek() {
        LocalDate monday = LocalDate.now(clock)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return getScheduleByPeriod(monday, monday.plusWeeks(1));
    }

    private List<Lesson> getScheduleByPeriod(LocalDate from, LocalDate to) {
        ScheduleResponse response = modeusClient.getSchedule(
                from.atStartOfDay(clock.getZone()).toInstant(),
                to.atStartOfDay(clock.getZone()).toInstant()
        );

        if (response == null || response.embedded() == null || response.embedded().events() == null) {
            throw new InvalidScheduleException("Modeus не вернул список занятий");
        }

        List<Lesson> lessons = response.embedded().events();
        // Не показываем неполное расписание как достоверное.
        for (Lesson lesson : lessons) {
            if (lesson == null || lesson.name() == null || lesson.name().isBlank()
                    || lesson.start() == null || lesson.end() == null
                    || !lesson.end().isAfter(lesson.start())) {
                throw new InvalidScheduleException("Modeus вернул некорректное занятие");
            }
        }

        return lessons.stream()
                .sorted(Comparator.comparing(Lesson::start))
                .toList();
    }
}
