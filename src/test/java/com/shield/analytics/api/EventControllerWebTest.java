package com.shield.analytics.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.shield.analytics.service.AnalyticsService;

@WebMvcTest(EventController.class)
class EventControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AnalyticsService service;

    @Test
    void recordsLoginAndReturnsCreated() throws Exception {
        String userId = "11111111-1111-1111-1111-111111111111";
        String body = "{\"userId\":\"" + userId + "\",\"loginTime\":\"2026-07-20T08:00:00Z\"}";

        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        verify(service).recordLogin(eq(UUID.fromString(userId)), eq(Instant.parse("2026-07-20T08:00:00Z")));
    }

    @Test
    void rejectsInvalidUserId() throws Exception {
        String body = "{\"userId\":\"not-a-uuid\",\"loginTime\":\"2026-07-20T08:00:00Z\"}";

        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(service, never()).recordLogin(any(), any());
    }

    @Test
    void rejectsMissingUserId() throws Exception {
        String body = "{\"loginTime\":\"2026-07-20T08:00:00Z\"}";

        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verify(service, never()).recordLogin(any(), any());
    }

    @Test
    void rejectsMalformedBody() throws Exception {
        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed or unreadable request body"));
    }
}
