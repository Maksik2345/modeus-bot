package ru.urfu.modeusbot.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.urfu.modeusbot.dto.ScheduleResponse;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class ModeusClient {
    private final RestClient restClient;
    private final String token;
    private final String personId;

    public ModeusClient(
            @Value("${modeus.base-url}") String baseUrl,
            @Value("${modeus.token}") String token,
            @Value("${modeus.person-id}") String personId
    ) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
        this.token = token;
        this.personId = personId;
    }

    public ScheduleResponse getSchedule(Instant from, Instant to) {
        Map<String, Object> requestBody = Map.of(
                "size", 500,
                "timeMin", from.toString(),
                "timeMax", to.toString(),
                "attendeePersonId", List.of(personId));

        return restClient.post()
                .uri("/schedule-calendar-v2/api/calendar/events/search?tz=Asia/Yekaterinburg")
                .headers(headers -> headers.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(ScheduleResponse.class);
    }
}
