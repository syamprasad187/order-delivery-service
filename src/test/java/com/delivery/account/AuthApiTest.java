package com.delivery.account;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delivery.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class AuthApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void registeredCustomerCanLogInAndUseTheToken() throws Exception {
        String email = uniqueEmail();
        register(email, "CUSTOMER", "").andExpect(status().isCreated());

        String token = tokenFrom(login(email.toUpperCase(), "correct-password").andExpect(status().isOk()));

        me(token).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @ParameterizedTest
    @CsvSource({"customer,CUSTOMER", "restaurant,RESTAURANT", "rider,RIDER", "admin,ADMIN"})
    void everyRoleHasADemoLogin(String name, String role) throws Exception {
        String token = tokenFrom(login(name + "@demo.test", "demo-password").andExpect(status().isOk()));

        me(token).andExpect(jsonPath("$.role").value(role));
    }

    @Test
    void sameEmailCannotRegisterTwice() throws Exception {
        String email = uniqueEmail();
        register(email, "CUSTOMER", "").andExpect(status().isCreated());

        register(email.toUpperCase(), "RIDER", "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_REGISTERED"));
    }

    @Test
    void adminCannotBeRegistered() throws Exception {
        register(uniqueEmail(), "ADMIN", "")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ADMIN_REGISTRATION_FORBIDDEN"));
    }

    @Test
    void restaurantNeedsALocation() throws Exception {
        String email = uniqueEmail();
        register(email, "RESTAURANT", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("LOCATION_REQUIRED"));

        register(email, "RESTAURANT", ", \"location\": {\"lat\": 17.4, \"lng\": 78.3}").andExpect(status().isCreated());
    }

    @Test
    void validationErrorsListEveryInvalidField() throws Exception {
        postJson("/api/auth/register", "{\"email\": \"not-an-email\", \"password\": \"short\", \"name\": \"A\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details[*].field", contains("email", "password", "role")))
                .andExpect(content().string(not(containsString("short"))));
    }

    @Test
    void malformedJsonIsRejected() throws Exception {
        postJson("/api/auth/login", "{")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
        for (String email : new String[] {"customer@demo.test", uniqueEmail()}) {
            login(email, "wrong-password")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
        }
    }

    @Test
    void repeatedWrongPasswordsBlockOnlyThatEmail() throws Exception {
        String email = uniqueEmail();
        for (int attempt = 0; attempt < 10; attempt++) {
            login(email, "wrong-password").andExpect(status().isUnauthorized());
        }

        login(email.toUpperCase(), "wrong-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("TOO_MANY_REQUESTS"));
        login("customer@demo.test", "demo-password").andExpect(status().isOk());
    }

    @Test
    void missingAndForgedTokensAreRejectedInTheCommonFormat() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        String token = tokenFrom(login("rider@demo.test", "demo-password"));
        String forged = token.substring(0, token.lastIndexOf('.') + 1) + "A".repeat(43);
        me(forged)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @Test
    void invalidTokenDoesNotBlockLogin() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer expired-or-broken")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"customer@demo.test\", \"password\": \"demo-password\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void everyPasswordAcceptedAtRegistrationWorksAtLogin() throws Exception {
        String email = uniqueEmail();
        String spaces = " ".repeat(8);
        postJson("/api/auth/register", """
                {"email": "%s", "password": "%s", "name": "Test", "role": "CUSTOMER"}
                """.formatted(email, spaces)).andExpect(status().isCreated());

        login(email, spaces).andExpect(status().isOk());
    }

    @Test
    void controlCharactersAreRejected() throws Exception {
        postJson("/api/auth/register", """
                {"email": "%s", "password": "correct-password", "name": "A\\u0000B", "role": "CUSTOMER"}
                """.formatted(uniqueEmail()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[*].field", contains("name")));
        login("a\\u0000@b.com", "correct-password")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[*].field", contains("email")));
    }

    @Test
    void unknownPathAndWrongMethodUseTheCommonFormat() throws Exception {
        String token = tokenFrom(login("rider@demo.test", "demo-password"));
        mockMvc.perform(get("/api/unknown").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
    }

    private ResultActions register(String email, String role, String extraFields) throws Exception {
        return postJson("/api/auth/register", """
                {"email": "%s", "password": "correct-password", "name": "Test", "role": "%s"%s}
                """.formatted(email, role, extraFields));
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/api/auth/login", "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password));
    }

    private ResultActions me(String token) throws Exception {
        return mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String tokenFrom(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.token");
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }
}
