package ru.urfu.modeusbot.service;

import org.junit.jupiter.api.Test;
import ru.urfu.modeusbot.client.ModeusClient;
import ru.urfu.modeusbot.dto.Embedded;
import ru.urfu.modeusbot.dto.Lesson;
import ru.urfu.modeusbot.dto.ScheduleResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScheduleServiceTest {
    private final ModeusClient client = mock(ModeusClient.class);
    // В Екатеринбурге уже воскресенье, в UTC ещё суббота.
    private final Clock clock = Clock.fixed(
            Instant.parse("2027-01-02T19:05:00Z"), ZoneId.of("Asia/Yekaterinburg"));
    private final ScheduleService service = new ScheduleService(client, clock);

    @Test
    void requestsDayInYekaterinburgTime() {
        Instant from = Instant.parse("2026-12-21T19:00:00Z");
        Instant to = Instant.parse("2026-12-22T19:00:00Z");
        when(client.getSchedule(from, to)).thenReturn(new ScheduleResponse(new Embedded(List.of())));

        assertTrue(service.getScheduleByDate(LocalDate.of(2026, 12, 22)).isEmpty());
        verify(client).getSchedule(from, to);
    }

    @Test
    void sortsLessonsByStartTime() {
        Instant from = Instant.parse("2026-12-21T19:00:00Z");
        Instant to = Instant.parse("2026-12-22T19:00:00Z");
        Lesson first = lesson("Математика", "10:00", "11:30");
        Lesson second = lesson("Java", "12:00", "13:30");
        when(client.getSchedule(from, to)).thenReturn(
                new ScheduleResponse(new Embedded(List.of(second, first))));

        assertEquals(List.of(first, second), service.getScheduleByDate(LocalDate.of(2026, 12, 22)));
    }

    @Test
    void usesLocalDateForTodayAndTomorrow() {
        when(client.getSchedule(any(), any())).thenReturn(new ScheduleResponse(new Embedded(List.of())));

        service.getToday();
        service.getTomorrow();

        verify(client).getSchedule(Instant.parse("2027-01-02T19:00:00Z"), Instant.parse("2027-01-03T19:00:00Z"));
        verify(client).getSchedule(Instant.parse("2027-01-03T19:00:00Z"), Instant.parse("2027-01-04T19:00:00Z"));
    }

    @Test
    void requestsMondayToMondayAcrossNewYear() {
        when(client.getSchedule(any(), any())).thenReturn(new ScheduleResponse(new Embedded(List.of())));

        service.getCurrentWeek();

        verify(client).getSchedule(Instant.parse("2026-12-27T19:00:00Z"), Instant.parse("2027-01-03T19:00:00Z"));
    }

    @Test
    void rejectsMissingScheduleInsteadOfReportingAnEmptyDay() {
        when(client.getSchedule(any(), any()))
                .thenReturn(null)
                .thenReturn(new ScheduleResponse(null))
                .thenReturn(new ScheduleResponse(new Embedded(null)));

        assertThrows(InvalidScheduleException.class, service::getToday);
        assertThrows(InvalidScheduleException.class, service::getToday);
        assertThrows(InvalidScheduleException.class, service::getToday);
    }

    @Test
    void rejectsIncompleteLessonsBeforeSorting() {
        Lesson valid = lesson("Java", "10:00", "11:30");
        List<Lesson> invalid = List.of(
                new Lesson("Java", null, null, null, valid.end()),
                new Lesson("Java", null, null, valid.start(), null),
                lesson(" ", "10:00", "11:30"),
                lesson("Java", "11:30", "10:00")
        );
        for (Lesson lesson : invalid) {
            when(client.getSchedule(any(), any()))
                    .thenReturn(new ScheduleResponse(new Embedded(List.of(valid, lesson))));
            assertThrows(InvalidScheduleException.class, service::getToday);
        }

        when(client.getSchedule(any(), any()))
                .thenReturn(new ScheduleResponse(new Embedded(Collections.singletonList(null))));
        assertThrows(InvalidScheduleException.class, service::getToday);
    }

    private Lesson lesson(String name, String start, String end) {
        return new Lesson(name, "type", "format",
                OffsetDateTime.parse("2026-12-22T" + start + ":00+05:00"),
                OffsetDateTime.parse("2026-12-22T" + end + ":00+05:00"));
    }
}
