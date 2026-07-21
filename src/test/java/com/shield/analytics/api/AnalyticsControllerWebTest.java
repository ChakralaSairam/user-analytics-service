package com.shield.analytics.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import com.shield.analytics.error.InvalidRequestException;
import com.shield.analytics.service.AnalyticsService;

@WebMvcTest(AnalyticsController.class)
class AnalyticsControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AnalyticsService service;

    @Test
    void returnsDailyCount() throws Exception {
        when(service.getDailyUniqueUsers("2026-07-20")).thenReturn(42L);

        mockMvc.perform(get("/analytics/daily").param("date", "2026-07-20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("2026-07-20"))
                .andExpect(jsonPath("$.uniqueUsers").value(42));
    }

    @Test
    void rejectsInvalidDate() throws Exception {
        when(service.getDailyUniqueUsers("bad-date"))
                .thenThrow(new InvalidRequestException("Invalid 'date', expected format yyyy-MM-dd: bad-date"));

        mockMvc.perform(get("/analytics/daily").param("date", "bad-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value("/analytics/daily"));
    }

    @Test
    void rejectsMissingParam() throws Exception {
        mockMvc.perform(get("/analytics/monthly"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unexpectedErrorBecomesInternalServerError() throws Exception {
        when(service.getDailyUniqueUsers("2026-07-20"))
                .thenThrow(new IllegalStateException("connection pool exhausted"));

        mockMvc.perform(get("/analytics/daily").param("date", "2026-07-20"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred. Reference traceId when reporting this."));
    }
}
