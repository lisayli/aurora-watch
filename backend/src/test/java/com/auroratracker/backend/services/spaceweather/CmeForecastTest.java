package com.auroratracker.backend.services.spaceweather;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class CmeForecastTest {
    private static final String EVENT = """
        [{"startTime":"2026-12-17T10:00Z","cmeAnalyses":[
          {"isMostAccurate":false,"speed":999},
          {"isMostAccurate":true,"speed":390,"enlilList":[
             {"modelCompletionTime":"2026-12-17T12:00Z","estimatedShockArrivalTime":"2026-12-20T10:00Z","isEarthGB":true},
             {"modelCompletionTime":"2026-12-17T11:00Z","estimatedShockArrivalTime":"2026-12-19T10:00Z"}
          ]}]}]
        """;

    @Test void usesPreferredAnalysisAndLatestRun() throws Exception {
        var cme = CmeForecast.parse(new ObjectMapper().readTree(EVENT)).getFirst();
        assertEquals(390.0, cme.speed());
        assertTrue(cme.glancing());
        assertEquals(Instant.parse("2026-12-20T10:00:00Z"), cme.arrival());
        assertNull(cme.longitude());
    }

    @Test void doesNotReviveSupersededArrival() throws Exception {
        var updated = EVENT.replace("\"2026-12-20T10:00Z\"", "null");
        assertNull(CmeForecast.parse(new ObjectMapper().readTree(updated)).getFirst().arrival());
    }

    @Test void skipsUnanalysedEvents() throws Exception {
        assertTrue(CmeForecast.parse(new ObjectMapper().readTree("[{}]")).isEmpty());
    }
}
