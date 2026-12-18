package com.auroratracker.backend.services.spaceweather;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.time.Instant;
import java.util.List;

@Service
public class CmeService {
    private final RestClient client;
    private Instant expires = Instant.MIN;
    private List<CmeForecast> forecasts = List.of();

    public CmeService(RestClient.Builder builder) {
        var factory = new org.springframework.http.client.JdkClientHttpRequestFactory();
        factory.setReadTimeout(10000);
        client = builder.requestFactory(factory).build();
    }

    public synchronized List<CmeForecast> forecasts() {
        if (Instant.now().isAfter(expires)) {
            String key = System.getenv().getOrDefault("NASA_API_KEY", "DEMO_KEY");
            JsonNode data = client.get().uri("https://api.nasa.gov/DONKI/CME?api_key={key}", key)
                    .retrieve().body(JsonNode.class);
            forecasts = CmeForecast.parse(data);
            expires = Instant.now().plusSeconds(1800);
        }
        return forecasts;
    }
}
