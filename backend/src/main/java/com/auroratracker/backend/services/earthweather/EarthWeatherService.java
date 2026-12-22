package com.auroratracker.backend.services.earthweather;


import com.auroratracker.backend.models.earth.Location;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class EarthWeatherService {
/*
http://api.openweathermap.org/data/3.0/onecall?lat=30.489772&lon=-99.771335&units=metric&exclude=minutely,hourly,daily,alerts&appid=DIN_API_KEY

 */
    //private static final String WEATHER_MAP_URL = "https://api.openweathermap.org/data/3.0/onecall?lat=33.44&lon=-94.04&exclude=hourly,daily&appid={API key}";

   private final RestTemplate restTemplate = new RestTemplate();




    public String getWeather() {
        System.out.println("getWeather");
        Location l = new Location(2,3);
String apiKey = System.getenv("API_KEY");

String url = String.format("https://api.openweathermap.org/data/3.0/onecall?lat=33.44&lon=-94.04&units=metric&exclude=minutely,hourly,daily,alerts&appid=%s", apiKey);
        return restTemplate.getForObject(url, String.class);
    }

}
