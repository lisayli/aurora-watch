package com.auroratracker.backend.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.net.http.HttpClient;
import java.time.Duration;

@RestController
public class OvalController {
    private static final String URL = "https://services.swpc.noaa.gov/json/ovation_aurora_latest.json";
    private final RestClient client;
    private Grid grid;
    private Instant retryAt = Instant.MIN;

    public OvalController(RestClient.Builder builder) {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(9000);
        client = builder.requestFactory(factory).build();
    }

    public record Forecast(int intensity, Instant observed, Instant forecast) {}

    // NOAA publishes one global grid. A map click only changes the lookup.
    @GetMapping("/api/mobile/oval")
    public synchronized Forecast local(@RequestParam("lat") double lat, @RequestParam("lon") double lon) {
        if (!(Math.abs(lat) <= 90 && Math.abs(lon) <= 180))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        Instant now = Instant.now();
        if (!now.isBefore(retryAt)) {
            retryAt = now.plusSeconds(30);
            try {
                Grid next = new Grid(client.get().uri(URL).retrieve().body(JsonNode.class));
                next.checkTime(now);
                grid = next;
                retryAt = now.plusSeconds(300);
            } catch (RuntimeException unavailable) {
                // A failed refresh can only use the previous grid while still fresh.
                if (grid == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
            }
        }
        if (grid == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        grid.checkTime(Instant.now());
        return grid.at(lat, lon);
    }

    static class Grid {
        final Instant observed, forecast;
        private final Integer[][] cells = new Integer[181][360];

        Grid(JsonNode data) {
            observed = Instant.parse(data.path("Observation Time").asText());
            forecast = Instant.parse(data.path("Forecast Time").asText());
            int count = 0;
            for (JsonNode row : data.path("coordinates")) {
                if (!row.isArray() || row.size() < 3 || !row.get(0).isInt()
                        || !row.get(1).isInt() || !row.get(2).isNumber()) continue;
                int x = row.get(0).asInt(), y = row.get(1).asInt();
                double value = row.get(2).asDouble();
                if (x < 0 || x >= 360 || y < -90 || y > 90 || !(value >= 0 && value <= 100)) continue;
                if (cells[y + 90][x] == null) count++;
                cells[y + 90][x] = (int) Math.round(value);
            }
            if (count == 0) throw new IllegalArgumentException("Empty oval");
        }

        void checkTime(Instant now) {
            if (observed.isBefore(now.minusSeconds(5400)) || observed.isAfter(now.plusSeconds(300))
                    || forecast.isBefore(observed) || forecast.isBefore(now.minusSeconds(1200))
                    || forecast.isAfter(now.plusSeconds(5400)))
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }

        Forecast at(double lat, double lon) {
            // NOAA longitude runs east from 0 to 359 degrees.
            int x = Math.floorMod((int) Math.round(lon), 360);
            Integer value = cells[90 + (int) Math.round(lat)][x];
            if (value == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
            return new Forecast(value, observed, forecast);
        }
    }
}
