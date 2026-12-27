package com.delivery.evaluation;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delivery.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class EvaluationActorsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void createsActorsWithWorkingTokens() throws Exception {
        String response = createActors("""
                {"riders": 100, "restaurants": 5, "customers": 20,
                 "near": {"lat": 17.44, "lng": 78.35}, "rider_capacity": 3}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riders", hasSize(100)))
                .andExpect(jsonPath("$.restaurants", hasSize(5)))
                .andExpect(jsonPath("$.customers", hasSize(20)))
                .andExpect(jsonPath("$.riders[0].capacity").value(3))
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(response, "$.riders[0].token");
        String id = JsonPath.read(response, "$.riders[0].id");
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.role").value("RIDER"));
    }

    @Test
    void capacityDefaultsToTwo() throws Exception {
        createActors("{\"riders\": 1, \"near\": {\"lat\": 17.44, \"lng\": 78.35}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riders[0].capacity").value(2))
                .andExpect(jsonPath("$.restaurants", hasSize(0)));
    }

    @Test
    void invalidFieldsAreReportedWithTheirJsonNames() throws Exception {
        createActors("{\"riders\": 1, \"near\": {\"lat\": 91, \"lng\": 78.35}, \"rider_capacity\": 0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[*].field", contains("near.lat", "rider_capacity")));
    }

    private ResultActions createActors(String body) throws Exception {
        return mockMvc.perform(post("/api/eval/actors").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
