package com.auroratracker.backend.controllers;

import com.auroratracker.backend.services.spaceweather.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/api/mobile")
public class MobileController {
    private final CmeService cmes;
    private final RestClient weather;

    public MobileController(CmeService cmes, RestClient.Builder builder) {
        this.cmes = cmes;
        var factory = new org.springframework.http.client.JdkClientHttpRequestFactory();
        factory.setReadTimeout(10000);
        this.weather = builder.requestFactory(factory).build();
    }

    @GetMapping("/cmes")
    public List<CmeForecast> forecasts() {
        return cmes.forecasts();
    }

    @GetMapping("/weather")
    public JsonNode weather(@RequestParam("lat") double lat, @RequestParam("lon") double lon) {
        if (!(Math.abs(lat) <= 90 && Math.abs(lon) <= 180))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        JsonNode response = weather.get().uri("https://api.open-meteo.com/v1/forecast" +
                "?latitude={lat}&longitude={lon}&current=cloud_cover,is_day", lat, lon)
                .retrieve().body(JsonNode.class);
        if (response == null || !response.path("current").isObject())
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
        return response.get("current");
    }
}
