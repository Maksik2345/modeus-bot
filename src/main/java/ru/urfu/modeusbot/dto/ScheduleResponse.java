package ru.urfu.modeusbot.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ScheduleResponse(
        @JsonProperty("_embedded") Embedded embedded
) {}
