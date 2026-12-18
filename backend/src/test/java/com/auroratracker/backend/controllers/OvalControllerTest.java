package com.auroratracker.backend.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class OvalControllerTest {
    private OvalController.Grid grid() throws Exception {
        return new OvalController.Grid(new ObjectMapper().readTree("""
            {"Observation Time":"2026-12-18T18:00:00Z","Forecast Time":"2026-12-18T18:40:00Z",
             "coordinates":[[22,66,34],[18,59,0],[359,51,5],[20,60,null]]}
            """));
    }

    @Test void locationChangesSignal() throws Exception {
        var grid = grid();
        assertEquals(34, grid.at(65.58,22.15).intensity());
        assertEquals(0, grid.at(59.33,18.07).intensity());
        assertEquals(5, grid.at(51,-1).intensity());
    }

    @Test void missingIsNotZero() throws Exception {
        var grid = grid();
        assertThrows(ResponseStatusException.class, () -> grid.at(60,20));
    }

    @Test void staleOrFutureDataRejected() throws Exception {
        var grid = grid();
        grid.checkTime(Instant.parse("2026-12-18T18:15:00Z"));
        assertThrows(ResponseStatusException.class, () -> grid.checkTime(grid.forecast.plusSeconds(1300)));
        assertThrows(ResponseStatusException.class, () -> grid.checkTime(grid.observed.minusSeconds(600)));
    }
}
