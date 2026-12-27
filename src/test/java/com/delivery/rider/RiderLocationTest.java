package com.delivery.rider;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delivery.IntegrationTest;
import com.delivery.support.ApiClient;
import com.delivery.support.ApiClient.Actor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class RiderLocationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StringRedisTemplate redis;

    @Test
    void riderIsOfflineAfterAMinuteOfSilenceAndOnlineAgainAfterAPing() throws Exception {
        ApiClient api = new ApiClient(mockMvc);
        Actor rider = api.rider();
        api.ping(rider, 1).andExpect(status().isOk());
        api.getRider(rider, rider.id()).andExpect(jsonPath("$.online").value(true));

        redis.opsForZSet().add("riders:last-seen", rider.id(), System.currentTimeMillis() - 61_000);
        api.getRider(rider, rider.id())
                .andExpect(jsonPath("$.online").value(false))
                .andExpect(jsonPath("$.location").doesNotExist());

        api.ping(rider, 1);
        api.getRider(rider, rider.id()).andExpect(jsonPath("$.online").value(true));
    }

    @Test
    void riderRemovedDuringTheLookupIsOffline() throws Exception {
        ApiClient api = new ApiClient(mockMvc);
        Actor rider = api.rider();
        redis.opsForGeo().remove("riders:locations", rider.id());

        api.getRider(rider, rider.id()).andExpect(status().isOk()).andExpect(jsonPath("$.online").value(false));
    }

    @Test
    void riderCanOnlyReportTheirOwnPosition() throws Exception {
        ApiClient api = new ApiClient(mockMvc);
        Actor rider = api.rider();
        for (Actor other : new Actor[] {api.rider(), api.customer()}) {
            api.ping(new Actor(rider.id(), other.token()), 1).andExpect(status().isForbidden());
        }
    }
}
