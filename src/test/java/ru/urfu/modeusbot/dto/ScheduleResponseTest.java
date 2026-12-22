package ru.urfu.modeusbot.dto;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleResponseTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void readsEmbeddedEventsWithOffsetsAndExtraFields() {
        String json = """
                {
                  "_embedded": {
                    "events": [{
                      "id": "test-event",
                      "name": "Алгебра",
                      "start": "2026-12-22T10:00:00+05:00",
                      "end": "2026-12-22T06:30:00Z"
                    }],
                    "rooms": []
                  },
                  "_links": {}
                }
                """;

        ScheduleResponse response = mapper.readValue(json, ScheduleResponse.class);
        Lesson lesson = response.embedded().events().getFirst();

        assertEquals("Алгебра", lesson.name());
        assertEquals(Instant.parse("2026-12-22T05:00:00Z"), lesson.start().toInstant());
        assertEquals(Instant.parse("2026-12-22T06:30:00Z"), lesson.end().toInstant());
    }

    @Test
    void readsEmptyEventList() {
        String json = """
                {"_embedded":{"events":[]}}
                """;

        ScheduleResponse response = mapper.readValue(json, ScheduleResponse.class);

        assertTrue(response.embedded().events().isEmpty());
    }
}
