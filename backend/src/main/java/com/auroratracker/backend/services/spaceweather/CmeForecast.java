package com.auroratracker.backend.services.spaceweather;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;

public record CmeForecast(String id, Instant observed, Double speed, Double longitude,
                          Double latitude, Double halfAngle, Instant arrival,
                          boolean glancing, boolean minor) {
    private static Instant time(JsonNode node, String key) {
        try {
            return OffsetDateTime.parse(node.path(key).asText()).toInstant();
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static Double number(JsonNode node, String key) {
        return node.path(key).isNumber() ? node.get(key).doubleValue() : null;
    }

    // Only the preferred analysis and its newest ENLIL run. Other planets
    // have separate entries in impactList and must never trigger Earth alerts.
    static List<CmeForecast> parse(JsonNode feed) {
        if (feed == null || !feed.isArray()) throw new IllegalArgumentException("Invalid DONKI feed");
        List<CmeForecast> result = new ArrayList<>();
        for (JsonNode event : feed) {
            Instant observed = time(event, "startTime");
            if (observed == null) continue;
            for (JsonNode a : event.path("cmeAnalyses")) {
                if (!a.path("isMostAccurate").asBoolean()) continue;
                JsonNode model = com.fasterxml.jackson.databind.node.MissingNode.getInstance();
                Instant latest = Instant.MIN;
                for (JsonNode candidate : a.path("enlilList")) {
                    Instant completed = time(candidate, "modelCompletionTime");
                    if (completed != null && completed.isAfter(latest)) {
                        model = candidate;
                        latest = completed;
                    }
                }
                result.add(new CmeForecast(event.path("activityID").asText(), observed,
                        number(a,"speed"), number(a,"longitude"), number(a,"latitude"),
                        number(a,"halfAngle"), time(model,"estimatedShockArrivalTime"),
                        model.path("isEarthGB").asBoolean(), model.path("isEarthMinorImpact").asBoolean()));
                break;
            }
        }
        result.sort(Comparator.comparing(CmeForecast::observed).reversed());
        return List.copyOf(result);
    }
}
