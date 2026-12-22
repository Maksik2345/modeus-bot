package ru.urfu.modeusbot.bot;

import org.springframework.stereotype.Component;
import ru.urfu.modeusbot.dto.Lesson;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Component
public class ScheduleFormatter {
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern(
            "EEEE, dd.MM.uuuu", Locale.forLanguageTag("ru-RU"));
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final ZoneId zone;

    public ScheduleFormatter(Clock clock) {
        this.zone = clock.getZone();
    }

    public String format(String title, List<Lesson> lessons) {
        if (lessons.isEmpty()) {
            return title + "\nЗанятий нет.";
        }

        StringBuilder text = new StringBuilder(title);
        LocalDate previousDate = null;
        for (Lesson lesson : lessons) {
            ZonedDateTime start = lesson.start().atZoneSameInstant(zone);
            ZonedDateTime end = lesson.end().atZoneSameInstant(zone);
            LocalDate date = start.toLocalDate();

            if (!date.equals(previousDate)) {
                text.append("\n\n").append(date.format(DAY_FORMAT));
                previousDate = date;
            }

            text.append('\n')
                    .append(start.format(TIME_FORMAT))
                    .append("–")
                    .append(end.format(TIME_FORMAT))
                    .append(" — ")
                    .append(lesson.name());
        }

        return text.toString();
    }
}
