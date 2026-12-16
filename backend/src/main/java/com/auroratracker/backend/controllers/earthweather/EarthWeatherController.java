package com.auroratracker.backend.controllers.earthweather;


import com.auroratracker.backend.services.earthweather.EarthWeatherService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/weather.earth")
public class EarthWeatherController {

    private final EarthWeatherService weatherService;

    public EarthWeatherController(EarthWeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @GetMapping
    public String getWeather() {
        return weatherService.getWeather();
    }
}
